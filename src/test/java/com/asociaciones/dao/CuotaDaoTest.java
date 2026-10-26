package com.asociaciones.dao;

import com.asociaciones.model.Cuota;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Movimiento;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cuotas: cobro, anulacion, edicion y su efecto en Capital. */
class CuotaDaoTest extends DaoTestBase {

    @Test
    void cuotasPendientesIgnoranBajasYOtrasEntidades() {
        CuotaDao cuotas = new CuotaDao(conn);
        int a = socio(entidadId, "A");
        int b = socio(entidadId, "B");
        int c = socio(otraEntidadId, "C");
        cuotas.crear(new Cuota(null, a, "x", 10, "2026-01-01", false, null));
        cuotas.crear(new Cuota(null, b, "x", 20, "2026-01-01", false, null));
        cuotas.crear(new Cuota(null, c, "x", 99, "2026-01-01", false, null));
        assertEquals(30, cuotas.totalPendiente(entidadId), 0.001);
        new SocioDao(conn).darDeBaja(b);
        assertEquals(10, cuotas.totalPendiente(entidadId), 0.001);
        assertEquals(99, cuotas.totalPendiente(otraEntidadId), 0.001);
    }

    @Test
    void cuotasDeUnSocioSeListanDeMasRecienteAAntigua() {
        CuotaDao cuotas = new CuotaDao(conn);
        int s = socio(entidadId, "A");
        cuotas.crear(new Cuota(null, s, "vieja", 1, "2025-01-01", false, null));
        cuotas.crear(new Cuota(null, s, "nueva", 1, "2026-01-01", false, null));
        assertEquals("nueva", cuotas.listarPorSocio(s).get(0).concepto());
    }

    @Test
    void cobrarCreaApunteConConceptoYCategoriaCorrectos() {
        int s = socio(entidadId, "Luis");
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, s, "Cuota 2026", 25, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(s).get(0);
        cuotas.cobrar(c, entidadId, "Luis");
        Movimiento m = new MovimientoDao(conn).listar(entidadId).get(0);
        assertEquals(Movimiento.Tipo.INGRESO, m.tipo());
        assertEquals("Cuotas", m.categoria());
        assertEquals("Cuota 2026 - Luis", m.concepto());
        assertTrue(new MovimientoDao(conn).esAutomatico(m.id()));
        Cuota cobrada = cuotas.listarPorSocio(s).get(0);
        assertTrue(cobrada.pagada());
        assertNotEquals(null, cobrada.fechaPago());
    }

    @Test
    void siFallaElApunteElCobroSeDeshaceEntero() {
        int s = socio(entidadId, "Luis");
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, s, "Cuota", 25, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(s).get(0);
        // Entidad inexistente: el INSERT del movimiento viola la clave foranea.
        assertThrows(IllegalStateException.class, () -> cuotas.cobrar(c, 9999, "Luis"));
        assertFalse(cuotas.listarPorSocio(s).get(0).pagada(), "la cuota no debe quedar cobrada sin su ingreso");
        assertEquals(0, new MovimientoDao(conn).saldo(entidadId), 0.001);
        // La conexion sigue usable y en modo auto-commit.
        cuotas.cobrar(c, entidadId, "Luis");
        assertEquals(25, new MovimientoDao(conn).saldo(entidadId), 0.001);
        assertAutoCommit();
    }

    @Test
    void soloSePuedenEliminarOEditarCuotasPendientes() {
        int s = socio(entidadId, "Luis");
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, s, "A", 10, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(s).get(0);
        cuotas.cobrar(c, entidadId, "Luis");

        cuotas.eliminarPendiente(c.id());
        assertEquals(1, cuotas.listarPorSocio(s).size(), "una cuota cobrada no se borra");
        cuotas.actualizarPendiente(new Cuota(c.id(), s, "Cambiada", 999, "2026-01-01", false, null));
        assertEquals("A", cuotas.listarPorSocio(s).get(0).concepto());
        assertEquals(10, cuotas.listarPorSocio(s).get(0).importe(), 0.001);
    }

    @Test
    void editarYBorrarCuotaPendiente() {
        int s = socio(entidadId, "Luis");
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, s, "A", 10, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(s).get(0);
        cuotas.actualizarPendiente(new Cuota(c.id(), s, "B", 15, "2026-01-01", false, null));
        assertEquals("B", cuotas.listarPorSocio(s).get(0).concepto());
        cuotas.eliminarPendiente(c.id());
        assertTrue(cuotas.listarPorSocio(s).isEmpty());
    }
}
