package com.asociaciones.dao;

import com.asociaciones.model.Entidad;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Entidades: alta, edicion, orden, baja logica y claves foraneas. */
class EntidadDaoTest extends DaoTestBase {

    @Test
    void entidadSinSubtipoSeGuardaYSeLeeComoNulo() {
        Entidad e = new EntidadDao(conn).listarActivas().stream()
                .filter(x -> x.getNombre().equals("Dos")).findFirst().orElseThrow();
        assertEquals(null, e.getSubtipoEntidadId());
        assertTrue(e.isActiva());
    }

    @Test
    void actualizarEntidadCambiaSusDatos() {
        EntidadDao dao = new EntidadDao(conn);
        Entidad e = dao.listarActivas().get(0);
        e.setNombre("Renombrada");
        e.setCif("G12345678");
        e.setLocalidad("Valencia");
        dao.actualizar(e);
        Entidad leida = dao.listarActivas().stream().filter(x -> x.getId().equals(e.getId())).findFirst().orElseThrow();
        assertEquals("Renombrada", leida.getNombre());
        assertEquals("G12345678", leida.getCif());
        assertEquals("Valencia", leida.getLocalidad());
    }

    @Test
    void entidadConTipoInexistenteSeRechazaPorClaveForanea() {
        assertThrows(IllegalStateException.class, () -> new EntidadDao(conn).crear(new Entidad("Mala", 99, null)));
    }

    @Test
    void listarEntidadesActivasVieneOrdenadoPorNombre() {
        new EntidadDao(conn).crear(new Entidad("Alfa", 1, 1));
        List<String> nombres = new EntidadDao(conn).listarActivas().stream().map(Entidad::getNombre).toList();
        assertEquals(List.of("Alfa", "Dos", "Uno"), nombres);
    }

    @Test
    void textoUnicodeSeConservaIntacto() {
        String nombre = "Peña «Els Cavallers» – Dolçaina ñ 日本";
        new EntidadDao(conn).crear(new Entidad(nombre, 1, null));
        assertTrue(new EntidadDao(conn).listarActivas().stream().anyMatch(e -> e.getNombre().equals(nombre)));
    }
}
