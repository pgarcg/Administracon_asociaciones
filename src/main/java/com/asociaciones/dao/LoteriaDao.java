package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Participacion;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Acceso a las tablas {@code loteria} y {@code participacion}. */
public class LoteriaDao {

    private final Connection connection;

    public LoteriaDao(Connection connection) {
        this.connection = connection;
    }

    public List<Loteria> listar(int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT id, entidad_id, nombre, numero, fecha_sorteo, precio_particip, total_particip, premio "
                        + "FROM loteria WHERE entidad_id = ? ORDER BY fecha_sorteo DESC, id DESC",
                LoteriaDao::mapear, entidadId);
    }

    public int crear(Loteria l) {
        return Jdbc.actualizar(connection,
                "INSERT INTO loteria (entidad_id, nombre, numero, fecha_sorteo, precio_particip, total_particip) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                l.entidadId(), l.nombre(), l.numero(), l.fechaSorteo(), l.precioParticipacion(), l.totalParticipaciones());
    }

    public void registrarPremio(int loteriaId, Double premio) {
        Jdbc.actualizar(connection, "UPDATE loteria SET premio = ? WHERE id = ?", premio, loteriaId);
    }

    public void eliminar(int loteriaId) {
        String enLoteria = "(SELECT id FROM participacion WHERE loteria_id = ?)";
        if (Jdbc.escalar(connection, "SELECT COUNT(*) FROM factura WHERE estado <> 'ANULADA' AND participacion_id IN " + enLoteria,
                loteriaId) > 0) {
            throw new IllegalStateException("Hay facturas o recibos de esta lotería: anúlalos antes de eliminarla.");
        }
        Jdbc.actualizar(connection, "UPDATE factura SET participacion_id = NULL WHERE participacion_id IN " + enLoteria, loteriaId);
        Jdbc.actualizar(connection, "DELETE FROM movimiento WHERE origen IN (SELECT 'PART:' || id FROM participacion WHERE loteria_id = ?) OR origen = ?",
                loteriaId, "LOTERIA:" + loteriaId);
        Jdbc.actualizar(connection, "DELETE FROM participacion WHERE loteria_id = ?", loteriaId);
        Jdbc.actualizar(connection, "DELETE FROM loteria WHERE id = ?", loteriaId);
    }

    public List<Participacion> listarParticipaciones(int loteriaId) {
        return Jdbc.consultar(connection,
                "SELECT id, loteria_id, socio_id, comprador, cantidad, pagada FROM participacion "
                        + "WHERE loteria_id = ? ORDER BY comprador COLLATE NOCASE",
                LoteriaDao::mapearParticipacion, loteriaId);
    }

    public int vendidas(int loteriaId) {
        return (int) Jdbc.escalar(connection,
                "SELECT COALESCE(SUM(cantidad), 0) FROM participacion WHERE loteria_id = ?", loteriaId);
    }

    public int crearParticipacion(Participacion p) {
        return Jdbc.actualizar(connection,
                "INSERT INTO participacion (loteria_id, socio_id, comprador, cantidad, pagada) VALUES (?, ?, ?, ?, ?)",
                p.loteriaId(), p.socioId(), p.comprador(), p.cantidad(), p.pagada() ? 1 : 0);
    }

    public void marcarPagada(int participacionId) {
        Jdbc.actualizar(connection, "UPDATE participacion SET pagada = 1 WHERE id = ?", participacionId);
    }

    public void eliminarParticipacion(int participacionId) {
        if (Jdbc.escalar(connection, "SELECT COUNT(*) FROM factura WHERE participacion_id = ? AND estado <> 'ANULADA'",
                participacionId) > 0) {
            throw new IllegalStateException("Esta venta tiene una factura o recibo: anúlalo antes de eliminarla.");
        }
        Jdbc.actualizar(connection, "UPDATE factura SET participacion_id = NULL WHERE participacion_id = ?", participacionId);
        Jdbc.actualizar(connection, "DELETE FROM participacion WHERE id = ?", participacionId);
    }

    private static Loteria mapear(ResultSet rs) throws SQLException {
        double premio = rs.getDouble("premio");
        Double premioObj = rs.wasNull() ? null : premio;
        return new Loteria(rs.getInt("id"), rs.getInt("entidad_id"), rs.getString("nombre"),
                rs.getString("numero"), rs.getString("fecha_sorteo"), rs.getDouble("precio_particip"),
                rs.getInt("total_particip"), premioObj);
    }

    private static Participacion mapearParticipacion(ResultSet rs) throws SQLException {
        int socio = rs.getInt("socio_id");
        Integer socioId = rs.wasNull() ? null : socio;
        return new Participacion(rs.getInt("id"), rs.getInt("loteria_id"), socioId,
                rs.getString("comprador"), rs.getInt("cantidad"), rs.getInt("pagada") == 1);
    }
}
