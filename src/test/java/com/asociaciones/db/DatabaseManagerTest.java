package com.asociaciones.db;

import com.asociaciones.dao.EntidadDao;
import com.asociaciones.dao.TipoEntidadDao;
import com.asociaciones.model.Entidad;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseManagerTest {

    private static final String PROP = "asociaciones.datos";

    @TempDir
    Path tmp;

    private String propAnterior;

    @BeforeEach
    void fijarCarpeta() {
        propAnterior = System.getProperty(PROP);
        System.setProperty(PROP, tmp.resolve("data").toString());
        DatabaseManager.close();
    }

    @AfterEach
    void restaurarEntorno() {
        DatabaseManager.close();
        if (propAnterior == null) {
            System.clearProperty(PROP);
        } else {
            System.setProperty(PROP, propAnterior);
        }
    }

    private static Connection memoria() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite::memory:");
        c.createStatement().execute("PRAGMA foreign_keys = ON");
        return c;
    }

    private static Set<String> columnas(Connection c, String tabla) throws SQLException {
        Set<String> r = new HashSet<>();
        try (ResultSet rs = c.createStatement().executeQuery("PRAGMA table_info(" + tabla + ")")) {
            while (rs.next()) {
                r.add(rs.getString("name"));
            }
        }
        return r;
    }

    @Test
    void laPropiedadMandaSobreLaCarpetaDeDatos() {
        assertEquals(tmp.resolve("data"), DatabaseManager.carpetaDatos());
    }

    @Test
    void primerArranqueCreaCarpetaBaseYEsquema() {
        assertFalse(Files.exists(tmp.resolve("data")));
        Connection c = DatabaseManager.getConnection();
        assertTrue(Files.exists(tmp.resolve("data").resolve("asociaciones.db")));
        assertEquals(5, new TipoEntidadDao(c).listarTodos().size());
        assertFalse(new EntidadDao(c).existeAlgunaEntidad());
    }

    @Test
    void getConnectionDevuelveSiempreLaMismaConexion() {
        assertSame(DatabaseManager.getConnection(), DatabaseManager.getConnection());
    }

    @Test
    void foreignKeysEstanActivasEnLaConexionReal() throws Exception {
        Connection c = DatabaseManager.getConnection();
        try (ResultSet rs = c.createStatement().executeQuery("PRAGMA foreign_keys")) {
            assertEquals(1, rs.getInt(1));
        }
    }

    @Test
    void losDatosSobrevivenACerrarYReabrir() {
        new EntidadDao(DatabaseManager.getConnection()).crear(new Entidad("Persistente", 1, 1));
        DatabaseManager.close();
        var lista = new EntidadDao(DatabaseManager.getConnection()).listarActivas();
        assertEquals(1, lista.size());
        assertEquals("Persistente", lista.get(0).getNombre());
    }

    @Test
    void cerrarDosVecesNoFalla() {
        DatabaseManager.getConnection();
        DatabaseManager.close();
        DatabaseManager.close();
    }

    @Test
    void aplicarElEsquemaVariasVecesEsIdempotente() throws Exception {
        try (Connection c = memoria()) {
            DatabaseManager.aplicarEsquema(c);
            new EntidadDao(c).crear(new Entidad("A", 1, 1));
            DatabaseManager.aplicarEsquema(c);
            DatabaseManager.aplicarEsquema(c);
            assertEquals(1, new EntidadDao(c).listarActivas().size());
            assertEquals(5, new TipoEntidadDao(c).listarTodos().size());
        }
    }

    @Test
    void migracionesAnadenColumnasYFijanVersion() throws Exception {
        try (Connection c = memoria()) {
            DatabaseManager.aplicarEsquema(c);
            assertTrue(columnas(c, "movimiento").contains("origen"));
            assertTrue(columnas(c, "socio").contains("categoria"));
            assertTrue(columnas(c, "factura").contains("imagen"));
            assertTrue(columnas(c, "movimiento").contains("imagen"));
            assertTrue(columnas(c, "entidad").contains("logo"));
            assertFalse(columnas(c, "reunion").isEmpty());
            try (ResultSet rs = c.createStatement().executeQuery("PRAGMA user_version")) {
                // 6 migraciones a dia de hoy; sube con cada una nueva, nunca baja.
                assertTrue(rs.getInt(1) >= 6);
            }
        }
    }

    @Test
    void actualizaUnaBaseAntiguaSinPerderDatos() throws Exception {
        // Simula una instalacion previa que solo llego a la migracion 1, con datos dentro.
        Path vieja = tmp.resolve("vieja.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + vieja)) {
            c.createStatement().execute("PRAGMA foreign_keys = ON");
            DatabaseManager.aplicarEsquema(c);
            c.createStatement().execute("INSERT INTO entidad (nombre, tipo_entidad_id) VALUES ('Antigua', 1)");
            c.createStatement().execute("INSERT INTO socio (entidad_id, nombre) VALUES (1, 'Socio viejo')");
            c.createStatement().execute("ALTER TABLE socio DROP COLUMN categoria");
            c.createStatement().execute("ALTER TABLE factura DROP COLUMN imagen");
            c.createStatement().execute("ALTER TABLE movimiento DROP COLUMN imagen");
            c.createStatement().execute("ALTER TABLE entidad DROP COLUMN logo");
            c.createStatement().execute("DROP TABLE reunion");
            c.createStatement().execute("PRAGMA user_version = 1");
        }
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + vieja)) {
            c.createStatement().execute("PRAGMA foreign_keys = ON");
            DatabaseManager.aplicarEsquema(c);
            assertTrue(columnas(c, "socio").contains("categoria"));
            assertTrue(columnas(c, "factura").contains("imagen"));
            assertTrue(columnas(c, "movimiento").contains("imagen"));
            assertTrue(columnas(c, "entidad").contains("logo"));
            assertFalse(columnas(c, "reunion").isEmpty());
            try (ResultSet rs = c.createStatement().executeQuery("SELECT nombre FROM socio")) {
                assertTrue(rs.next());
                assertEquals("Socio viejo", rs.getString(1));
            }
        }
    }

    @Test
    void copiaDeSeguridadConRutaConComillaSimple() throws Exception {
        Path carpeta = Files.createDirectories(tmp.resolve("o'brien"));
        try (Connection c = memoria()) {
            DatabaseManager.aplicarEsquema(c);
            Path destino = carpeta.resolve("copia.db");
            DatabaseManager.copiaSeguridad(c, destino);
            assertTrue(Files.size(destino) > 0);
        }
    }

    @Test
    void copiaDeSeguridadSobrescribeUnaCopiaAnterior() throws Exception {
        Path destino = tmp.resolve("copia.db");
        Files.writeString(destino, "basura");
        try (Connection c = memoria()) {
            DatabaseManager.aplicarEsquema(c);
            DatabaseManager.copiaSeguridad(c, destino);
        }
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + destino);
             ResultSet rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM tipo_entidad")) {
            assertEquals(5, rs.getInt(1));
        }
    }

    @Test
    void copiaDeSeguridadEnCarpetaInexistenteFallaConMensajeClaro() throws Exception {
        try (Connection c = memoria()) {
            DatabaseManager.aplicarEsquema(c);
            var ex = assertThrows(IllegalStateException.class,
                    () -> DatabaseManager.copiaSeguridad(c, tmp.resolve("no/existe/copia.db")));
            assertTrue(ex.getMessage().startsWith("No se pudo crear la copia de seguridad"));
        }
    }

    @Test
    void copiaYRestauracionRecuperanLosDatos() throws Exception {
        Connection c = DatabaseManager.getConnection();
        new EntidadDao(c).crear(new Entidad("Original", 1, 1));
        Path copia = tmp.resolve("copia.db");
        DatabaseManager.copiaSeguridad(copia);

        new EntidadDao(c).crear(new Entidad("Posterior", 1, 1));
        assertEquals(2, new EntidadDao(c).listarActivas().size());

        DatabaseManager.restaurar(copia);

        var restauradas = new EntidadDao(DatabaseManager.getConnection()).listarActivas();
        assertEquals(1, restauradas.size());
        assertEquals("Original", restauradas.get(0).getNombre());
        assertTrue(Files.exists(tmp.resolve("data").resolve("asociaciones.db.antes-de-restaurar")));
    }

    @Test
    void laCopiaZipRecuperaBaseYAdjuntos() throws Exception {
        com.asociaciones.db.Jdbc.actualizar(DatabaseManager.getConnection(), "INSERT INTO entidad (nombre, tipo_entidad_id) VALUES ('Original', 1)");
        Path factura = tmp.resolve("data").resolve("facturas").resolve("gasto-1.pdf");
        Files.createDirectories(factura.getParent());
        Files.writeString(factura, "contenido");
        Path copia = tmp.resolve("copia.zip");
        DatabaseManager.copiaSeguridad(copia);

        Files.delete(factura);
        com.asociaciones.db.Jdbc.actualizar(DatabaseManager.getConnection(), "DELETE FROM entidad");
        DatabaseManager.restaurar(copia);

        assertEquals("contenido", Files.readString(factura));
        try (ResultSet rs = DatabaseManager.getConnection().createStatement()
                .executeQuery("SELECT nombre FROM entidad")) {
            rs.next();
            assertEquals("Original", rs.getString(1));
        }
    }

    @Test
    void unZipSinBaseDeDatosSeRechazaSinExtraerFueraDeLaCarpeta() throws Exception {
        Path zip = tmp.resolve("ajeno.zip");
        try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip))) {
            out.putNextEntry(new java.util.zip.ZipEntry("../fuera.txt"));
            out.write(1);
        }
        assertThrows(IllegalArgumentException.class, () -> DatabaseManager.restaurar(zip));
        assertFalse(Files.exists(zip.getParent().resolveSibling("fuera.txt")));
    }

    @Test
    void restaurarUnFicheroQueNoEsUnaBaseDeLaAppSeRechazaYNoTocaLaActual() throws Exception {
        new EntidadDao(DatabaseManager.getConnection()).crear(new Entidad("Intacta", 1, 1));
        Path ajeno = tmp.resolve("ajeno.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + ajeno)) {
            c.createStatement().execute("CREATE TABLE otra (x INTEGER)");
        }
        assertThrows(IllegalArgumentException.class, () -> DatabaseManager.restaurar(ajeno));
        Path texto = tmp.resolve("texto.db");
        Files.writeString(texto, "esto no es sqlite");
        assertThrows(IllegalArgumentException.class, () -> DatabaseManager.restaurar(texto));

        var lista = new EntidadDao(DatabaseManager.getConnection()).listarActivas();
        assertEquals("Intacta", lista.get(0).getNombre());
    }
}
