package com.asociaciones.dao;

import com.asociaciones.model.Movimiento;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Movimientos de capital: importes, saldo y apuntes automaticos. */
class MovimientoDaoTest extends DaoTestBase {

    @Test
    void movimientosRechazanImportesNegativosYTiposInvalidos() {
        MovimientoDao dao = new MovimientoDao(conn);
        assertThrows(IllegalStateException.class,
                () -> dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.GASTO, null, "x", -1)));
        assertEquals(0, dao.saldo(entidadId), 0.001);
    }

    @Test
    void saldoPuedeSerNegativoYEstaAisladoPorEntidad() {
        MovimientoDao dao = new MovimientoDao(conn);
        dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.GASTO, null, "g", 80));
        dao.crear(new Movimiento(null, otraEntidadId, "2026-01-01", Movimiento.Tipo.INGRESO, null, "i", 500));
        assertEquals(-80, dao.saldo(entidadId), 0.001);
        assertEquals(500, dao.saldo(otraEntidadId), 0.001);
        assertEquals(80, dao.total(entidadId, Movimiento.Tipo.GASTO), 0.001);
        assertEquals(0, dao.total(entidadId, Movimiento.Tipo.INGRESO), 0.001);
    }

    @Test
    void movimientosManualesSePuedenEliminarYNoSonAutomaticos() {
        MovimientoDao dao = new MovimientoDao(conn);
        int id = dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.INGRESO, null, "i", 10));
        assertFalse(dao.esAutomatico(id));
        dao.eliminar(id);
        assertTrue(dao.listar(entidadId).isEmpty());
    }

    @Test
    void listadoDeMovimientosVaDeMasRecienteAAntiguo() {
        MovimientoDao dao = new MovimientoDao(conn);
        dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.INGRESO, null, "viejo", 1));
        dao.crear(new Movimiento(null, entidadId, "2026-06-01", Movimiento.Tipo.INGRESO, null, "nuevo", 1));
        assertEquals("nuevo", dao.listar(entidadId).get(0).concepto());
    }

    @Test
    void importesConDecimalesSumanSinPerderCentimos() {
        MovimientoDao dao = new MovimientoDao(conn);
        for (int i = 0; i < 10; i++) {
            dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.INGRESO, null, "i", 0.1));
        }
        assertEquals(1.0, dao.saldo(entidadId), 0.0001);
    }
}
