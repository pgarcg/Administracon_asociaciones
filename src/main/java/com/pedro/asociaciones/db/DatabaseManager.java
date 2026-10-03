package com.pedro.asociaciones.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Gestiona la conexion a la base de datos SQLite embebida y se asegura de
 * que el esquema inicial (catalogos de tipo/subtipo de entidad, tablas de
 * entidad, usuario, etc.) existe antes de que arranque la interfaz.
 *
 * El fichero de base de datos se guarda junto a la instalacion, en una
 * carpeta "data" al lado del jar/carpeta de trabajo, para que sea facil de
 * localizar y hacer copia de seguridad.
 */
public final class DatabaseManager {

    private static final String DB_FOLDER = "data";
    private static final String DB_FILE = "asociaciones.db";
    private static Connection connection;

    private DatabaseManager() {
    }

    public static synchronized Connection getConnection() {
        if (connection == null) {
            connection = openConnection();
            aplicarEsquema(connection);
        }
        return connection;
    }

    public static synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                // Al cerrar la aplicacion no hay nada mas que hacer.
            } finally {
                connection = null;
            }
        }
    }

    private static Connection openConnection() {
        try {
            Path folder = Paths.get(DB_FOLDER);
            if (!Files.exists(folder)) {
                Files.createDirectories(folder);
            }
            Path dbPath = folder.resolve(DB_FILE);
            String url = "jdbc:sqlite:" + dbPath.toAbsolutePath();
            Connection conn = DriverManager.getConnection(url);
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            return conn;
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("No se pudo abrir la base de datos local", e);
        }
    }

    private static void aplicarEsquema(Connection conn) {
        String sql = leerRecursoSchema();
        try (Statement st = conn.createStatement()) {
            for (String sentencia : sql.split(";")) {
                String trimmed = sentencia.strip();
                if (!trimmed.isEmpty()) {
                    st.execute(trimmed);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo inicializar el esquema de la base de datos", e);
        }
    }

    private static String leerRecursoSchema() {
        try (InputStream in = DatabaseManager.class.getResourceAsStream("/db/schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra el recurso /db/schema.sql en el classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el esquema SQL", e);
        }
    }
}
