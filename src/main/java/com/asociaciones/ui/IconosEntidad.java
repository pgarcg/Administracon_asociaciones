package com.asociaciones.ui;

import com.asociaciones.dao.SubtipoEntidadDao;
import com.asociaciones.dao.TipoEntidadDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.TipoEntidad;
import com.asociaciones.model.TipoEntidadCodigo;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Iconos predeterminados de cada clase de entidad (pelota de futbol, peon de ajedrez, clave de sol...).
 * Son trazados de linea en una rejilla de 24x24; el color lo da el estilo {@code .entidad-svg}.
 * Se eligen por el nombre del subtipo/disciplina y, si no se reconoce, por el tipo de entidad.
 */
public final class IconosEntidad {

    private static final String CIRCULO = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z";

    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("futbol", CIRCULO + "M12 8.8L15.04 11.01L13.88 14.59L10.12 14.59L8.96 11.01Z"
                    + "M12 8.8V3M15.04 11.01L20.56 9.22M13.88 14.59L17.29 19.28M10.12 14.59L6.71 19.28M8.96 11.01L3.44 9.22"),
            Map.entry("baloncesto", CIRCULO + "M12 3v18M3 12h18M5.6 5.6A9 9 0 0 1 5.6 18.4M18.4 5.6A9 9 0 0 0 18.4 18.4"),
            Map.entry("voleibol", CIRCULO + "M12 12C12 7.5 9.5 4.2 7 3.8M12 12C15.8 9.8 19.6 10 20.9 11.6M12 12C9.5 15.8 10 19.6 12.6 21"),
            Map.entry("balonmano", CIRCULO + "M3.4 9.2Q12 12.6 20.6 9.2M3.4 14.8Q12 11.4 20.6 14.8M12 3Q9 12 12 21"),
            Map.entry("tenis", CIRCULO + "M5 6.3C8.6 9 8.6 15 5 17.7M19 6.3C15.4 9 15.4 15 19 17.7"),
            Map.entry("padel", "M12 2.5C15.6 2.5 18 5.1 18 8.8S15.6 15.5 12 15.5S6 12.5 6 8.8S8.4 2.5 12 2.5zM12 15.5V21.5"
                    + "M10 6.5h.6M13.4 6.5h.6M10 9.5h.6M13.4 9.5h.6"),
            Map.entry("ciclismo", "M2.5 17a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0zM14.5 17a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z"
                    + "M6 17L9 10H16L18 17M9 10L12.5 17H6M16 10L15 6.5H17.5M8 7.5H11M9.5 7.5L9 10"),
            Map.entry("atletismo", "M14 4.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z"
                    + "M8 21l3-5.5 3 2.5v4M11 15.5L13.5 9 9 10.5 7 13.5M13.5 9l2.5 3.5H19.5"),
            Map.entry("natacion", "M15.7 7.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0zM6 13L11.5 9l3.5 4"
                    + "M2 17c2 0 2-1.5 4-1.5s2 1.5 4 1.5 2-1.5 4-1.5 2 1.5 4 1.5 2-1.5 4-1.5"
                    + "M2 21c2 0 2-1.5 4-1.5s2 1.5 4 1.5 2-1.5 4-1.5 2 1.5 4 1.5 2-1.5 4-1.5"),
            Map.entry("ajedrez", "M9.5 6.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM8.5 10.5h7"
                    + "M10 10.5C10 14.5 8.5 17 7 19H17C15.5 17 14 14.5 14 10.5M5.5 21.5h13"),
            Map.entry("trofeo", "M8 3.5h8V9a4 4 0 0 1 -8 0zM8 5.5H5a3 3 0 0 0 3 4.5M16 5.5h3a3 3 0 0 1 -3 4.5"
                    + "M12 13v4M8.5 21h7M9.5 17h5v4h-5z"),
            Map.entry("clave", "M12.5 21.5c-1.6.6-3.2-.2-3.2-1.7s2.4-1.8 2.6 0L11 3.8c0-1.4 2.8-1.9 2.8.6 0 2.8-6.8 5.2-6.8 9.8"
                    + " 0 2.8 2.3 4.4 5 4.4 2.5 0 4-1.6 4-3.6 0-2-1.6-3.2-3.3-3.2-1.8 0-3 1.3-3 2.8"),
            Map.entry("notas", "M9 18V5l11-2v13M9 9l11-2M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM14 16a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z"),
            Map.entry("trompeta", "M3 9.5v5M3 12h10l7-5v10l-7-5M7 12v3.5h4V12"),
            Map.entry("flauta", "M3.5 18.5L17 5M5.5 20.5L19 7M3.5 18.5L5.5 20.5M17 5L19 7"
                    + "M8.2 15.5h.4M10.7 13h.4M13.2 10.5h.4"),
            Map.entry("cruz", "M12 2.5v19M6.5 8h11"),
            Map.entry("llama", "M12 2.5c1 3.5 5.5 5.5 5.5 11a5.5 5.5 0 0 1 -11 0c0-3 1.5-4.5 2.5-6 .5 2 1.5 3 2.5 3 0-3-.5-5 .5-8z"),
            Map.entry("toro", "M3.5 4.5c0 3 2 5 4.5 5M20.5 4.5c0 3-2 5-4.5 5M8 9.5h8l-1.2 7.5c-.4 2-1.4 3-2.8 3s-2.4-1-2.8-3z"
                    + "M10.2 13h.3M13.5 13h.3"),
            Map.entry("banderines", "M2 5c6 3 14 3 20 0M4.5 6.2L6 11.5 8 7.2M10 7.3L12 12.5 14 7.3M16 7.2L18 11.5 19.5 6.2"),
            Map.entry("fiesta", "M12 12V3M12 12L18.4 5.6M12 12H21M12 12L5.6 5.6M12 12H3M12 12L8 20.5M12 12L16 20.5"),
            Map.entry("sede", "M3 21h18M5 21V10l7-5 7 5v11M10 21v-5h4v5"));

    /** Palabra clave (sin acentos, en minusculas) contenida en el nombre del subtipo -> icono. El orden importa. */
    private static final Map<String, String> CLAVES = new LinkedHashMap<>();

    static {
        for (var par : List.of(
                "futbol:futbol", "futsal:futbol",
                "balonc:baloncesto", "basket:baloncesto",
                "balonm:balonmano",
                "volei:voleibol", "voley:voleibol",
                "padel:padel", "tenis:tenis", "pelota:tenis",
                "cicl:ciclismo", "bici:ciclismo",
                "atlet:atletismo", "correr:atletismo", "running:atletismo",
                "nata:natacion", "piscina:natacion",
                "ajedrez:ajedrez", "escacs:ajedrez",
                "escuela:flauta", "flaut:flauta", "dolcaina:flauta", "dulzaina:flauta",
                "charanga:trompeta", "trompet:trompeta",
                "coro:notas", "coral:notas", "rondalla:notas",
                "banda:clave", "music:clave", "orquesta:clave",
                "falla:llama", "foguer:llama", "hoguera:llama",
                "taur:toro", "toro:toro", "bous:toro",
                "clavari:cruz", "cofrad:cruz", "herman:cruz", "mayord:cruz", "parroq:cruz", "relig:cruz",
                "comision:banderines", "fiesta:banderines", "festes:banderines")) {
            String[] kv = par.split(":");
            CLAVES.put(kv[0], kv[1]);
        }
    }

    private IconosEntidad() {
    }

    /** Clave del icono para un tipo y un subtipo (el subtipo puede ser null). */
    public static String clave(TipoEntidadCodigo tipo, String subtipo) {
        if (subtipo != null) {
            String n = normalizar(subtipo);
            for (var e : CLAVES.entrySet()) {
                if (n.contains(e.getKey())) {
                    return e.getValue();
                }
            }
        }
        return switch (tipo == null ? TipoEntidadCodigo.OTRO : tipo) {
            case FESTERA -> "fiesta";
            case DEPORTIVA -> "trofeo";
            case RELIGIOSA -> "cruz";
            case MUSICAL -> "clave";
            case OTRO -> "sede";
        };
    }

    public static Node icono(TipoEntidadCodigo tipo, String subtipo, double tamano) {
        return icono(clave(tipo, subtipo), tamano);
    }

    /** Icono de una entidad concreta, segun su tipo y subtipo guardados. */
    public static Node de(Entidad e, double tamano) {
        Node propio = logoPropio(e, tamano);
        if (propio != null) {
            return propio;
        }
        return icono(tipo(e).map(TipoEntidad::getCodigoEnum).orElse(null), subtipo(e), tamano);
    }

    /** Logo subido por la entidad, o null si no tiene (o el fichero ya no existe) y debe usarse el predefinido. */
    private static Node logoPropio(Entidad e, double tamano) {
        String ruta = new com.asociaciones.dao.EntidadDao(DatabaseManager.getConnection()).logo(e.getId());
        if (ruta == null) {
            return null;
        }
        java.nio.file.Path f = DatabaseManager.carpetaDatos().resolve(ruta);
        if (!java.nio.file.Files.exists(f)) {
            return null;
        }
        javafx.scene.image.Image img = new javafx.scene.image.Image(f.toUri().toString(), tamano * 2, tamano * 2, true, true);
        if (img.isError()) {
            return null;
        }
        javafx.scene.image.ImageView v = new javafx.scene.image.ImageView(img);
        v.setFitWidth(tamano);
        v.setFitHeight(tamano);
        v.setPreserveRatio(true);
        return v;
    }

    /** Texto "Tipo · Subtipo" de la entidad (por ejemplo "Club deportivo · Futbol"). */
    public static String descripcion(Entidad e) {
        String tipo = tipo(e).map(TipoEntidad::getNombre).orElse("Entidad");
        String sub = subtipo(e);
        return sub == null ? tipo : tipo + " · " + sub;
    }

    private static java.util.Optional<TipoEntidad> tipo(Entidad e) {
        return new TipoEntidadDao(DatabaseManager.getConnection()).listarTodos().stream()
                .filter(t -> t.getId() == e.getTipoEntidadId()).findFirst();
    }

    private static String subtipo(Entidad e) {
        return new SubtipoEntidadDao(DatabaseManager.getConnection()).nombre(e.getSubtipoEntidadId());
    }

    public static Node icono(String clave, double tamano) {
        SVGPath p = new SVGPath();
        p.setContent(PATHS.getOrDefault(clave, PATHS.get("sede")));
        p.getStyleClass().add("entidad-svg");
        p.setStrokeWidth(1.8);
        p.setStrokeLineCap(StrokeLineCap.ROUND);
        p.setStrokeLineJoin(StrokeLineJoin.ROUND);
        double escala = tamano / 24.0;
        p.setScaleX(escala);
        p.setScaleY(escala);
        return new Group(p);
    }

    private static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
