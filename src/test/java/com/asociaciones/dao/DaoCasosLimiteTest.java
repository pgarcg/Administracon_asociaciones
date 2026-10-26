package com.asociaciones.dao;

import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Cuota;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Movimiento;
import com.asociaciones.model.Participacion;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Socio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Casos limite de los DAOs: restricciones, transacciones, aislamiento entre entidades y estados. */
class DaoCasosLimiteTest {

    private Connection conn;
    private int entidadId;
    private int otraEntidadId;

    @BeforeEach
    void preparar() throws Exception {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        conn.createStatement().execute("PRAGMA foreign_keys = ON");
        DatabaseManager.aplicarEsquema(conn);
        entidadId = new EntidadDao(conn).crear(new Entidad("Uno", 1, 1));
        otraEntidadId = new EntidadDao(conn).crear(new Entidad("Dos", 2, null));
    }

    @AfterEach
    void cerrar() throws Exception {
        conn.close();
    }

    private int socio(int entidad, String nombre) {
        return new SocioDao(conn).crear(new Socio(null, entidad, nombre, null, null, null, null, null));
    }

    private Factura factura(int entidad, Factura.Tipo tipo, Factura.Documento doc, String numero, String fecha,
                            Integer cuotaId, Integer partId, FacturaLinea... lineas) {
        return new Factura(null, entidad, tipo, doc, numero, fecha, "Tercero", null, null, null, "Varios", null,
                Factura.Estado.PENDIENTE, null, cuotaId, partId, List.of(lineas));
    }

    private static FacturaLinea linea(double cant, double precio, double iva) {
        return new FacturaLinea(null, "Concepto", cant, precio, iva);
    }

    // ---------------------------------------------------------------- entidades / catalogos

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

    // ---------------------------------------------------------------- usuarios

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
    void buscarPorNombreDevuelveVacioSiNoExiste() {
        assertTrue(new UsuarioDao(conn).buscarPorNombre("fantasma").isEmpty());
    }

    // ---------------------------------------------------------------- socios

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

    // ---------------------------------------------------------------- cuotas y capital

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

    private void assertAutoCommit() {
        try {
            assertTrue(conn.getAutoCommit());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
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

    // ---------------------------------------------------------------- loterias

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

    // ---------------------------------------------------------------- facturas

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
    void datosConComillasYSimbolosSeGuardanSinInyeccionSql() {
        SocioDao dao = new SocioDao(conn);
        String raro = "Robert'); DROP TABLE socio;--";
        int id = dao.crear(new Socio(null, entidadId, raro, null, null, null, null, null));
        assertEquals(raro, dao.listar(entidadId, true).get(0).nombre());
        assertTrue(id > 0);
        assertEquals(1, new SocioDao(conn).listar(entidadId, true).size());
    }

    @Test
    void textoUnicodeSeConservaIntacto() {
        String nombre = "Peña «Els Cavallers» – Dolçaina ñ 日本";
        new EntidadDao(conn).crear(new Entidad(nombre, 1, null));
        assertTrue(new EntidadDao(conn).listarActivas().stream().anyMatch(e -> e.getNombre().equals(nombre)));
    }

    @Test
    void jdbcActualizarDevuelveIdSoloEnInsert() {
        int id = com.asociaciones.db.Jdbc.actualizar(conn,
                "INSERT INTO entidad (nombre, tipo_entidad_id) VALUES (?, 1)", "Nueva");
        assertTrue(id > 0);
        assertEquals(0, com.asociaciones.db.Jdbc.actualizar(conn, "UPDATE entidad SET nombre = ? WHERE id = ?", "N2", id));
        assertEquals(0, com.asociaciones.db.Jdbc.escalar(conn, "SELECT COUNT(*) FROM entidad WHERE id = ?", 987654), 0);
        assertEquals(0, com.asociaciones.db.Jdbc.escalar(conn, "SELECT 1 WHERE 0 = 1"), 0);
    }
}
