package com.asociaciones.ui;

import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Movimiento;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Resumen grafico de ingresos y gastos de la entidad activa, por mes y por categoria. */
public class GraficosView implements Vista {

    private static final String TODOS = "Todos los años";
    private static final String[] MESES = {"Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"};
    private static final String VERDE = "#0f9d58";
    private static final String ROJO = "#d93a4a";

    private final MovimientoDao dao = new MovimientoDao(DatabaseManager.getConnection());
    private final ComboBox<String> periodo = new ComboBox<>();
    private final Label resumen = new Label();
    private final VBox graficos = new VBox(16);
    private final VBox raiz = new VBox(10);
    private boolean cargando;

    public GraficosView() {
        periodo.setOnAction(e -> {
            if (!cargando) {
                pintar();
            }
        });
        resumen.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        HBox barra = new HBox(8, new Label("Periodo:"), periodo);
        barra.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        ScrollPane scroll = new ScrollPane(graficos);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        graficos.setPadding(new Insets(4));
        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(barra, resumen, scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
    }

    @Override
    public Node nodo() {
        return raiz;
    }

    @Override
    public void recargar() {
        graficos.getChildren().clear();
        if (Sesion.entidadActiva() == null) {
            resumen.setText("");
            return;
        }
        TreeSet<String> anios = new TreeSet<>(Comparator.reverseOrder());
        anios.add(String.valueOf(LocalDate.now().getYear()));
        dao.listar(Sesion.entidadActiva().getId()).forEach(m -> anios.add(m.fecha().substring(0, 4)));
        String actual = periodo.getValue();
        cargando = true;
        List<String> opciones = new java.util.ArrayList<>(anios);
        opciones.add(TODOS);
        periodo.setItems(FXCollections.observableArrayList(opciones));
        periodo.setValue(actual != null && opciones.contains(actual) ? actual : anios.first());
        cargando = false;
        pintar();
    }

    private void pintar() {
        graficos.getChildren().clear();
        String sel = periodo.getValue();
        List<Movimiento> movs = dao.listar(Sesion.entidadActiva().getId()).stream()
                .filter(m -> TODOS.equals(sel) || m.fecha().startsWith(sel)).toList();
        double ingresos = movs.stream().filter(m -> m.tipo() == Movimiento.Tipo.INGRESO).mapToDouble(Movimiento::importe).sum();
        double gastos = movs.stream().filter(m -> m.tipo() == Movimiento.Tipo.GASTO).mapToDouble(Movimiento::importe).sum();
        resumen.setText("Ingresos: " + Ui.dinero(ingresos) + "   Gastos: " + Ui.dinero(gastos)
                + "   Saldo: " + Ui.dinero(ingresos - gastos));
        if (movs.isEmpty()) {
            graficos.getChildren().add(new Label("No hay movimientos en este periodo."));
            return;
        }

        // Ingresos y gastos por mes (o por año si se ven todos).
        boolean porAnio = TODOS.equals(sel);
        Map<String, double[]> serie = new TreeMap<>();
        for (Movimiento m : movs) {
            String clave = porAnio ? m.fecha().substring(0, 4) : MESES[Integer.parseInt(m.fecha().substring(5, 7)) - 1];
            serie.computeIfAbsent(clave, k -> new double[2])[m.tipo() == Movimiento.Tipo.INGRESO ? 0 : 1] += m.importe();
        }
        NumberAxis y = new NumberAxis();
        y.setLabel("€");
        BarChart<String, Number> barras = new BarChart<>(new CategoryAxis(), y);
        barras.setTitle(porAnio ? "Ingresos y gastos por año" : "Ingresos y gastos por mes");
        barras.setAnimated(false);
        barras.setPrefHeight(320);
        XYChart.Series<String, Number> si = new XYChart.Series<>();
        si.setName("Ingresos");
        XYChart.Series<String, Number> sg = new XYChart.Series<>();
        sg.setName("Gastos");
        if (porAnio) {
            serie.forEach((k, v) -> {
                si.getData().add(new XYChart.Data<>(k, v[0]));
                sg.getData().add(new XYChart.Data<>(k, v[1]));
            });
        } else {
            for (String mes : MESES) {
                double[] v = serie.getOrDefault(mes, new double[2]);
                si.getData().add(new XYChart.Data<>(mes, v[0]));
                sg.getData().add(new XYChart.Data<>(mes, v[1]));
            }
        }
        barras.getData().add(si);
        barras.getData().add(sg);
        colorear(si, VERDE);
        colorear(sg, ROJO);

        FlowPane tartas = new FlowPane(16, 16,
                tarta("Gastos por categoría", movs, Movimiento.Tipo.GASTO),
                tarta("Ingresos por categoría", movs, Movimiento.Tipo.INGRESO));
        graficos.getChildren().addAll(barras, tartas);
    }

    private static void colorear(XYChart.Series<String, Number> s, String color) {
        for (XYChart.Data<String, Number> d : s.getData()) {
            if (d.getNode() != null) {
                d.getNode().setStyle("-fx-bar-fill: " + color + ";");
            }
            d.nodeProperty().addListener((o, a, n) -> {
                if (n != null) {
                    n.setStyle("-fx-bar-fill: " + color + ";");
                }
            });
        }
    }

    private static PieChart tarta(String titulo, List<Movimiento> movs, Movimiento.Tipo tipo) {
        Map<String, Double> porCategoria = new TreeMap<>();
        for (Movimiento m : movs) {
            if (m.tipo() == tipo) {
                porCategoria.merge(m.categoria() == null || m.categoria().isBlank() ? "Sin categoría" : m.categoria(),
                        m.importe(), Double::sum);
            }
        }
        PieChart tarta = new PieChart();
        tarta.setTitle(porCategoria.isEmpty() ? titulo + " — sin datos" : titulo);
        tarta.setAnimated(false);
        tarta.setPrefSize(430, 320);
        porCategoria.forEach((k, v) -> tarta.getData().add(new PieChart.Data(k + " (" + Ui.dinero(v) + ")", v)));
        return tarta;
    }
}
