package com.asociaciones.dao;

import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Reunion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReunionDaoTest {

    private Connection conn;
    private ReunionDao dao;
    private int entidadId;
    private int otraId;

    @BeforeEach
    void preparar() throws Exception {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        conn.createStatement().execute("PRAGMA foreign_keys = ON");
        DatabaseManager.aplicarEsquema(conn);
        entidadId = new EntidadDao(conn).crear(new Entidad("Uno", 1, 1));
        otraId = new EntidadDao(conn).crear(new Entidad("Dos", 1, 1));
        dao = new ReunionDao(conn);
    }

    @AfterEach
    void cerrar() throws Exception {
        conn.close();
    }

    private Reunion reunion(int entidad, String fecha, String hora, String titulo) {
        return new Reunion(null, entidad, fecha, hora, "Casal", titulo, "1. Cuentas\n2. Ruegos", null, false);
    }

    @Test
    void creaYListaConTodosLosCampos() {
        dao.crear(reunion(entidadId, "2026-11-05", "20:30", "Asamblea"));
        Reunion r = dao.listar(entidadId).get(0);
        assertEquals("2026-11-05", r.fecha());
        assertEquals("20:30", r.hora());
        assertEquals("Casal", r.lugar());
        assertEquals("Asamblea", r.titulo());
        assertEquals("1. Cuentas\n2. Ruegos", r.ordenDia());
        assertNull(r.acta());
        assertFalse(r.realizada());
    }

    @Test
    void horaYLugarOpcionalesSeGuardanComoNulos() {
        dao.crear(new Reunion(null, entidadId, "2026-11-05", null, null, "Sin hora", null, null, false));
        Reunion r = dao.listar(entidadId).get(0);
        assertNull(r.hora());
        assertNull(r.lugar());
        assertNull(r.ordenDia());
    }

    @Test
    void sePuedeRellenarElActaYMarcarCelebrada() {
        dao.crear(reunion(entidadId, "2026-11-05", "20:00", "Junta"));
        Reunion r = dao.listar(entidadId).get(0);
        dao.actualizar(new Reunion(r.id(), entidadId, r.fecha(), r.hora(), r.lugar(), "Junta general",
                r.ordenDia(), "Asisten 20. Se aprueba el presupuesto.", true));
        Reunion leida = dao.listar(entidadId).get(0);
        assertEquals("Junta general", leida.titulo());
        assertEquals("Asisten 20. Se aprueba el presupuesto.", leida.acta());
        assertTrue(leida.realizada());
    }

    @Test
    void listadoVaDeMasRecienteAAntiguaYEstaAisladoPorEntidad() {
        dao.crear(reunion(entidadId, "2026-01-10", "10:00", "vieja"));
        dao.crear(reunion(entidadId, "2026-06-10", "10:00", "nueva"));
        dao.crear(reunion(otraId, "2026-12-01", "10:00", "ajena"));
        List<String> titulos = dao.listar(entidadId).stream().map(Reunion::titulo).toList();
        assertEquals(List.of("nueva", "vieja"), titulos);
        assertEquals(1, dao.listar(otraId).size());
    }

    @Test
    void eliminarSoloBorraLaReunionIndicada() {
        dao.crear(reunion(entidadId, "2026-01-10", "10:00", "a"));
        dao.crear(reunion(entidadId, "2026-02-10", "10:00", "b"));
        int id = dao.listar(entidadId).stream().filter(r -> r.titulo().equals("a")).findFirst().orElseThrow().id();
        dao.eliminar(id);
        assertEquals(List.of("b"), dao.listar(entidadId).stream().map(Reunion::titulo).toList());
    }

    @Test
    void reunionDeEntidadInexistenteSeRechaza() {
        assertThrows(IllegalStateException.class, () -> dao.crear(reunion(9999, "2026-01-10", "10:00", "x")));
    }

    @Test
    void textoLargoYUnicodeSeConservan() {
        String acta = ("Acuerdos: ñandú, dolçaina, «comisión» – 日本\n").repeat(500);
        dao.crear(new Reunion(null, entidadId, "2026-01-10", null, null, "Larga", null, acta, true));
        assertEquals(acta, dao.listar(entidadId).get(0).acta());
    }
}
