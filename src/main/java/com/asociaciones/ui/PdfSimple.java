package com.asociaciones.ui;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Generador minimo de PDF A4 (texto, tablas, imagenes y PDF anexos) para informes imprimibles. */
final class PdfSimple implements AutoCloseable {

    private static final float MARGEN = 50;

    private final PDDocument doc = new PDDocument();
    private final List<PDDocument> anexos = new ArrayList<>();
    private final PDFont normal;
    private final PDFont negrita;
    private PDPageContentStream cs;
    private float y;

    PdfSimple() throws IOException {
        normal = cargar("arial.ttf", Standard14Fonts.FontName.HELVETICA);
        negrita = cargar("arialbd.ttf", Standard14Fonts.FontName.HELVETICA_BOLD);
        nuevaPagina();
    }

    private void nuevaPagina() throws IOException {
        if (cs != null) {
            cs.close();
        }
        PDPage p = new PDPage(PDRectangle.A4);
        doc.addPage(p);
        cs = new PDPageContentStream(doc, p);
        y = PDRectangle.A4.getHeight() - MARGEN;
    }

    private void asegurar(float alto) throws IOException {
        if (y - alto < MARGEN) {
            nuevaPagina();
        }
    }

    /** Deja solo caracteres que la fuente estandar sabe pintar. */
    private static String limpio(PDFont f, String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : sinEmojis(s).toCharArray()) {
            char x = c < 32 ? ' ' : c;
            try {
                f.encode(String.valueOf(x));
                sb.append(x);
            } catch (IOException | IllegalArgumentException e) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    /** Quita emojis y simbolos pictograficos: los informes no deben llevarlos. */
    static String sinEmojis(String s) {
        StringBuilder sb = new StringBuilder();
        s.codePoints().filter(cp -> cp < 0x2190 || (cp > 0x2BFF && cp < 0x1F000 && cp != 0xFE0F && cp != 0x200D))
                .forEach(sb::appendCodePoint);
        return sb.toString();
    }

    /** Arial de Windows (incrustada, admite casi todo el texto); si no esta, Helvetica estandar. */
    private PDFont cargar(String fichero, Standard14Fonts.FontName alternativa) {
        java.io.File f = new java.io.File(System.getenv().getOrDefault("WINDIR", "C:\\Windows"), "Fonts/" + fichero);
        try {
            if (f.isFile()) {
                return PDType0Font.load(doc, f);
            }
        } catch (IOException e) {
            // se usa la fuente estandar
        }
        return new PDType1Font(alternativa);
    }

    private static float ancho(PDFont f, String s, float tam) throws IOException {
        return f.getStringWidth(s) / 1000f * tam;
    }

    private record Linea(String texto, float sangria) {
    }

    private static final java.util.regex.Pattern LISTA =
            java.util.regex.Pattern.compile("^( *)([-*•·–]|\\d{1,3}[.)]|[a-zA-Z][.)]) +(.*)$");

    /** Parte el texto en lineas; las listas (guion, punto o numeradas) llevan sangria francesa al ajustar. */
    private List<Linea> partir(String texto, PDFont f, float tam, float max) throws IOException {
        List<Linea> lineas = new ArrayList<>();
        for (String parrafo : texto.split("\\R", -1)) {
            parrafo = parrafo.replace("	", "    ");
            float sangria = 0;
            float continuacion = 0;
            java.util.regex.Matcher m = LISTA.matcher(parrafo);
            if (m.matches()) {
                String marca = m.group(2).equals("*") ? "•" : m.group(2);
                sangria = ancho(f, limpio(f, m.group(1)), tam);
                continuacion = sangria + ancho(f, limpio(f, marca + "  "), tam);
                parrafo = marca + "  " + m.group(3);
            } else {
                int n = 0;
                while (n < parrafo.length() && parrafo.charAt(n) == ' ') {
                    n++;
                }
                sangria = continuacion = ancho(f, limpio(f, " ".repeat(n)), tam);
                parrafo = parrafo.substring(n);
            }
            StringBuilder linea = new StringBuilder();
            float inicio = sangria;
            for (String palabra : limpio(f, parrafo).split(" ")) {
                String prueba = linea.isEmpty() ? palabra : linea + " " + palabra;
                if (!linea.isEmpty() && inicio + ancho(f, prueba, tam) > max) {
                    lineas.add(new Linea(linea.toString(), inicio));
                    linea = new StringBuilder(palabra);
                    inicio = continuacion;
                } else {
                    linea = new StringBuilder(prueba);
                }
            }
            lineas.add(new Linea(linea.toString(), inicio));
        }
        return lineas;
    }

    /** Dibuja el logo propio de la entidad (si lo tiene) en lo alto de la pagina actual, sobre el texto. */
    void logo(com.asociaciones.model.Entidad e) {
        String ruta = new com.asociaciones.dao.EntidadDao(com.asociaciones.db.DatabaseManager.getConnection()).logo(e.getId());
        if (ruta == null) {
            return;
        }
        Path f = com.asociaciones.db.DatabaseManager.carpetaDatos().resolve(ruta);
        try {
            if (!java.nio.file.Files.exists(f)) {
                return;
            }
            PDImageXObject img = PDImageXObject.createFromFile(f.toString(), doc);
            float escala = Math.min(60f / img.getWidth(), 60f / img.getHeight());
            float w = img.getWidth() * escala;
            float h = img.getHeight() * escala;
            cs.drawImage(img, MARGEN, y - h, w, h);
            y -= h + 8;
        } catch (IOException ex) {
            // un logo ilegible no debe impedir generar el informe
        }
    }

    void texto(String texto, float tam, boolean negrita) throws IOException {
        PDFont f = negrita ? this.negrita : normal;
        for (Linea l : partir(texto, f, tam, PDRectangle.A4.getWidth() - 2 * MARGEN)) {
            asegurar(tam * 1.4f);
            y -= tam * 1.3f;
            cs.beginText();
            cs.setFont(f, tam);
            cs.newLineAtOffset(MARGEN + l.sangria(), y);
            cs.showText(l.texto());
            cs.endText();
        }
    }

    void espacio(float alto) {
        y -= alto;
    }

    /** Fila de tabla con anchos relativos; la ultima columna numerica puede alinearse a la derecha. */
    void fila(String[] celdas, float[] pesos, boolean negrita, boolean ultimaDerecha) throws IOException {
        PDFont f = negrita ? this.negrita : normal;
        float tam = 9;
        float util = PDRectangle.A4.getWidth() - 2 * MARGEN;
        float suma = 0;
        for (float p : pesos) {
            suma += p;
        }
        List<List<Linea>> columnas = new ArrayList<>();
        int maxLineas = 1;
        for (int i = 0; i < celdas.length; i++) {
            List<Linea> l = partir(celdas[i], f, tam, util * pesos[i] / suma - 6);
            columnas.add(l);
            maxLineas = Math.max(maxLineas, l.size());
        }
        float alto = maxLineas * tam * 1.3f + 4;
        asegurar(alto);
        float x = MARGEN;
        for (int i = 0; i < celdas.length; i++) {
            float anchoCol = util * pesos[i] / suma;
            float ly = y - tam * 1.2f;
            for (Linea l : columnas.get(i)) {
                float lx = ultimaDerecha && i == celdas.length - 1 ? x + anchoCol - 3 - ancho(f, l.texto(), tam) : x + 3 + l.sangria();
                cs.beginText();
                cs.setFont(f, tam);
                cs.newLineAtOffset(lx, ly);
                cs.showText(l.texto());
                cs.endText();
                ly -= tam * 1.3f;
            }
            x += anchoCol;
        }
        y -= alto;
        cs.moveTo(MARGEN, y + 1);
        cs.lineTo(MARGEN + util, y + 1);
        cs.setLineWidth(0.4f);
        cs.stroke();
    }

    /** Pagina nueva con un titulo y la factura (imagen ajustada a la pagina) o sus paginas si es PDF. */
    void anexo(String titulo, Path fichero) throws IOException {
        nuevaPagina();
        texto(titulo, 12, true);
        String nombre = fichero.getFileName().toString().toLowerCase();
        if (nombre.endsWith(".pdf")) {
            texto("La factura (PDF) continúa en las páginas siguientes.", 10, false);
            PDDocument origen = Loader.loadPDF(fichero.toFile());
            anexos.add(origen);
            cs.close();
            cs = null;
            for (PDPage p : origen.getPages()) {
                doc.importPage(p);
            }
            return;
        }
        PDImageXObject img = PDImageXObject.createFromFile(fichero.toString(), doc);
        float maxAncho = PDRectangle.A4.getWidth() - 2 * MARGEN;
        float maxAlto = y - MARGEN;
        float escala = Math.min(1f, Math.min(maxAncho / img.getWidth(), maxAlto / img.getHeight()));
        float w = img.getWidth() * escala;
        float h = img.getHeight() * escala;
        cs.drawImage(img, MARGEN, y - h - 6, w, h);
        y -= h + 6;
    }

    void guardar(Path destino) throws IOException {
        if (cs != null) {
            cs.close();
            cs = null;
        }
        doc.save(destino.toFile());
    }

    @Override
    public void close() throws IOException {
        if (cs != null) {
            cs.close();
        }
        for (PDDocument a : anexos) {
            a.close();
        }
        doc.close();
    }
}
