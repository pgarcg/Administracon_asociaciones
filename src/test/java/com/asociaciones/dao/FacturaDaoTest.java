package com.asociaciones.dao;

import com.asociaciones.model.Cuota;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Movimiento;
import com.asociaciones.model.Participacion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Facturas y recibos: numeracion, totales, pagos y vinculos con cuotas y loterias. */
class FacturaDaoTest extends DaoTestBase {

    @Test
    void lasFacturasRecibidasConservanElNumeroDelProveedor() {
        FacturaDao dao = new FacturaDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, "PROV-9",
                "2026-03-01", null, null, linea(1, 100, 21)));
        assertEquals("PROV-9", f.numero());
        // El mismo numero de proveedor puede repetirse (indice unico solo para emitidas).
        dao.crear(factura(entidadId, Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, "PROV-9",
                "2026-03-02", null, null, linea(1, 100, 21)));
        assertEquals(2, dao.listar(entidadId).size());
    }

    @Test
    void laNumeracionEmitidaReiniciaCadaAñoYEsIndependientePorEntidad() {
        FacturaDao dao = new FacturaDao(conn);
        var a = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-12-31", null, null, linea(1, 1, 0)));
        var b = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2027-01-01", null, null, linea(1, 1, 0)));
        var c = dao.crear(factura(otraEntidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-05-05", null, null, linea(1, 1, 0)));
        assertEquals("F-2026/0001", a.numero());
        assertEquals("F-2027/0001", b.numero());
        assertEquals("F-2026/0001", c.numero());
    }

    @Test
    void anularUnaFacturaNoReutilizaSuNumero() {
        FacturaDao dao = new FacturaDao(conn);
        var a = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10", null, null, linea(1, 1, 0)));
        dao.anular(a);
        var b = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-11", null, null, linea(1, 1, 0)));
        assertEquals("F-2026/0002", b.numero());
    }

    @Test
    void facturaConFechaInvalidaFallaSinDejarDatosAMedias() {
        FacturaDao dao = new FacturaDao(conn);
        assertThrows(RuntimeException.class, () -> dao.crear(factura(entidadId, Factura.Tipo.EMITIDA,
                Factura.Documento.FACTURA, "", "26", null, null, linea(1, 1, 0))));
        assertTrue(dao.listar(entidadId).isEmpty());
        assertAutoCommit();
        // Y la siguiente, valida, sigue funcionando.
        assertEquals("F-2026/0001", dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "",
                "2026-01-01", null, null, linea(1, 1, 0))).numero());
    }

    @Test
    void facturaSinTerceroSeRechazaYNoDejaLineasHuerfanas() throws Exception {
        FacturaDao dao = new FacturaDao(conn);
        Factura sinTercero = new Factura(null, entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-01",
                null, null, null, null, null, null, Factura.Estado.PENDIENTE, null, null, null, List.of(linea(1, 1, 0)));
        assertThrows(RuntimeException.class, () -> dao.crear(sinTercero));
        try (var rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM factura_linea")) {
            assertEquals(0, rs.getInt(1));
        }
    }

    @Test
    void totalesDeFacturaConVariosTiposDeIva() {
        Factura f = factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "X", "2026-01-01", null, null,
                linea(2, 50, 21), linea(1, 100, 10), linea(1, 40, 0));
        assertEquals(240, f.base(), 0.001);
        assertEquals(21 + 10, f.iva(), 0.001);
        assertEquals(271, f.total(), 0.001);
    }

    @Test
    void facturaSinLineasTieneTotalCero() {
        Factura f = factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "X", "2026-01-01", null, null);
        assertEquals(0, f.total(), 0.001);
    }

    @Test
    void pagarDosVecesUnaFacturaNoDuplicaElApunte() {
        FacturaDao dao = new FacturaDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10",
                null, null, linea(1, 100, 0)));
        dao.marcarPagada(f);
        dao.marcarPagada(f);
        assertEquals(1, new MovimientoDao(conn).listar(entidadId).size());
        assertEquals(100, new MovimientoDao(conn).saldo(entidadId), 0.001);
    }

    @Test
    void revertirPagoQuitaElApunteYVuelveAPendiente() {
        FacturaDao dao = new FacturaDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10",
                null, null, linea(1, 100, 0)));
        dao.marcarPagada(f);
        assertEquals(Factura.Estado.PAGADA, dao.listar(entidadId).get(0).estado());
        dao.revertirPago(f);
        assertEquals(Factura.Estado.PENDIENTE, dao.listar(entidadId).get(0).estado());
        assertEquals(null, dao.listar(entidadId).get(0).fechaPago());
        assertEquals(0, new MovimientoDao(conn).saldo(entidadId), 0.001);
    }

    @Test
    void facturaEmitidaPagadaGeneraIngresoConCategoriaYConcepto() {
        FacturaDao dao = new FacturaDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, "", "2026-01-10",
                null, null, linea(1, 60, 0)));
        dao.marcarPagada(f);
        Movimiento m = new MovimientoDao(conn).listar(entidadId).get(0);
        assertEquals(Movimiento.Tipo.INGRESO, m.tipo());
        assertEquals("Varios", m.categoria());
        assertEquals("Recibo R-2026/0001 - Tercero", m.concepto());
        assertEquals(60, m.importe(), 0.001);
    }

    @Test
    void totalesDeFacturasExcluyenLasAnuladas() {
        FacturaDao dao = new FacturaDao(conn);
        dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10", null, null, linea(1, 100, 0)));
        Factura anulada = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-11", null, null, linea(1, 999, 0)));
        dao.crear(factura(entidadId, Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, "P1", "2026-01-12", null, null, linea(1, 40, 0)));
        dao.anular(anulada);
        double[] t = dao.totales(entidadId);
        assertEquals(100, t[0], 0.001);
        assertEquals(40, t[1], 0.001);
    }

    @Test
    void facturaVinculadaAParticipacionSigueElEstadoDeCobroDeLaVenta() {
        LoteriaDao lot = new LoteriaDao(conn);
        FacturaDao dao = new FacturaDao(conn);
        int id = lot.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        int part = lot.crearParticipacion(new Participacion(null, id, null, "Ana", 2, false));
        dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, "", "2026-02-01", null, part, linea(2, 5, 0)));
        assertEquals(Factura.Estado.PENDIENTE, dao.listar(entidadId).get(0).estado());
        lot.marcarPagada(part);
        assertEquals(Factura.Estado.PAGADA, dao.listar(entidadId).get(0).estado());
        assertTrue(dao.buscarPorParticipacion(part, Factura.Documento.RECIBO).isPresent());
        assertTrue(dao.buscarPorParticipacion(part, Factura.Documento.FACTURA).isEmpty());
    }

    @Test
    void buscarPorCuotaNoDevuelveFacturasAnuladas() {
        int s = socio(entidadId, "Luis");
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, s, "C", 30, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(s).get(0);
        FacturaDao dao = new FacturaDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10", c.id(), null, linea(1, 30, 0)));
        assertTrue(dao.buscarPorCuota(c.id()).isPresent());
        dao.anular(f);
        assertTrue(dao.buscarPorCuota(c.id()).isEmpty());
        // Con la factura anulada ya se puede eliminar la cuota.
        cuotas.eliminarPendiente(c.id());
        assertTrue(cuotas.listarPorSocio(s).isEmpty());
    }

    @Test
    void lineasDeFacturaSeRecuperanEnOrdenYConTodosSusDatos() {
        FacturaDao dao = new FacturaDao(conn);
        dao.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10", null, null,
                new FacturaLinea(null, "Primera", 1.5, 10, 21), new FacturaLinea(null, "Segunda", 3, 2.25, 0)));
        List<FacturaLinea> ls = dao.listar(entidadId).get(0).lineas();
        assertEquals(2, ls.size());
        assertEquals("Primera", ls.get(0).descripcion());
        assertEquals(1.5, ls.get(0).cantidad(), 0.0001);
        assertEquals(21, ls.get(0).ivaPct(), 0.0001);
        assertEquals("Segunda", ls.get(1).descripcion());
        assertEquals(2.25, ls.get(1).precioUnitario(), 0.0001);
    }

    @Test
    void facturasDeOtraEntidadNoSeListan() {
        FacturaDao dao = new FacturaDao(conn);
        dao.crear(factura(otraEntidadId, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "", "2026-01-10", null, null, linea(1, 1, 0)));
        assertTrue(dao.listar(entidadId).isEmpty());
    }

    @Test
    void elApunteUsaLaFechaDePagoYEncuentraElAdjuntoDeLaFactura() {
        FacturaDao dao = new FacturaDao(conn);
        MovimientoDao capital = new MovimientoDao(conn);
        Factura f = dao.crear(factura(entidadId, Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, "P-1",
                "2025-03-10", null, null, linea(1, 50, 0)));
        dao.guardarImagen(f.id(), "facturas/factura-1.png");
        dao.marcarPagada(f, f.fecha());

        var apunte = capital.listar(entidadId).get(0);
        org.junit.jupiter.api.Assertions.assertEquals("2025-03-10", apunte.fecha());
        org.junit.jupiter.api.Assertions.assertEquals("facturas/factura-1.png", capital.imagen(apunte.id()));
    }
}
