package com.asociaciones.dao;

import com.asociaciones.model.Rol;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Usuarios, autenticacion y roles por entidad. */
class UsuarioDaoTest extends DaoTestBase {

    @Test
    void usuarioInexistenteOContraseñaIncorrectaNoAutentica() {
        UsuarioDao dao = new UsuarioDao(conn);
        dao.crear("ana", "Ana", null, "clave123".toCharArray());
        assertTrue(dao.autenticar("nadie", "clave123".toCharArray()).isEmpty());
        assertTrue(dao.autenticar("ana", "".toCharArray()).isEmpty());
        assertTrue(dao.autenticar("", "clave123".toCharArray()).isEmpty());
    }

    @Test
    void autenticacionNoDistingueMayusculasEnElNombreDeUsuario() {
        UsuarioDao dao = new UsuarioDao(conn);
        dao.crear("Ana", "Ana", null, "clave123".toCharArray());
        assertTrue(dao.autenticar("ANA", "clave123".toCharArray()).isPresent());
        assertTrue(dao.existeNombre("aNa"));
        assertFalse(dao.existeNombre("otra"));
    }

    @Test
    void nombreDeUsuarioDuplicadoSeRechaza() {
        UsuarioDao dao = new UsuarioDao(conn);
        dao.crear("ana", "Ana", null, "clave123".toCharArray());
        assertThrows(IllegalStateException.class, () -> dao.crear("ana", "Otra", null, "x".toCharArray()));
    }

    @Test
    void cambiarPasswordInvalidaLaAnterior() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "vieja".toCharArray());
        dao.cambiarPassword(id, "nueva".toCharArray());
        assertTrue(dao.autenticar("ana", "vieja".toCharArray()).isEmpty());
        assertTrue(dao.autenticar("ana", "nueva".toCharArray()).isPresent());
    }

    @Test
    void laContraseñaNoSeGuardaEnClaroEnLaBase() throws Exception {
        new UsuarioDao(conn).crear("ana", "Ana", null, "secretisima".toCharArray());
        try (var rs = conn.createStatement().executeQuery("SELECT password_hash FROM usuario")) {
            rs.next();
            assertFalse(rs.getString(1).contains("secretisima"));
        }
    }

    @Test
    void existeAlgunoSoloTrasCrearElPrimerUsuario() {
        UsuarioDao dao = new UsuarioDao(conn);
        assertFalse(dao.existeAlguno());
        dao.crear("ana", "Ana", null, "x".toCharArray());
        assertTrue(dao.existeAlguno());
    }

    @Test
    void rolesPorEntidadSonIndependientesYSePuedenQuitar() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "x".toCharArray());
        dao.asignar(id, entidadId, Rol.ADMIN);
        dao.asignar(id, otraEntidadId, Rol.CONSULTA);
        assertEquals(Rol.ADMIN, dao.rol(id, entidadId).orElseThrow());
        assertEquals(Rol.CONSULTA, dao.rol(id, otraEntidadId).orElseThrow());
        assertEquals(List.of(id), dao.listarPorEntidad(entidadId).stream().map(u -> u.id()).toList());

        dao.desvincular(id, entidadId);
        assertTrue(dao.rol(id, entidadId).isEmpty());
        assertEquals(List.of(otraEntidadId), dao.entidadesDe(id));
        assertTrue(dao.listarPorEntidad(entidadId).isEmpty());
    }

    @Test
    void usuarioSinAsignacionesNoVeEntidades() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "x".toCharArray());
        assertTrue(new EntidadDao(conn).listarActivasDeUsuario(id).isEmpty());
        dao.asignar(id, entidadId, Rol.GESTOR);
        assertEquals(1, new EntidadDao(conn).listarActivasDeUsuario(id).size());
    }

    @Test
    void entidadDesactivadaDesapareceDelAccesoDelUsuario() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "x".toCharArray());
        dao.asignar(id, entidadId, Rol.ADMIN);
        new EntidadDao(conn).desactivar(entidadId);
        assertTrue(dao.entidadesDe(id).isEmpty());
        assertTrue(new EntidadDao(conn).listarActivasDeUsuario(id).isEmpty());
    }

    @Test
    void noSePuedeDegradarAlUltimoAdmin() {
        UsuarioDao dao = new UsuarioDao(conn);
        int ana = dao.crear("ana", "Ana", null, "x".toCharArray());
        int luis = dao.crear("luis", "Luis", null, "x".toCharArray());
        dao.asignar(ana, entidadId, Rol.ADMIN);
        assertThrows(IllegalStateException.class, () -> dao.asignar(ana, entidadId, Rol.CONSULTA));
        assertEquals(Rol.ADMIN, dao.rol(ana, entidadId).orElseThrow());

        dao.asignar(luis, entidadId, Rol.ADMIN);
        dao.asignar(ana, entidadId, Rol.CONSULTA);
        assertEquals(Rol.CONSULTA, dao.rol(ana, entidadId).orElseThrow());
    }

    @Test
    void soloSeRestableceLaPasswordSiSeEsAdminEnTodasSusEntidades() {
        UsuarioDao dao = new UsuarioDao(conn);
        int ana = dao.crear("ana", "Ana", null, "x".toCharArray());
        int luis = dao.crear("luis", "Luis", null, "x".toCharArray());
        dao.asignar(ana, entidadId, Rol.ADMIN);
        dao.asignar(luis, entidadId, Rol.GESTOR);
        assertTrue(dao.puedeRestablecerPassword(ana, luis));

        dao.asignar(luis, otraEntidadId, Rol.ADMIN);
        assertFalse(dao.puedeRestablecerPassword(ana, luis));
        assertTrue(dao.puedeRestablecerPassword(luis, luis));
    }

    @Test
    void soloQuienEsAdminDeAlgunaEntidadPuedeAnadirOtra() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "x".toCharArray());
        dao.asignar(id, entidadId, Rol.CONSULTA);
        assertFalse(dao.esAdminDeAlguna(id));
        dao.asignar(id, otraEntidadId, Rol.ADMIN);
        new EntidadDao(conn).desactivar(otraEntidadId);
        assertTrue(dao.esAdminDeAlguna(id));
    }

    @Test
    void buscarPorNombreDevuelveVacioSiNoExiste() {
        assertTrue(new UsuarioDao(conn).buscarPorNombre("fantasma").isEmpty());
    }
}
