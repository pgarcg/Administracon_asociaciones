package com.asociaciones.util;

import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;

import java.util.Locale;

/**
 * Genera el documento imprimible (HTML) de una factura o recibo. Se abre en el navegador, desde
 * donde se imprime o se guarda como PDF.
 */
public final class FacturaHtml {

    private static final Locale ES = Locale.forLanguageTag("es-ES");

    private FacturaHtml() {
    }

    public static String titulo(Factura f) {
        if (f.documento() == Factura.Documento.RECIBO) {
            return f.participacionId() != null ? "RECIBO DE ENTREGA" : "RECIBO";
        }
        return f.tipo() == Factura.Tipo.EMITIDA ? "FACTURA" : "FACTURA RECIBIDA";
    }

    public static String generar(Entidad entidad, Factura f) {
        boolean emitida = f.tipo() == Factura.Tipo.EMITIDA;
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\"><title>")
                .append(esc(titulo(f))).append(' ').append(esc(f.numero())).append("</title><style>")
                .append("body{font-family:Arial,sans-serif;max-width:800px;margin:30px auto;color:#222;font-size:14px}")
                .append("h1{margin:0;font-size:26px}.cab{display:flex;justify-content:space-between;gap:30px}")
                .append(".caja{border:1px solid #bbb;padding:10px 14px;border-radius:4px;min-width:280px}")
                .append("table{width:100%;border-collapse:collapse;margin-top:24px}")
                .append("th,td{border-bottom:1px solid #ddd;padding:6px 8px;text-align:left}")
                .append("th{background:#f2f2f2}.num{text-align:right}.tot{margin-top:14px;margin-left:auto;width:260px}")
                .append(".tot td{border:none}.grande{font-size:17px;font-weight:bold}")
                .append(".estado{display:inline-block;padding:2px 8px;border:1px solid #888;border-radius:3px;font-size:12px}")
                .append("@media print{body{margin:0}}</style></head><body>");

        sb.append("<div class=\"cab\"><div><h1>").append(esc(titulo(f))).append("</h1>")
                .append("<p>Nº <b>").append(esc(f.numero())).append("</b><br>Fecha: ").append(esc(fecha(f.fecha())))
                .append("<br><span class=\"estado\">").append(f.estado()).append("</span>");
        if (f.fechaPago() != null) {
            sb.append(" pagada el ").append(esc(fecha(f.fechaPago())));
        }
        sb.append("</p></div></div>");

        sb.append("<div class=\"cab\" style=\"margin-top:20px\">");
        sb.append(caja(emitida ? "Emisor" : "Proveedor", emitida ? entidad.getNombre() : f.terceroNombre(),
                emitida ? entidad.getCif() : f.terceroNif(),
                emitida ? direccion(entidad) : f.terceroDireccion()));
        sb.append(caja(emitida ? "Cliente" : "Destinatario", emitida ? f.terceroNombre() : entidad.getNombre(),
                emitida ? f.terceroNif() : entidad.getCif(),
                emitida ? f.terceroDireccion() : direccion(entidad)));
        sb.append("</div>");

        sb.append("<table><tr><th>Descripción</th><th class=\"num\">Cantidad</th><th class=\"num\">Precio</th>")
                .append("<th class=\"num\">IVA</th><th class=\"num\">Importe</th></tr>");
        for (FacturaLinea l : f.lineas()) {
            sb.append("<tr><td>").append(esc(l.descripcion())).append("</td><td class=\"num\">")
                    .append(String.format(ES, "%,.2f", l.cantidad())).append("</td><td class=\"num\">")
                    .append(eur(l.precioUnitario())).append("</td><td class=\"num\">")
                    .append(String.format(ES, "%.0f %%", l.ivaPct())).append("</td><td class=\"num\">")
                    .append(eur(l.base())).append("</td></tr>");
        }
        sb.append("</table><table class=\"tot\"><tr><td>Base imponible</td><td class=\"num\">").append(eur(f.base()))
                .append("</td></tr><tr><td>IVA</td><td class=\"num\">").append(eur(f.iva()))
                .append("</td></tr><tr class=\"grande\"><td>TOTAL</td><td class=\"num\">").append(eur(f.total()))
                .append("</td></tr></table>");

        if (f.notas() != null && !f.notas().isBlank()) {
            sb.append("<p><b>Observaciones:</b> ").append(esc(f.notas())).append("</p>");
        }
        if (f.iva() == 0) {
            sb.append("<p style=\"color:#666;font-size:12px\">Operación sin IVA repercutido. Si la entidad está exenta o no sujeta, "
                    + "indíquelo en observaciones.</p>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String caja(String rol, String nombre, String nif, String direccion) {
        return "<div class=\"caja\"><small>" + esc(rol) + "</small><br><b>" + esc(nombre) + "</b><br>"
                + (nif == null || nif.isBlank() ? "" : "NIF/CIF: " + esc(nif) + "<br>")
                + (direccion == null || direccion.isBlank() ? "" : esc(direccion)) + "</div>";
    }

    private static String direccion(Entidad e) {
        StringBuilder sb = new StringBuilder();
        for (String s : new String[]{e.getDireccion(), e.getLocalidad(), e.getProvincia()}) {
            if (s != null && !s.isBlank()) {
                sb.append(sb.length() > 0 ? ", " : "").append(s);
            }
        }
        return sb.toString();
    }

    private static String fecha(String iso) {
        return iso != null && iso.length() >= 10 ? iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) : iso;
    }

    private static String eur(double v) {
        return String.format(ES, "%,.2f €", v);
    }

    static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
