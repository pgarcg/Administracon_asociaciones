package com.asociaciones.dao;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Catalogos de tipos y subtipos de entidad. */
class CatalogosDaoTest extends DaoTestBase {

    @Test
    void subtipoNuevoSeCreaUnaSolaVezSinDistinguirMayusculasNiEspacios() {
        SubtipoEntidadDao dao = new SubtipoEntidadDao(conn);
        int a = dao.crear(2, "Hockey");
        int b = dao.crear(2, "  hockey  ");
        int c = dao.crear(2, "HOCKEY");
        assertEquals(a, b);
        assertEquals(a, c);
        assertEquals("Hockey", dao.nombre(a));
        // Mismo nombre en otro tipo es otro subtipo distinto.
        assertNotEquals(a, dao.crear(1, "Hockey"));
    }

    @Test
    void nombreDeSubtipoNuloOInexistenteDevuelveNulo() {
        SubtipoEntidadDao dao = new SubtipoEntidadDao(conn);
        assertEquals(null, dao.nombre(null));
        assertEquals(null, dao.nombre(99999));
    }

    @Test
    void catalogoDeTiposYSubtiposInicialesEstaCompleto() {
        assertEquals(List.of("FESTERA", "DEPORTIVA", "OTRO", "RELIGIOSA", "MUSICAL"),
                new TipoEntidadDao(conn).listarTodos().stream().map(t -> t.getCodigo()).toList());
        SubtipoEntidadDao dao = new SubtipoEntidadDao(conn);
        assertEquals(6, dao.listarPorTipo(1).size());
        assertEquals(13, dao.listarPorTipo(2).size());
        assertEquals(0, dao.listarPorTipo(3).size());
        assertEquals(5, dao.listarPorTipo(4).size());
        assertEquals(7, dao.listarPorTipo(5).size());
    }
}
