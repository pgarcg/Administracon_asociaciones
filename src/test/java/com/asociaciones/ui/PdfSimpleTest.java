package com.asociaciones.ui;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfSimpleTest {

    @TempDir
    Path tmp;

    @Test
    void sinEmojisQuitaPictogramasYConservaTexto() {
        assertEquals("Hola  mundo", PdfSimple.sinEmojis("Hola 🎉 mundo"));
        assertEquals("Año 2026 – ñandú", PdfSimple.sinEmojis("Año 2026 – ñandú"));
        assertEquals("", PdfSimple.sinEmojis(""));
    }

    @Test
    void generaPdfValidoConTextoYFilas() throws Exception {
        Path destino = tmp.resolve("informe.pdf");
        try (PdfSimple pdf = new PdfSimple()) {
            pdf.texto("Informe de gastos", 16, true);
            pdf.espacio(10);
            pdf.fila(new String[]{"Concepto", "Importe"}, new float[]{3, 1}, true, true);
            pdf.fila(new String[]{"Cohetes 🎆", "12,50"}, new float[]{3, 1}, false, true);
            pdf.guardar(destino);
        }
        assertTrue(Files.size(destino) > 0);
        try (PDDocument d = Loader.loadPDF(destino.toFile())) {
            assertEquals(1, d.getNumberOfPages());
        }
    }

    @Test
    void textoLargoPasaAVariasPaginas() throws Exception {
        Path destino = tmp.resolve("largo.pdf");
        try (PdfSimple pdf = new PdfSimple()) {
            for (int i = 0; i < 200; i++) {
                pdf.texto("Linea numero " + i, 12, false);
            }
            pdf.guardar(destino);
        }
        try (PDDocument d = Loader.loadPDF(destino.toFile())) {
            assertTrue(d.getNumberOfPages() > 1);
        }
    }
}
