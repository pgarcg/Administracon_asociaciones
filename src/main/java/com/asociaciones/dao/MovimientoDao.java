package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Movimiento;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Acceso a la tabla {@code movimiento} (capital). */
public class MovimientoDao {

    private final Connection connection;

    public MovimientoDao(Connection connection) {
        this.connection = connection;
    }

    public List<Movimiento> listar(int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT id, entidad_id, fecha, tipo, categoria, concepto, importe FROM movimiento "
                        + "WHERE entidad_id = ? ORDER BY fecha DESC, id DESC",
                MovimientoDao::mapear, entidadId);
    }

    public int crear(Movimiento m) {
        return Jdbc.actualizar(connection,
                "INSERT INTO movimiento (entidad_id, fecha, tipo, categoria, concepto, importe) VALUES (?, ?, ?, ?, ?, ?)",
                m.entidadId(), m.fecha(), m.tipo().name(), m.categoria(), m.concepto(), m.importe());
    }

    /** Crea un apunte automatico enlazado a su origen (p. ej. "CUOTA:12"), para poder deshacerlo. */
    public int crearConOrigen(Movimiento m, String origen) {
        return Jdbc.actualizar(connection,
                "INSERT INTO movimiento (entidad_id, fecha, tipo, categoria, concepto, importe, origen) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                m.entidadId(), m.fecha(), m.tipo().name(), m.categoria(), m.concepto(), m.importe(), origen);
    }

    public void eliminarPorOrigen(String origen) {
        Jdbc.actualizar(connection, "DELETE FROM movimiento WHERE origen = ?", origen);
    }

    /** True si el apunte lo genero la aplicacion (cuota o loteria) y debe deshacerse desde su origen. */
    public boolean esAutomatico(int id) {
        return Jdbc.escalar(connection, "SELECT COUNT(*) FROM movimiento WHERE id = ? AND origen IS NOT NULL", id) > 0;
    }

    public void eliminar(int id) {
        Jdbc.actualizar(connection, "DELETE FROM movimiento WHERE id = ?", id);
    }

    /** Gasto con la ruta de su factura adjunta (propia o, si viene de una factura recibida, la de esta), o null. */
    public record GastoAdjunto(Movimiento gasto, String adjunto) {
    }

    public List<GastoAdjunto> gastosConAdjunto(int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT m.id, m.entidad_id, m.fecha, m.tipo, m.categoria, m.concepto, m.importe, "
                        + "COALESCE(m.imagen, f.imagen) AS adjunto FROM movimiento m "
                        + "LEFT JOIN factura f ON m.origen = 'FACTURA:' || f.id "
                        + "WHERE m.entidad_id = ? AND m.tipo = 'GASTO' ORDER BY m.fecha, m.id",
                rs -> new GastoAdjunto(mapear(rs), rs.getString("adjunto")), entidadId);
    }

    /** Adjunto del apunte (propio o el de su factura recibida), o null. */
    public String imagen(int id) {
        return Jdbc.consultar(connection, "SELECT COALESCE(m.imagen, f.imagen) FROM movimiento m "
                        + "LEFT JOIN factura f ON m.origen = 'FACTURA:' || f.id WHERE m.id = ?",
                rs -> rs.getString(1), id).stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    public void guardarImagen(int id, String ruta) {
        Jdbc.actualizar(connection, "UPDATE movimiento SET imagen = ? WHERE id = ?", ruta, id);
    }

    public double total(int entidadId, Movimiento.Tipo tipo) {
        return Jdbc.escalar(connection,
                "SELECT COALESCE(SUM(importe), 0) FROM movimiento WHERE entidad_id = ? AND tipo = ?",
                entidadId, tipo.name());
    }

    public double saldo(int entidadId) {
        return total(entidadId, Movimiento.Tipo.INGRESO) - total(entidadId, Movimiento.Tipo.GASTO);
    }

    private static Movimiento mapear(ResultSet rs) throws SQLException {
        return new Movimiento(rs.getInt("id"), rs.getInt("entidad_id"), rs.getString("fecha"),
                Movimiento.Tipo.valueOf(rs.getString("tipo")), rs.getString("categoria"),
                rs.getString("concepto"), rs.getDouble("importe"));
    }
}
