package com.asociaciones;

import com.asociaciones.dao.CuotaDao;
import com.asociaciones.dao.EntidadDao;
import com.asociaciones.dao.LoteriaDao;
import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.dao.SocioDao;
import com.asociaciones.dao.UsuarioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Cuota;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Movimiento;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Socio;
import com.asociaciones.util.PasswordUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositorioTest {

    private Connection conn;
    private int entidadId;

    @BeforeEach
    void preparar() throws Exception {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        conn.createStatement().execute("PRAGMA foreign_keys = ON");
        DatabaseManager.aplicarEsquema(conn);
        entidadId = new EntidadDao(conn).crear(new Entidad("Falla Test", 1, 1));
    }

    @AfterEach
    void cerrar() throws Exception {
        conn.close();
    }

    @Test
    void passwordSeVerificaYNoSeGuardaEnClaro() {
        String hash = PasswordUtil.hash("secreto1".toCharArray());
        assertTrue(PasswordUtil.verificar("secreto1".toCharArray(), hash));
        assertFalse(PasswordUtil.verificar("otra".toCharArray(), hash));
        assertFalse(hash.contains("secreto1"));
    }

    @Test
    void autenticaYAsignaRoles() {
        UsuarioDao dao = new UsuarioDao(conn);
        int id = dao.crear("ana", "Ana", null, "clave123".toCharArray());
        dao.asignar(id, entidadId, Rol.GESTOR);
        assertTrue(dao.autenticar("ANA", "clave123".toCharArray()).isPresent());
        assertTrue(dao.autenticar("ana", "mala".toCharArray()).isEmpty());
        assertEquals(Rol.GESTOR, dao.rol(id, entidadId).orElseThrow());
        dao.asignar(id, entidadId, Rol.ADMIN);
        assertEquals(Rol.ADMIN, dao.rol(id, entidadId).orElseThrow());
    }

    @Test
    void cobrarCuotaGeneraIngresoEnCapital() {
        SocioDao socios = new SocioDao(conn);
        int socioId = socios.crear(new Socio(null, entidadId, "Luis", null, null, null, null, null));
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, socioId, "Cuota 2026", 50, "2026-01-01", false, null));
        assertEquals(50, cuotas.totalPendiente(entidadId), 0.001);

        Cuota c = cuotas.listarPorSocio(socioId).get(0);
        cuotas.cobrar(c, entidadId, "Luis");

        assertEquals(0, cuotas.totalPendiente(entidadId), 0.001);
        assertEquals(50, new MovimientoDao(conn).saldo(entidadId), 0.001);
    }

    @Test
    void bajaYReactivacionDeSocio() {
        SocioDao socios = new SocioDao(conn);
        int id = socios.crear(new Socio(null, entidadId, "Eva", null, null, null, null, null));
        socios.darDeBaja(id);
        assertEquals(0, socios.listar(entidadId, false).size());
        assertEquals(1, socios.listar(entidadId, true).size());
        socios.reactivar(id);
        assertEquals(1, socios.listar(entidadId, false).size());
    }

    @Test
    void saldoEsIngresosMenosGastos() {
        MovimientoDao dao = new MovimientoDao(conn);
        dao.crear(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.INGRESO, null, "a", 100));
        dao.crear(new Movimiento(null, entidadId, "2026-01-02", Movimiento.Tipo.GASTO, null, "b", 30));
        assertEquals(70, dao.saldo(entidadId), 0.001);
    }

    @Test
    void repartoDePremioPorParticipacion() {
        LoteriaDao dao = new LoteriaDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "Navidad", "12345", null, 5, 100, null));
        dao.registrarPremio(id, 1000.0);
        Loteria l = dao.listar(entidadId).get(0);
        assertEquals(10, l.premioPorParticipacion(), 0.001);
    }

    @Test
    void anularCobroDeshaceElIngreso() {
        int socioId = new SocioDao(conn).crear(new Socio(null, entidadId, "Rosa", null, null, null, null, null));
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, socioId, "Cuota", 40, "2026-01-01", false, null));
        cuotas.cobrar(cuotas.listarPorSocio(socioId).get(0), entidadId, "Rosa");
        MovimientoDao mov = new MovimientoDao(conn);
        assertEquals(40, mov.saldo(entidadId), 0.001);

        cuotas.anularCobro(cuotas.listarPorSocio(socioId).get(0));

        assertEquals(0, mov.saldo(entidadId), 0.001);
        assertEquals(40, cuotas.totalPendiente(entidadId), 0.001);
    }

    @Test
    void eliminarLoteriaBorraSusIngresos() {
        LoteriaDao dao = new LoteriaDao(conn);
        MovimientoDao mov = new MovimientoDao(conn);
        int id = dao.crear(new Loteria(null, entidadId, "Niño", "999", null, 5, 10, null));
        int part = dao.crearParticipacion(new com.asociaciones.model.Participacion(null, id, null, "Ext", 2, true));
        mov.crearConOrigen(new Movimiento(null, entidadId, "2026-01-01", Movimiento.Tipo.INGRESO, "Loterías", "x", 10), "PART:" + part);
        assertEquals(10, mov.saldo(entidadId), 0.001);
        dao.eliminar(id);
        assertEquals(0, mov.saldo(entidadId), 0.001);
    }

    @Test
    void migracionesFijanLaVersionYAnadenOrigen() throws Exception {
        try (var rs = conn.createStatement().executeQuery("PRAGMA user_version")) {
            assertTrue(rs.getInt(1) >= 1);
        }
        assertFalse(new MovimientoDao(conn).esAutomatico(1));
    }

    @Test
    void copiaDeSeguridadEsUnaBaseValida() throws Exception {
        java.nio.file.Path f = java.nio.file.Files.createTempFile("copia", ".db");
        DatabaseManager.copiaSeguridad(conn, f);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + f);
             var rs = c.createStatement().executeQuery("SELECT nombre FROM entidad")) {
            assertTrue(rs.next());
            assertEquals("Falla Test", rs.getString(1));
        }
        java.nio.file.Files.deleteIfExists(f);
    }

    private com.asociaciones.model.Factura nueva(com.asociaciones.model.Factura.Tipo tipo,
                                                 com.asociaciones.model.Factura.Documento doc, String numero,
                                                 Integer cuotaId, Integer partId, double precio, double iva) {
        return new com.asociaciones.model.Factura(null, entidadId, tipo, doc, numero, "2026-03-10", "Cliente SL", "B123",
                null, null, "Alquiler de material", null, com.asociaciones.model.Factura.Estado.PENDIENTE, null,
                cuotaId, partId, java.util.List.of(new com.asociaciones.model.FacturaLinea(null, "Equipo sonido", 2, precio, iva)));
    }

    @Test
    void facturasEmitidasSeNumeranCorrelativamenteYCalculanIva() {
        var dao = new com.asociaciones.dao.FacturaDao(conn);
        var a = dao.crear(nueva(com.asociaciones.model.Factura.Tipo.EMITIDA, com.asociaciones.model.Factura.Documento.FACTURA, "", null, null, 100, 21));
        var b = dao.crear(nueva(com.asociaciones.model.Factura.Tipo.EMITIDA, com.asociaciones.model.Factura.Documento.FACTURA, "", null, null, 10, 0));
        var r = dao.crear(nueva(com.asociaciones.model.Factura.Tipo.EMITIDA, com.asociaciones.model.Factura.Documento.RECIBO, "", null, null, 10, 0));
        assertEquals("F-2026/0001", a.numero());
        assertEquals("F-2026/0002", b.numero());
        assertEquals("R-2026/0001", r.numero());
        assertEquals(242, a.total(), 0.001);
        assertEquals(42, a.iva(), 0.001);
    }

    @Test
    void facturaRecibidaPagadaGeneraGastoYAnularLoDeshace() {
        var dao = new com.asociaciones.dao.FacturaDao(conn);
        var f = dao.crear(nueva(com.asociaciones.model.Factura.Tipo.RECIBIDA, com.asociaciones.model.Factura.Documento.FACTURA, "A-77", null, null, 50, 0));
        dao.marcarPagada(f);
        assertEquals(-100, new MovimientoDao(conn).saldo(entidadId), 0.001);
        dao.anular(f);
        assertEquals(0, new MovimientoDao(conn).saldo(entidadId), 0.001);
        assertEquals(com.asociaciones.model.Factura.Estado.ANULADA, dao.listar(entidadId).get(0).estado());
    }

    @Test
    void facturaDeCuotaNoDuplicaIngresoYSigueElCobro() {
        int socioId = new SocioDao(conn).crear(new Socio(null, entidadId, "Pau", "1A", null, null, null, null));
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, socioId, "Cuota", 30, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(socioId).get(0);
        var dao = new com.asociaciones.dao.FacturaDao(conn);
        var f = dao.crear(nueva(com.asociaciones.model.Factura.Tipo.EMITIDA, com.asociaciones.model.Factura.Documento.FACTURA, "", c.id(), null, 30, 0));
        assertEquals(com.asociaciones.model.Factura.Estado.PENDIENTE, dao.listar(entidadId).get(0).estado());

        cuotas.cobrar(c, entidadId, "Pau");
        assertEquals(com.asociaciones.model.Factura.Estado.PAGADA, dao.listar(entidadId).get(0).estado());
        assertEquals(30, new MovimientoDao(conn).saldo(entidadId), 0.001); // solo el de la cuota
        assertTrue(dao.buscarPorCuota(c.id()).isPresent());

        cuotas.anularCobro(c);
        assertEquals(com.asociaciones.model.Factura.Estado.PENDIENTE, dao.listar(entidadId).get(0).estado());
        boolean bloqueada = false;
        try {
            cuotas.eliminarPendiente(c.id());
        } catch (IllegalStateException e) {
            bloqueada = true;
        }
        assertTrue(bloqueada);
    }

    @Test
    void htmlDeLaFacturaContieneNumeroTotalYEscapaTexto() {
        var dao = new com.asociaciones.dao.FacturaDao(conn);
        var f = nueva(com.asociaciones.model.Factura.Tipo.EMITIDA, com.asociaciones.model.Factura.Documento.FACTURA, "", null, null, 10, 0);
        f = new com.asociaciones.model.Factura(f.id(), f.entidadId(), f.tipo(), f.documento(), f.numero(), f.fecha(), "Bar <b>&</b>",
                f.terceroNif(), f.terceroDireccion(), null, f.categoria(), f.notas(), f.estado(), null, null, null, f.lineas());
        var guardada = dao.crear(f);
        Entidad e = new EntidadDao(conn).listarActivas().get(0);
        String html = com.asociaciones.util.FacturaHtml.generar(e, guardada);
        assertTrue(html.contains("F-2026/0001"));
        assertTrue(html.contains("20,00"));
        assertFalse(html.contains("<b>&</b>"));
        assertTrue(html.contains("Bar &lt;b&gt;&amp;&lt;/b&gt;"));
    }

    @Test
    void importesNoFinitosSeRechazan() {
        for (String malo : new String[]{"NaN", "Infinity", "-Infinity", "abc", ""}) {
            boolean rechazado = false;
            try {
                com.asociaciones.ui.Ui.parseImporte(malo);
            } catch (IllegalArgumentException e) {
                rechazado = true;
            }
            assertTrue(rechazado);
        }
        assertEquals(12.5, com.asociaciones.ui.Ui.parseImporte("12,5"), 0.0001);
    }

    @Test
    void noSePuedeCobrarDosVecesLaMismaCuota() {
        int socioId = new SocioDao(conn).crear(new Socio(null, entidadId, "Ines", null, null, null, null, null));
        CuotaDao cuotas = new CuotaDao(conn);
        cuotas.crear(new Cuota(null, socioId, "Cuota", 20, "2026-01-01", false, null));
        Cuota c = cuotas.listarPorSocio(socioId).get(0);
        cuotas.cobrar(c, entidadId, "Ines");
        boolean fallo = false;
        try {
            cuotas.cobrar(c, entidadId, "Ines");
        } catch (IllegalStateException e) {
            fallo = true;
        }
        assertTrue(fallo);
        assertEquals(20, new MovimientoDao(conn).saldo(entidadId), 0.001);
    }

    @Test
    void entidadDesactivadaDejaDeListarse() {
        EntidadDao dao = new EntidadDao(conn);
        dao.desactivar(entidadId);
        assertTrue(dao.listarActivas().isEmpty());
    }
}
