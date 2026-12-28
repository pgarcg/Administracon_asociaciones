package com.asociaciones.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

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
    private static final String PROP_CARPETA = "asociaciones.datos";
    private static final String DB_FILE = "asociaciones.db";
    private static final List<String> CARPETAS_ADJUNTOS = List.of("facturas", "logos", "informes", "reuniones");
    private static Connection connection;

    private DatabaseManager() {
    }

    /**
     * Carpeta de datos. Por orden: la propiedad {@code -Dasociaciones.datos=...}; la carpeta
     * {@code ./data} si ya existe (instalaciones de desarrollo anteriores); y, por defecto, una
     * carpeta del usuario ({@code %LOCALAPPDATA%\ControlAsociaciones\data}), que es escribible
     * aunque la aplicacion este instalada en Archivos de programa y sobrevive a desinstalar.
     */
    public static Path carpetaDatos() {
        String propiedad = System.getProperty(PROP_CARPETA);
        if (propiedad != null && !propiedad.isBlank()) {
            return Paths.get(propiedad);
        }
        Path local = Paths.get(DB_FOLDER);
        if (Files.exists(local.resolve(DB_FILE))) {
            return local;
        }
        String base = System.getenv("LOCALAPPDATA");
        Path raiz = base != null && !base.isBlank()
                ? Paths.get(base, "ControlAsociaciones")
                : Paths.get(System.getProperty("user.home"), ".control-asociaciones");
        return raiz.resolve("data");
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

    /**
     * Cambios de esquema sobre tablas ya existentes. Cada entrada se aplica una sola vez, en orden;
     * la posicion alcanzada se guarda en PRAGMA user_version. Nunca editar ni reordenar las
     * existentes: para cambiar el esquema, añadir una nueva al final.
     */
    private static final List<String> MIGRACIONES = List.of(
            // 1: marca el origen de los apuntes automaticos (cuotas, loterias) para poder deshacerlos.
            "ALTER TABLE movimiento ADD COLUMN origen TEXT",
            // 2: categoria del socio (Festero, Abonado, Colaborador...).
            "ALTER TABLE socio ADD COLUMN categoria TEXT",
            // 3: foto o escaneo de la factura (ruta relativa a la carpeta de datos).
            "ALTER TABLE factura ADD COLUMN imagen TEXT",
            // 4: factura adjunta a un apunte de capital (ruta relativa a la carpeta de datos).
            "ALTER TABLE movimiento ADD COLUMN imagen TEXT",
            // 5: reuniones de la entidad (convocatoria, orden del dia y acta).
            "CREATE TABLE IF NOT EXISTS reunion (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "entidad_id INTEGER NOT NULL REFERENCES entidad(id), fecha TEXT NOT NULL, hora TEXT, "
                    + "lugar TEXT, titulo TEXT NOT NULL, orden_dia TEXT, acta TEXT, realizada INTEGER NOT NULL DEFAULT 0)",
            // 6: logo propio de la entidad (ruta relativa a la carpeta de datos); null = icono predefinido.
            "ALTER TABLE entidad ADD COLUMN logo TEXT");

    private static void migrar(Connection conn) {
        try (Statement st = conn.createStatement()) {
            int version;
            try (var rs = st.executeQuery("PRAGMA user_version")) {
                version = rs.next() ? rs.getInt(1) : 0;
            }
            for (int i = version; i < MIGRACIONES.size(); i++) {
                st.execute(MIGRACIONES.get(i));
                st.execute("PRAGMA user_version = " + (i + 1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo migrar la base de datos", e);
        }
    }

    /** Copia consistente de la base de datos en el fichero indicado (VACUUM INTO). */
    /** Si el destino es un .zip incluye tambien los adjuntos; si no, solo la base de datos. */
    public static synchronized void copiaSeguridad(Path destino) {
        if (esZip(destino)) {
            copiaCompleta(getConnection(), carpetaDatos(), destino);
        } else {
            copiaSeguridad(getConnection(), destino);
        }
    }

    /** Zip con la base de datos y las carpetas de adjuntos (facturas, logos, informes y actas). */
    private static void copiaCompleta(Connection conn, Path datos, Path destino) {
        Path temporal = null;
        try {
            // Se escribe aparte y se mueve al final: si algo falla, no se pierde una copia anterior.
            temporal = Files.createTempDirectory(destino.toAbsolutePath().getParent(), "copia-");
            Path base = temporal.resolve(DB_FILE);
            copiaSeguridad(conn, base);
            Path zip = temporal.resolve("copia.zip");
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
                anadirAlZip(out, base, DB_FILE);
                for (String carpeta : CARPETAS_ADJUNTOS) {
                    Path origen = datos.resolve(carpeta);
                    if (!Files.isDirectory(origen)) {
                        continue;
                    }
                    try (Stream<Path> ficheros = Files.walk(origen)) {
                        for (Path f : ficheros.filter(Files::isRegularFile).toList()) {
                            anadirAlZip(out, f, datos.relativize(f).toString().replace('\\', '/'));
                        }
                    }
                }
            }
            Files.move(zip, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo crear la copia de seguridad: " + e.getMessage(), e);
        } finally {
            borrarCarpeta(temporal);
        }
    }

    private static void anadirAlZip(ZipOutputStream out, Path fichero, String nombre) throws IOException {
        out.putNextEntry(new ZipEntry(nombre));
        Files.copy(fichero, out);
        out.closeEntry();
    }

    private static boolean esZip(Path fichero) {
        return fichero.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    private static void borrarCarpeta(Path carpeta) {
        if (carpeta == null) {
            return;
        }
        try (Stream<Path> rutas = Files.walk(carpeta)) {
            rutas.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignorado) {
            // un temporal huerfano no afecta al funcionamiento
        }
    }

    public static void copiaSeguridad(Connection conn, Path destino) {
        try {
            Files.deleteIfExists(destino);
            try (Statement st = conn.createStatement()) {
                st.execute("VACUUM INTO '" + destino.toAbsolutePath().toString().replace("'", "''") + "'");
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("No se pudo crear la copia de seguridad: " + e.getMessage(), e);
        }
    }

    /**
     * Restaura una copia {@code .zip} (base de datos y adjuntos) o {@code .db} (solo base de datos).
     * Cierra la conexion: la aplicacion debe reiniciarse.
     * Antes de sobrescribir, guarda la base actual como asociaciones.db.antes-de-restaurar.
     */
    public static synchronized void restaurar(Path origen) {
        if (!esZip(origen)) {
            restaurarBase(origen);
            return;
        }
        Path temporal = null;
        try {
            temporal = Files.createTempDirectory("restaurar-");
            extraer(origen, temporal);
            restaurarBase(temporal.resolve(DB_FILE));
            try (Stream<Path> ficheros = Files.walk(temporal)) {
                for (Path f : ficheros.filter(Files::isRegularFile).toList()) {
                    Path relativa = temporal.relativize(f);
                    if (relativa.getNameCount() > 1) {
                        Path destino = carpetaDatos().resolve(relativa);
                        Files.createDirectories(destino.getParent());
                        Files.copy(f, destino, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo restaurar la copia: " + e.getMessage(), e);
        } finally {
            borrarCarpeta(temporal);
        }
    }

    /** Extrae solo la base de datos y las carpetas de adjuntos, sin salirse nunca del destino. */
    private static void extraer(Path zip, Path carpeta) throws IOException {
        try (ZipFile z = new ZipFile(zip.toFile())) {
            for (ZipEntry e : Collections.list(z.entries())) {
                Path destino = carpeta.resolve(e.getName()).normalize();
                if (e.isDirectory() || !destino.startsWith(carpeta)) {
                    continue;
                }
                Path relativa = carpeta.relativize(destino);
                if (relativa.toString().equals(DB_FILE)
                        || CARPETAS_ADJUNTOS.contains(relativa.getName(0).toString())) {
                    Files.createDirectories(destino.getParent());
                    try (InputStream in = z.getInputStream(e)) {
                        Files.copy(in, destino, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (ZipException e) {
            throw new IllegalArgumentException("El fichero no es una copia válida de esta aplicación", e);
        }
    }

    private static void restaurarBase(Path origen) {
        if (!Files.isRegularFile(origen)) {
            throw new IllegalArgumentException("El fichero no es una copia válida de esta aplicación");
        }
        try (Connection prueba = DriverManager.getConnection("jdbc:sqlite:" + origen.toAbsolutePath());
             Statement st = prueba.createStatement();
             var rs = st.executeQuery("SELECT COUNT(*) FROM entidad")) {
            rs.next(); // si no es una base valida de la aplicacion, lanza SQLException
        } catch (SQLException e) {
            throw new IllegalArgumentException("El fichero no es una copia válida de esta aplicación", e);
        }
        close();
        try {
            Path actual = carpetaDatos().resolve(DB_FILE);
            if (Files.exists(actual)) {
                Files.copy(actual, carpetaDatos().resolve(DB_FILE + ".antes-de-restaurar"),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            Files.copy(origen, actual, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo restaurar la copia: " + e.getMessage(), e);
        }
    }

    private static Connection openConnection() {
        try {
            Path folder = carpetaDatos();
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

    public static void aplicarEsquema(Connection conn) {
        aplicarEsquemaBase(conn);
        migrar(conn);
    }

    private static void aplicarEsquemaBase(Connection conn) {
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
