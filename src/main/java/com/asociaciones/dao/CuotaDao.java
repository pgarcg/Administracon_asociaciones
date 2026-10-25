package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Cuota;
import com.asociaciones.model.Movimiento;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Acceso a la tabla {@code cuota}. */
public class CuotaDao {

    public static final String CATEGORIA_CUOTAS = "Cuotas";

    private final Connection connection;

    public CuotaDao(Connection connection) {
        this.connection = connection;
    }

    public List<Cuota> listarPorSocio(int socioId) {
        return Jdbc.consultar(connection,
                "SELECT id, socio_id, concepto, importe, fecha, pagada, fecha_pago FROM cuota "
                        + "WHERE socio_id = ? ORDER BY fecha DESC, id DESC",
                CuotaDao::mapear, socioId);
    }

    public int crear(Cuota c) {
        return Jdbc.actualizar(connection, "INSERT INTO cuota (socio_id, concepto, importe, fecha) VALUES (?, ?, ?, ?)",
                c.socioId(), c.concepto(), c.importe(), c.fecha());
    }

    /** Cuotas pendientes de cobro de los socios activos de la entidad. */
    public double totalPendiente(int entidadId) {
        return Jdbc.escalar(connection,
                "SELECT COALESCE(SUM(c.importe), 0) FROM cuota c JOIN socio s ON s.id = c.socio_id "
                        + "WHERE s.entidad_id = ? AND c.pagada = 0 AND s.fecha_baja IS NULL", entidadId);
    }

    /** Marca la cuota como cobrada y genera el ingreso correspondiente en capital (misma transaccion). */
    public void cobrar(Cuota cuota, int entidadId, String nombreSocio) {
        try {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (Jdbc.escalar(connection, "SELECT COUNT(*) FROM cuota WHERE id = ? AND pagada = 1", cuota.id()) > 0) {
                    throw new IllegalStateException("La cuota ya estaba cobrada.");
                }
                Jdbc.actualizar(connection, "UPDATE cuota SET pagada = 1, fecha_pago = date('now') WHERE id = ?", cuota.id());
                new MovimientoDao(connection).crearConOrigen(new Movimiento(null, entidadId,
                        LocalDate.now().toString(), Movimiento.Tipo.INGRESO, CATEGORIA_CUOTAS,
                        cuota.concepto() + " - " + nombreSocio, cuota.importe()), "CUOTA:" + cuota.id());
                connection.commit();
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo cobrar la cuota", e);
        }
    }

    /** Deshace un cobro: la cuota vuelve a pendiente y se elimina el ingreso que generó. */
    public void anularCobro(Cuota cuota) {
        try {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                Jdbc.actualizar(connection, "UPDATE cuota SET pagada = 0, fecha_pago = NULL WHERE id = ?", cuota.id());
                new MovimientoDao(connection).eliminarPorOrigen("CUOTA:" + cuota.id());
                connection.commit();
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo anular el cobro", e);
        }
    }

    /** Solo se pueden borrar cuotas pendientes; las cobradas hay que anularlas antes. */
    public void eliminarPendiente(int cuotaId) {
        if (Jdbc.escalar(connection, "SELECT COUNT(*) FROM factura WHERE cuota_id = ? AND estado <> 'ANULADA'", cuotaId) > 0) {
            throw new IllegalStateException("La cuota tiene una factura emitida: anúlala antes de eliminar la cuota.");
        }
        Jdbc.actualizar(connection, "UPDATE factura SET cuota_id = NULL WHERE cuota_id = ?", cuotaId);
        Jdbc.actualizar(connection, "DELETE FROM cuota WHERE id = ? AND pagada = 0", cuotaId);
    }

    public void actualizarPendiente(Cuota c) {
        Jdbc.actualizar(connection, "UPDATE cuota SET concepto = ?, importe = ? WHERE id = ? AND pagada = 0",
                c.concepto(), c.importe(), c.id());
    }

    private static Cuota mapear(ResultSet rs) throws SQLException {
        return new Cuota(rs.getInt("id"), rs.getInt("socio_id"), rs.getString("concepto"),
                rs.getDouble("importe"), rs.getString("fecha"), rs.getInt("pagada") == 1,
                rs.getString("fecha_pago"));
    }
}
