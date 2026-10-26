package com.asociaciones.ui;

import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.dao.MovimientoDao.GastoAdjunto;
import com.asociaciones.db.DatabaseManager;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Informe de gastos del periodo elegido, con las facturas adjuntas incluidas (se abre en el navegador para imprimir). */
public class InformeGastosView implements Vista {

    private static final String TODOS = "Todos los años";

    private final MovimientoDao dao = new MovimientoDao(DatabaseManager.getConnection());
    private final ComboBox<String> periodo = new ComboBox<>();
    private final TableView<GastoAdjunto> tabla = new TableView<>();
    private final Label resumen = new Label();
    private final Button generar = new Button("Generar PDF...");
    private final Button generarHtml = new Button("Generar HTML...");
    private final VBox raiz = new VBox(10);
    private boolean cargando;

    public InformeGastosView() {
        tabla.getColumns().addAll(
                Ui.<GastoAdjunto>columna("Fecha", g -> g.gasto().fecha()),
                Ui.<GastoAdjunto>columna("Categoría", g -> Ui.vacio(g.gasto().categoria())),
                Ui.<GastoAdjunto>columna("Concepto", g -> g.gasto().concepto()),
                Ui.<GastoAdjunto>columna("Importe", g -> Ui.dinero(g.gasto().importe())),
                Ui.<GastoAdjunto>columna("Factura", g -> g.adjunto() == null ? "Sin adjuntar" : "Adjunta"));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        periodo.setOnAction(e -> {
            if (!cargando) {
                pintar();
            }
        });
        generar.getStyleClass().add("primary");
        generar.setOnAction(e -> alGenerar(true));
        generarHtml.setOnAction(e -> alGenerar(false));
        resumen.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        HBox barra = new HBox(8, new Label("Periodo:"), periodo, generar, generarHtml);
        barra.setAlignment(Pos.CENTER_LEFT);
        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(barra, tabla, resumen);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        Ui.fijarBotones(raiz);
    }

    @Override
    public Node nodo() {
        return raiz;
    }

    @Override
    public void recargar() {
        if (Sesion.entidadActiva() == null) {
            tabla.getItems().clear();
            resumen.setText("");
            return;
        }
        TreeSet<String> anios = new TreeSet<>(Comparator.reverseOrder());
        anios.add(String.valueOf(LocalDate.now().getYear()));
        dao.gastosConAdjunto(Sesion.entidadActiva().getId()).forEach(g -> anios.add(g.gasto().fecha().substring(0, 4)));
        String actual = periodo.getValue();
        List<String> opciones = new ArrayList<>(anios);
        opciones.add(TODOS);
        cargando = true;
        periodo.setItems(FXCollections.observableArrayList(opciones));
        periodo.setValue(actual != null && opciones.contains(actual) ? actual : anios.first());
        cargando = false;
        pintar();
    }

    private List<GastoAdjunto> seleccion() {
        String sel = periodo.getValue();
        return dao.gastosConAdjunto(Sesion.entidadActiva().getId()).stream()
                .filter(g -> TODOS.equals(sel) || g.gasto().fecha().startsWith(sel)).toList();
    }

    private void pintar() {
        List<GastoAdjunto> gastos = seleccion();
        tabla.setItems(FXCollections.observableArrayList(gastos));
        double total = gastos.stream().mapToDouble(g -> g.gasto().importe()).sum();
        long sin = gastos.stream().filter(g -> g.adjunto() == null).count();
        resumen.setText("Total gastos: " + Ui.dinero(total) + "   ·   " + gastos.size() + " gastos, " + sin + " sin factura");
        generar.setDisable(gastos.isEmpty());
        generarHtml.setDisable(gastos.isEmpty());
    }

    private void alGenerar(boolean pdf) {
        List<GastoAdjunto> gastos = seleccion();
        try {
            Path carpeta = DatabaseManager.carpetaDatos().resolve("informes");
            Files.createDirectories(carpeta);
            Path fichero = carpeta.resolve("informe-gastos-" + periodo.getValue().replace(' ', '-') + (pdf ? ".pdf" : ".html"));
            if (pdf) {
                pdf(gastos, fichero);
            } else {
                Files.writeString(fichero, html(gastos));
            }
            java.awt.Desktop.getDesktop().open(fichero.toFile());
        } catch (IOException | RuntimeException e) {
            Ui.error("No se pudo generar el informe: " + e.getMessage());
        }
    }

    /** PDF A4 listo para imprimir: resumen, detalle y, una por pagina, las facturas adjuntas. */
    private void pdf(List<GastoAdjunto> gastos, Path destino) throws IOException {
        try (PdfSimple pdf = new PdfSimple()) {
            pdf.logo(Sesion.entidadActiva());
            pdf.texto("Informe de gastos", 18, true);
            pdf.texto(Sesion.entidadActiva().getNombre(), 12, true);
            pdf.texto("Periodo: " + periodo.getValue() + "   ·   Generado el " + LocalDate.now(), 10, false);
            pdf.espacio(10);

            Map<String, Double> porCategoria = new TreeMap<>();
            double total = 0;
            for (GastoAdjunto g : gastos) {
                String cat = g.gasto().categoria() == null || g.gasto().categoria().isBlank() ? "Sin categoría" : g.gasto().categoria();
                porCategoria.merge(cat, g.gasto().importe(), Double::sum);
                total += g.gasto().importe();
            }
            pdf.texto("Resumen por categoría", 12, true);
            float[] pesosResumen = {3, 1};
            pdf.fila(new String[]{"Categoría", "Importe"}, pesosResumen, true, true);
            for (Map.Entry<String, Double> e : porCategoria.entrySet()) {
                pdf.fila(new String[]{e.getKey(), Ui.dinero(e.getValue())}, pesosResumen, false, true);
            }
            pdf.fila(new String[]{"Total", Ui.dinero(total)}, pesosResumen, true, true);
            pdf.espacio(12);

            pdf.texto("Detalle de gastos", 12, true);
            float[] pesos = {1.2f, 1.6f, 3.8f, 1.3f, 1.4f};
            pdf.fila(new String[]{"Fecha", "Categoría", "Concepto", "Importe", "Factura"}, pesos, true, false);
            int n = 0;
            for (GastoAdjunto g : gastos) {
                n++;
                pdf.fila(new String[]{g.gasto().fecha(), Ui.vacio(g.gasto().categoria()),
                        g.gasto().concepto(), Ui.dinero(g.gasto().importe()),
                        g.adjunto() == null ? "Sin adjuntar" : "Anexo " + n}, pesos, false, false);
            }

            n = 0;
            for (GastoAdjunto g : gastos) {
                n++;
                if (g.adjunto() == null) {
                    continue;
                }
                Path f = DatabaseManager.carpetaDatos().resolve(g.adjunto());
                if (Files.exists(f)) {
                    pdf.anexo("Anexo " + n + " · " + g.gasto().concepto() + " (" + Ui.dinero(g.gasto().importe()) + ")", f);
                }
            }
            pdf.guardar(destino);
        }
    }

    private String html(List<GastoAdjunto> gastos) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\"><title>Informe de gastos</title><style>")
                .append("body{font-family:Segoe UI,Arial,sans-serif;margin:32px;color:#222}")
                .append("table{border-collapse:collapse;width:100%;margin-bottom:24px}")
                .append("th,td{border:1px solid #ccc;padding:6px 10px;text-align:left}th{background:#f1f3f5}")
                .append(".num{text-align:right}.factura{page-break-inside:avoid;margin:18px 0}")
                .append(".factura img{max-width:100%;max-height:900px;border:1px solid #ccc}</style></head><body>");
        sb.append("<h1>Informe de gastos</h1><p><b>").append(esc(Sesion.entidadActiva().getNombre()))
                .append("</b><br>Periodo: ").append(esc(periodo.getValue()))
                .append("<br>Generado el ").append(LocalDate.now()).append("</p>");

        sb.append("<h2>Resumen por categoría</h2><table><tr><th>Categoría</th><th class=\"num\">Importe</th></tr>");
        Map<String, Double> porCategoria = new TreeMap<>();
        double total = 0;
        for (GastoAdjunto g : gastos) {
            String cat = g.gasto().categoria() == null || g.gasto().categoria().isBlank() ? "Sin categoría" : g.gasto().categoria();
            porCategoria.merge(cat, g.gasto().importe(), Double::sum);
            total += g.gasto().importe();
        }
        porCategoria.forEach((k, v) -> sb.append("<tr><td>").append(esc(k)).append("</td><td class=\"num\">")
                .append(esc(Ui.dinero(v))).append("</td></tr>"));
        sb.append("<tr><th>Total</th><th class=\"num\">").append(esc(Ui.dinero(total))).append("</th></tr></table>");

        sb.append("<h2>Detalle de gastos</h2><table><tr><th>Nº</th><th>Fecha</th><th>Categoría</th><th>Concepto</th>")
                .append("<th class=\"num\">Importe</th><th>Factura</th></tr>");
        int n = 0;
        for (GastoAdjunto g : gastos) {
            n++;
            sb.append("<tr><td>").append(n).append("</td><td>").append(g.gasto().fecha()).append("</td><td>")
                    .append(esc(Ui.vacio(g.gasto().categoria()))).append("</td><td>").append(esc(g.gasto().concepto()))
                    .append("</td><td class=\"num\">").append(esc(Ui.dinero(g.gasto().importe()))).append("</td><td>")
                    .append(g.adjunto() == null ? "Sin adjuntar" : "Ver anexo " + n).append("</td></tr>");
        }
        sb.append("</table><h2>Facturas adjuntas</h2>");
        n = 0;
        boolean alguna = false;
        for (GastoAdjunto g : gastos) {
            n++;
            if (g.adjunto() == null) {
                continue;
            }
            Path f = DatabaseManager.carpetaDatos().resolve(g.adjunto());
            if (!Files.exists(f)) {
                continue;
            }
            alguna = true;
            sb.append("<div class=\"factura\"><h3>Anexo ").append(n).append(" · ").append(esc(g.gasto().concepto()))
                    .append(" (").append(esc(Ui.dinero(g.gasto().importe()))).append(")</h3>");
            String nombre = f.getFileName().toString().toLowerCase();
            if (nombre.endsWith(".pdf")) {
                sb.append("<p>Factura en PDF: <a href=\"").append(f.toUri()).append("\">").append(esc(f.getFileName().toString()))
                        .append("</a></p>");
            } else {
                String mime = nombre.endsWith(".png") ? "image/png" : nombre.endsWith(".gif") ? "image/gif"
                        : nombre.endsWith(".bmp") ? "image/bmp" : "image/jpeg";
                sb.append("<img alt=\"Factura\" src=\"data:").append(mime).append(";base64,")
                        .append(Base64.getEncoder().encodeToString(Files.readAllBytes(f))).append("\">");
            }
            sb.append("</div>");
        }
        if (!alguna) {
            sb.append("<p>No hay facturas adjuntas en este periodo.</p>");
        }
        return sb.append("</body></html>").toString();
    }

    private static String esc(String s) {
        return PdfSimple.sinEmojis(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
