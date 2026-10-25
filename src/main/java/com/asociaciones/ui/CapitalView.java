package com.asociaciones.ui;

import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Movimiento;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Capital de la entidad activa: ingresos, gastos y saldo. */
public class CapitalView implements Vista {

    private final MovimientoDao dao = new MovimientoDao(DatabaseManager.getConnection());

    private final TableView<Movimiento> tabla = new TableView<>();
    private final Label resumen = new Label();
    private final Button ingreso = new Button("Nuevo ingreso...");
    private final Button gasto = new Button("Nuevo gasto...");
    private final Button eliminar = new Button("Eliminar apunte");
    private final VBox raiz = new VBox(10);

    public CapitalView() {
        tabla.getColumns().addAll(
                Ui.<Movimiento>columna("Fecha", Movimiento::fecha),
                Ui.<Movimiento>columna("Tipo", m -> m.tipo() == Movimiento.Tipo.INGRESO ? "Ingreso" : "Gasto"),
                Ui.<Movimiento>columna("Categoría", m -> Ui.vacio(m.categoria())),
                Ui.<Movimiento>columna("Concepto", Movimiento::concepto),
                Ui.<Movimiento>columna("Importe", m -> Ui.dinero(
                        m.tipo() == Movimiento.Tipo.INGRESO ? m.importe() : -m.importe())));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        ingreso.getStyleClass().add("primary");
        ingreso.setOnAction(e -> nuevo(Movimiento.Tipo.INGRESO));
        gasto.setOnAction(e -> nuevo(Movimiento.Tipo.GASTO));
        eliminar.setOnAction(e -> alEliminar());

        resumen.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(new HBox(8, ingreso, gasto, eliminar), tabla, resumen);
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
            return;
        }
        int entidadId = Sesion.entidadActiva().getId();
        tabla.setItems(FXCollections.observableArrayList(dao.listar(entidadId)));
        double ingresos = dao.total(entidadId, Movimiento.Tipo.INGRESO);
        double gastos = dao.total(entidadId, Movimiento.Tipo.GASTO);
        resumen.setText("Ingresos: " + Ui.dinero(ingresos) + "   Gastos: " + Ui.dinero(gastos)
                + "   Saldo: " + Ui.dinero(ingresos - gastos));
        for (Button b : List.of(ingreso, gasto, eliminar)) {
            b.setDisable(!Sesion.puedeEditar());
        }
    }

    private void nuevo(Movimiento.Tipo tipo) {
        String titulo = tipo == Movimiento.Tipo.INGRESO ? "Nuevo ingreso" : "Nuevo gasto";
        Ui.formulario(titulo, this::validar,
                Ui.Campo.texto("Fecha (aaaa-mm-dd)", LocalDate.now().toString()),
                Ui.Campo.texto("Categoría"),
                Ui.Campo.texto("Concepto"),
                Ui.Campo.texto("Importe (€)")).ifPresent(v -> {
            dao.crear(new Movimiento(null, Sesion.entidadActiva().getId(), v.get(0), tipo,
                    v.get(1).isBlank() ? null : v.get(1), v.get(2), Ui.parseImporte(v.get(3))));
            recargar();
        });
    }

    private String validar(List<String> v) {
        try {
            LocalDate.parse(v.get(0));
        } catch (DateTimeParseException e) {
            return "Fecha no válida (usa aaaa-mm-dd).";
        }
        if (v.get(2).isBlank()) {
            return "El concepto es obligatorio.";
        }
        return SociosView.validarImporte(v.get(3));
    }

    private void alEliminar() {
        Movimiento m = tabla.getSelectionModel().getSelectedItem();
        if (m == null) {
            Ui.info("Selecciona un apunte.");
        } else if (dao.esAutomatico(m.id())) {
            Ui.error("Este apunte lo generó un cobro (cuota o lotería). Para deshacerlo, anula el cobro desde su origen.");
        } else if (Ui.confirmar("¿Eliminar el apunte \"" + m.concepto() + "\"?")) {
            dao.eliminar(m.id());
            recargar();
        }
    }
}
