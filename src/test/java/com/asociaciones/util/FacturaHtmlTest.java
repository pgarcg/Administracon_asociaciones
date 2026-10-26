package com.asociaciones.util;

import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacturaHtmlTest {

    private static Entidad entidad() {
        Entidad e = new Entidad("Falla <Centro> & Cía", 1, 1);
        e.setCif("G46000000");
        e.setDireccion("C/ Mayor 1");
        e.setLocalidad("Valencia");
        return e;
    }

    private static Factura factura(Factura.Tipo tipo, Factura.Documento doc, Integer part, String notas,
                                   String fechaPago, FacturaLinea... lineas) {
        return new Factura(1, 1, tipo, doc, "F-2026/0001", "2026-03-09", "Cliente \"Q\"", "B1", null, null, null,
                notas, fechaPago == null ? Factura.Estado.PENDIENTE : Factura.Estado.PAGADA, fechaPago, null, part,
                List.of(lineas));
    }

    @Test
    void titulosSegunTipoYDocumento() {
        assertEquals("FACTURA", FacturaHtml.titulo(factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null, null, null)));
        assertEquals("FACTURA RECIBIDA", FacturaHtml.titulo(factura(Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, null, null, null)));
        assertEquals("RECIBO", FacturaHtml.titulo(factura(Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, null, null, null)));
        assertEquals("RECIBO DE ENTREGA", FacturaHtml.titulo(factura(Factura.Tipo.EMITIDA, Factura.Documento.RECIBO, 7, null, null)));
    }

    @Test
    void escapaTodoElTextoVariable() {
        String html = FacturaHtml.generar(entidad(), factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null,
                "<script>alert(1)</script>", null, new FacturaLinea(null, "<img src=x onerror=1>", 1, 1, 0)));
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<img"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("Falla &lt;Centro&gt; &amp; Cía"));
        assertTrue(html.contains("Cliente &quot;Q&quot;"));
    }

    @Test
    void importesYFechasConFormatoEspañol() {
        String html = FacturaHtml.generar(entidad(), factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null, null,
                "2026-03-10", new FacturaLinea(null, "Equipo", 2, 1234.5, 21)));
        assertTrue(html.contains("09/03/2026"));
        assertTrue(html.contains("pagada el 10/03/2026"));
        assertTrue(html.contains("1.234,50 €"));
        assertTrue(html.contains("2.469,00 €"));       // base
        assertTrue(html.contains("518,49 €"));         // IVA 21 %
        assertTrue(html.contains("2.987,49 €"));       // total
        assertTrue(html.contains("21 %"));
    }

    @Test
    void emitidaPonePorEmisorALaEntidadYRecibidaPorDestinatario() {
        String emitida = FacturaHtml.generar(entidad(), factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null, null, null));
        assertTrue(emitida.indexOf("Emisor") < emitida.indexOf("Falla"));
        assertTrue(emitida.contains("G46000000"));
        assertTrue(emitida.contains("C/ Mayor 1, Valencia"));
        String recibida = FacturaHtml.generar(entidad(), factura(Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA, null, null, null));
        assertTrue(recibida.contains("Proveedor"));
        assertTrue(recibida.contains("Destinatario"));
    }

    @Test
    void avisoDeSinIvaSoloCuandoNoHayIva() {
        String sin = FacturaHtml.generar(entidad(), factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null, null, null,
                new FacturaLinea(null, "a", 1, 10, 0)));
        String con = FacturaHtml.generar(entidad(), factura(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, null, null, null,
                new FacturaLinea(null, "a", 1, 10, 21)));
        assertTrue(sin.contains("sin IVA repercutido"));
        assertFalse(con.contains("sin IVA repercutido"));
    }

    @Test
    void camposNulosOVaciosNoRompenElDocumento() {
        Entidad vacia = new Entidad("Sin datos", 1, null);
        Factura f = new Factura(1, 1, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "F-1", null, "Cliente", null, null,
                null, null, null, Factura.Estado.PENDIENTE, null, null, null, List.of());
        String html = FacturaHtml.generar(vacia, f);
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.endsWith("</html>"));
        assertFalse(html.contains("null"));
        assertFalse(html.contains("Observaciones"));
    }

    @Test
    void escapeDeNulosYSimbolos() {
        assertEquals("", FacturaHtml.esc(null));
        assertEquals("&amp;&lt;&gt;&quot;", FacturaHtml.esc("&<>\""));
        assertEquals("sin cambios ñ", FacturaHtml.esc("sin cambios ñ"));
    }
}
