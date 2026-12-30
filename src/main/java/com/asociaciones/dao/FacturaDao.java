package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Movimiento;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Acceso a {@code factura} y {@code factura_linea}, y su enlace con Capital. */
public class FacturaDao {

    private static final String COLUMNAS = "id, entidad_id, tipo, documento, numero, fecha, tercero_nombre, "
            + "tercero_nif, tercero_direccion, socio_id, categoria, notas, estado, fecha_pago, cuota_id, participacion_id";

    private final Connection connection;
    private final MovimientoDao movimientoDao;

    public FacturaDao(Connection connection) {
        this.connection = connection;
        this.movimientoDao = new MovimientoDao(connection);
    }

    public List<Factura> listar(int entidadId) {
        sincronizarEstados(entidadId);
        List<Factura> facturas = Jdbc.consultar(connection,
                "SELECT " + COLUMNAS + " FROM factura WHERE entidad_id = ? ORDER BY fecha DESC, id DESC",
                FacturaDao::mapear, entidadId);
        return facturas.stream().map(f -> conLineas(f, lineas(f.id()))).toList();
    }

    public Optional<Factura> buscarPorCuota(int cuotaId) {
        return buscar("cuota_id = ?", cuotaId);
    }

    public Optional<Factura> buscarPorParticipacion(int participacionId, Factura.Documento documento) {
        return buscar("participacion_id = ? AND documento = '" + documento.name() + "'", participacionId);
    }

    private Optional<Factura> buscar(String condicion, Object param) {
        return Jdbc.consultar(connection,
                "SELECT " + COLUMNAS + " FROM factura WHERE " + condicion + " AND estado <> 'ANULADA' ORDER BY id DESC",
                FacturaDao::mapear, param).stream().findFirst().map(f -> conLineas(f, lineas(f.id())));
    }

    /**
     * Crea la factura con sus lineas en una transaccion. En las emitidas el numero se asigna aqui
     * (F-2026/0001 para facturas, R-2026/0001 para recibos); en las recibidas se respeta el del proveedor.
     * Devuelve la factura guardada, con id y numero.
     */
    public Factura crear(Factura f) {
        try {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                String numero = f.tipo() == Factura.Tipo.EMITIDA ? siguienteNumero(f) : f.numero();
                int id = Jdbc.actualizar(connection,
                        "INSERT INTO factura (entidad_id, tipo, documento, numero, fecha, tercero_nombre, tercero_nif, "
                                + "tercero_direccion, socio_id, categoria, notas, estado, fecha_pago, cuota_id, participacion_id) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDIENTE', NULL, ?, ?)",
                        f.entidadId(), f.tipo().name(), f.documento().name(), numero, f.fecha(), f.terceroNombre(),
                        f.terceroNif(), f.terceroDireccion(), f.socioId(), f.categoria(), f.notas(),
                        f.cuotaId(), f.participacionId());
                for (FacturaLinea l : f.lineas()) {
                    Jdbc.actualizar(connection,
                            "INSERT INTO factura_linea (factura_id, descripcion, cantidad, precio_unitario, iva_pct) "
                                    + "VALUES (?, ?, ?, ?, ?)",
                            id, l.descripcion(), l.cantidad(), l.precioUnitario(), l.ivaPct());
                }
                connection.commit();
                return new Factura(id, f.entidadId(), f.tipo(), f.documento(), numero, f.fecha(), f.terceroNombre(),
                        f.terceroNif(), f.terceroDireccion(), f.socioId(), f.categoria(), f.notas(),
                        Factura.Estado.PENDIENTE, null, f.cuotaId(), f.participacionId(), f.lineas());
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar la factura: " + e.getMessage(), e);
        }
    }

    /**
     * Marca la factura como pagada. Si no procede de una cuota/loteria, registra el ingreso (emitida)
     * o el gasto (recibida) en Capital.
     */
    public void marcarPagada(Factura f) {
        marcarPagada(f, LocalDate.now().toString());
    }

    /** Igual, con la fecha (aaaa-mm-dd) en la que se pago; es la del apunte en Capital. */
    public void marcarPagada(Factura f, String fechaPago) {
        Jdbc.actualizar(connection, "UPDATE factura SET estado = 'PAGADA', fecha_pago = ? WHERE id = ?",
                fechaPago, f.id());
        if (!f.vinculada()) {
            movimientoDao.eliminarPorOrigen(origen(f));
            movimientoDao.crearConOrigen(new Movimiento(null, f.entidadId(), fechaPago,
                    f.tipo() == Factura.Tipo.EMITIDA ? Movimiento.Tipo.INGRESO : Movimiento.Tipo.GASTO,
                    f.categoria(), f.documento().name().charAt(0) + f.documento().name().substring(1).toLowerCase()
                            + " " + f.numero() + " - " + f.terceroNombre(), f.total()), origen(f));
        }
    }

    /** Deshace el pago de una factura propia (no vinculada) y elimina su apunte en Capital. */
    public void revertirPago(Factura f) {
        Jdbc.actualizar(connection, "UPDATE factura SET estado = 'PENDIENTE', fecha_pago = NULL WHERE id = ?", f.id());
        movimientoDao.eliminarPorOrigen(origen(f));
    }

    /** Las facturas no se borran (numeracion correlativa): se anulan. Elimina su apunte en Capital si lo tenia. */
    public void anular(Factura f) {
        Jdbc.actualizar(connection, "UPDATE factura SET estado = 'ANULADA' WHERE id = ?", f.id());
        movimientoDao.eliminarPorOrigen(origen(f));
    }

    /** Las facturas vinculadas a cuotas o participaciones siguen el estado de cobro de su origen. */
    public void sincronizarEstados(int entidadId) {
        Jdbc.actualizar(connection,
                "UPDATE factura SET estado = 'PAGADA', fecha_pago = COALESCE(fecha_pago, date('now')) "
                        + "WHERE entidad_id = ? AND estado = 'PENDIENTE' AND ("
                        + "cuota_id IN (SELECT id FROM cuota WHERE pagada = 1) OR "
                        + "participacion_id IN (SELECT id FROM participacion WHERE pagada = 1))", entidadId);
        Jdbc.actualizar(connection,
                "UPDATE factura SET estado = 'PENDIENTE', fecha_pago = NULL "
                        + "WHERE entidad_id = ? AND estado = 'PAGADA' AND ("
                        + "cuota_id IN (SELECT id FROM cuota WHERE pagada = 0) OR "
                        + "participacion_id IN (SELECT id FROM participacion WHERE pagada = 0))", entidadId);
    }

    /** Ruta (relativa a la carpeta de datos) de la foto adjunta, o null. */
    public String imagen(int facturaId) {
        return Jdbc.consultar(connection, "SELECT imagen FROM factura WHERE id = ?",
                rs -> rs.getString(1), facturaId).stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    public void guardarImagen(int facturaId, String ruta) {
        Jdbc.actualizar(connection, "UPDATE factura SET imagen = ? WHERE id = ?", ruta, facturaId);
    }

    /** Totales de facturas no anuladas: [emitidas, recibidas]. */
    public double[] totales(int entidadId) {
        double emitidas = 0;
        double recibidas = 0;
        for (Factura f : listar(entidadId)) {
            if (f.estado() == Factura.Estado.ANULADA) {
                continue;
            }
            if (f.tipo() == Factura.Tipo.EMITIDA) {
                emitidas += f.total();
            } else {
                recibidas += f.total();
            }
        }
        return new double[]{emitidas, recibidas};
    }

    private static String origen(Factura f) {
        return "FACTURA:" + f.id();
    }

    private String siguienteNumero(Factura f) {
        String serie = f.documento() == Factura.Documento.RECIBO ? "R" : "F";
        String prefijo = serie + "-" + f.fecha().substring(0, 4) + "/";
        int max = Jdbc.consultar(connection,
                "SELECT numero FROM factura WHERE entidad_id = ? AND tipo = 'EMITIDA' AND numero LIKE ?",
                rs -> rs.getString(1), f.entidadId(), prefijo + "%").stream()
                .mapToInt(n -> {
                    try {
                        return Integer.parseInt(n.substring(prefijo.length()));
                    } catch (NumberFormatException e) {
                        return 0;
                    }
                }).max().orElse(0);
        return String.format("%s%04d", prefijo, max + 1);
    }

    private List<FacturaLinea> lineas(int facturaId) {
        return Jdbc.consultar(connection,
                "SELECT id, descripcion, cantidad, precio_unitario, iva_pct FROM factura_linea WHERE factura_id = ? ORDER BY id",
                rs -> new FacturaLinea(rs.getInt("id"), rs.getString("descripcion"), rs.getDouble("cantidad"),
                        rs.getDouble("precio_unitario"), rs.getDouble("iva_pct")), facturaId);
    }

    private static Factura conLineas(Factura f, List<FacturaLinea> lineas) {
        return new Factura(f.id(), f.entidadId(), f.tipo(), f.documento(), f.numero(), f.fecha(), f.terceroNombre(),
                f.terceroNif(), f.terceroDireccion(), f.socioId(), f.categoria(), f.notas(), f.estado(), f.fechaPago(),
                f.cuotaId(), f.participacionId(), lineas);
    }

    private static Factura mapear(ResultSet rs) throws SQLException {
        int socio = rs.getInt("socio_id");
        Integer socioId = rs.wasNull() ? null : socio;
        int cuota = rs.getInt("cuota_id");
        Integer cuotaId = rs.wasNull() ? null : cuota;
        int part = rs.getInt("participacion_id");
        Integer partId = rs.wasNull() ? null : part;
        return new Factura(rs.getInt("id"), rs.getInt("entidad_id"), Factura.Tipo.valueOf(rs.getString("tipo")),
                Factura.Documento.valueOf(rs.getString("documento")), rs.getString("numero"), rs.getString("fecha"),
                rs.getString("tercero_nombre"), rs.getString("tercero_nif"), rs.getString("tercero_direccion"),
                socioId, rs.getString("categoria"), rs.getString("notas"),
                Factura.Estado.valueOf(rs.getString("estado")), rs.getString("fecha_pago"), cuotaId, partId, List.of());
    }
}
