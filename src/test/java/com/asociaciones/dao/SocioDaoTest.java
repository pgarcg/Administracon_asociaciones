package com.asociaciones.dao;

import com.asociaciones.model.Socio;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Socios: altas, bajas, categorias y aislamiento entre entidades. */
class SocioDaoTest extends DaoTestBase {

    @Test
    void sociosDeUnaEntidadNoAparecenEnOtra() {
        socio(entidadId, "Luis");
        socio(otraEntidadId, "Marta");
        SocioDao dao = new SocioDao(conn);
        assertEquals(1, dao.listar(entidadId, true).size());
        assertEquals("Marta", dao.listar(otraEntidadId, true).get(0).nombre());
    }

    @Test
    void sociosSeOrdenanPorNombreSinDistinguirMayusculas() {
        socio(entidadId, "zoe");
        socio(entidadId, "Ana");
        socio(entidadId, "berta");
        assertEquals(List.of("Ana", "berta", "zoe"),
                new SocioDao(conn).listar(entidadId, false).stream().map(Socio::nombre).toList());
    }

    @Test
    void actualizarSocioPersisteTodosLosCampos() {
        SocioDao dao = new SocioDao(conn);
        int id = socio(entidadId, "Luis");
        dao.actualizar(new Socio(id, entidadId, "Luis M.", "12345678Z", "600", "l@x.es", null, null, "Festero"));
        Socio s = dao.listar(entidadId, false).get(0);
        assertEquals("Luis M.", s.nombre());
        assertEquals("12345678Z", s.dni());
        assertEquals("600", s.telefono());
        assertEquals("l@x.es", s.email());
        assertEquals("Festero", s.categoria());
        assertTrue(s.activo());
        assertNotEquals(null, s.fechaAlta());
    }

    @Test
    void sociosDeBajaSeMarcanComoInactivos() {
        SocioDao dao = new SocioDao(conn);
        int id = socio(entidadId, "Luis");
        dao.darDeBaja(id);
        Socio s = dao.listar(entidadId, true).get(0);
        assertFalse(s.activo());
        assertNotEquals(null, s.fechaBaja());
    }

    @Test
    void conteoPorCategoriaIgnoraBajasYAgrupaLasNulas() {
        SocioDao dao = new SocioDao(conn);
        dao.crear(new Socio(null, entidadId, "A", null, null, null, null, null, "Festero"));
        dao.crear(new Socio(null, entidadId, "B", null, null, null, null, null, "Festero"));
        dao.crear(new Socio(null, entidadId, "C", null, null, null, null, null, null));
        int baja = dao.crear(new Socio(null, entidadId, "D", null, null, null, null, null, "Festero"));
        dao.darDeBaja(baja);
        var cuenta = dao.contarActivosPorCategoria(entidadId);
        assertEquals(2, cuenta.get("Festero"));
        assertEquals(1, cuenta.get("Sin categoría"));
    }

    @Test
    void socioConEntidadInexistenteSeRechaza() {
        assertThrows(IllegalStateException.class, () -> socio(9999, "Fantasma"));
    }

    @Test
    void datosConComillasYSimbolosSeGuardanSinInyeccionSql() {
        SocioDao dao = new SocioDao(conn);
        String raro = "Robert'); DROP TABLE socio;--";
        int id = dao.crear(new Socio(null, entidadId, raro, null, null, null, null, null));
        assertEquals(raro, dao.listar(entidadId, true).get(0).nombre());
        assertTrue(id > 0);
        assertEquals(1, new SocioDao(conn).listar(entidadId, true).size());
    }
}
