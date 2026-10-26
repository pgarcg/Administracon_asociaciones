package com.asociaciones.dao;

import com.asociaciones.model.Factura;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Participacion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Loterias y participaciones: ventas, premios y borrados protegidos por facturas. */
class LoteriaDaoTest extends DaoTestBase {

    @Test
    void participacionesRechazanCantidadCeroONegativa() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        assertThrows(IllegalStateException.class,
                () -> dao.crearParticipacion(new Participacion(null, id, null, "X", 0, false)));
        assertThrows(IllegalStateException.class,
                () -> dao.crearParticipacion(new Participacion(null, id, null, "X", -3, false)));
    }

    @Test
    void vendidasSumaCantidadesYMarcarPagadaFunciona() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        assertEquals(0, dao.vendidas(id));
        int p1 = dao.crearParticipacion(new Participacion(null, id, null, "Ana", 3, false));
        dao.crearParticipacion(new Participacion(null, id, null, "Beto", 4, true));
        assertEquals(7, dao.vendidas(id));
        dao.marcarPagada(p1);
        assertTrue(dao.listarParticipaciones(id).stream().allMatch(Participacion::pagada));
    }

    @Test
    void premioSePuedeRegistrarYQuitar() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 4, null));
        assertEquals(null, dao.listar(entidadId).get(0).premio());
        assertEquals(0, dao.listar(entidadId).get(0).premioPorParticipacion(), 0.001);
        dao.registrarPremio(id, 400.0);
        assertEquals(100, dao.listar(entidadId).get(0).premioPorParticipacion(), 0.001);
        dao.registrarPremio(id, null);
        assertEquals(null, dao.listar(entidadId).get(0).premio());
    }

    @Test
    void premioPorParticipacionNoDivideEntreCero() {
        assertEquals(0, new Loteria(1, 1, "L", "1", null, 5, 0, 100.0).premioPorParticipacion(), 0.001);
        assertEquals(0, new Loteria(1, 1, "L", "1", null, 5, -2, 100.0).premioPorParticipacion(), 0.001);
    }

    @Test
    void loteriasDeUnaEntidadNoSeMezclanConLasDeOtra() {
        LoteriaDao dao = new LoteriaDao(conn);
        dao.crear(new Loteria(null, entidadId, "A", "1", null, 5, 10, null));
        dao.crear(new Loteria(null, otraEntidadId, "B", "2", null, 5, 10, null));
        assertEquals(1, dao.listar(entidadId).size());
        assertEquals("B", dao.listar(otraEntidadId).get(0).nombre());
    }

    @Test
    void eliminarLoteriaConFacturaVivaSeBloqueaYNoBorraNada() {
        LoteriaDao dao = new LoteriaDao(conn);
        FacturaDao facturas = new FacturaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        int part = dao.crearParticipacion(new Participacion(null, id, null, "Ana", 2, false));
        facturas.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, "", "2026-02-01",
                null, part, linea(2, 5, 0)));

        assertThrows(IllegalStateException.class, () -> dao.eliminar(id));
        assertEquals(1, dao.listar(entidadId).size());
        assertEquals(1, dao.listarParticipaciones(id).size());
    }

    @Test
    void eliminarLoteriaConFacturaAnuladaDesvinculaYBorra() {
        LoteriaDao dao = new LoteriaDao(conn);
        FacturaDao facturas = new FacturaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        int part = dao.crearParticipacion(new Participacion(null, id, null, "Ana", 2, false));
        Factura f = facturas.crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, "",
                "2026-02-01", null, part, linea(2, 5, 0)));
        facturas.anular(f);

        dao.eliminar(id);
        assertTrue(dao.listar(entidadId).isEmpty());
        assertEquals(Factura.Estado.ANULADA, facturas.listar(entidadId).get(0).estado());
        assertEquals(null, facturas.listar(entidadId).get(0).participacionId());
    }

    @Test
    void eliminarParticipacionConReciboVivoSeBloquea() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        int part = dao.crearParticipacion(new Participacion(null, id, null, "Ana", 2, false));
        new FacturaDao(conn).crear(factura(entidadId, Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, "",
                "2026-02-01", null, part, linea(2, 5, 0)));
        assertThrows(IllegalStateException.class, () -> dao.eliminarParticipacion(part));
        assertEquals(1, dao.listarParticipaciones(id).size());
    }

    @Test
    void eliminarParticipacionSinFacturaLaBorra() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "L", "1", null, 5, 10, null));
        int part = dao.crearParticipacion(new Participacion(null, id, null, "Ana", 2, false));
        dao.eliminarParticipacion(part);
        assertTrue(dao.listarParticipaciones(id).isEmpty());
    }
}
