package com.asociaciones.ui;

import com.asociaciones.dao.ReunionDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Reunion;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/** Organizacion de reuniones de la entidad activa: convocatoria, orden del dia y acta. */
public class ReunionesView implements Vista {

    private final ReunionDao dao = new ReunionDao(DatabaseManager.getConnection());

    private final TableView<Reunion> tabla = new TableView<>();
    private final Button nueva = new Button("Nueva reunión...");
    private final Button editar = new Button("Editar / acta...");
    private final Button imprimir = new Button("Imprimir PDF...");
    private final Button eliminar = new Button("Eliminar");
    private final VBox raiz = new VBox(10);

    public ReunionesView() {
        tabla.getColumns().addAll(
                Ui.<Reunion>columna("Fecha", Reunion::fecha),
                Ui.<Reunion>columna("Hora", r -> Ui.vacio(r.hora())),
                Ui.<Reunion>columna("Asunto", Reunion::titulo),
                Ui.<Reunion>columna("Lugar", r -> Ui.vacio(r.lugar())),
                Ui.<Reunion>columna("Estado", r -> r.realizada() ? "Celebrada"
                        : (r.fecha().compareTo(LocalDate.now().toString()) < 0 ? "Pendiente de acta" : "Convocada")));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setRowFactory(tv -> {
            TableRow<Reunion> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty() && Sesion.puedeEditar()) {
                    alEditar();
                }
            });
            return fila;
        });

        nueva.getStyleClass().add("primary");
        nueva.setOnAction(e -> formulario(null).ifPresent(r -> {
            dao.crear(r);
            recargar();
        }));
        editar.setOnAction(e -> alEditar());
        imprimir.setOnAction(e -> alImprimir());
        eliminar.setOnAction(e -> alEliminar());

        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(new HBox(8, nueva, editar, imprimir, eliminar), tabla);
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
        } else {
            tabla.setItems(FXCollections.observableArrayList(dao.listar(Sesion.entidadActiva().getId())));
        }
        for (Button b : List.of(nueva, editar, eliminar)) {
            b.setDisable(!Sesion.puedeEditar());
        }
    }

    private void alEditar() {
        Reunion r = tabla.getSelectionModel().getSelectedItem();
        if (r == null) {
            Ui.info("Selecciona una reunión.");
            return;
        }
        formulario(r).ifPresent(n -> {
            dao.actualizar(n);
            recargar();
        });
    }

    /** PDF de la convocatoria (u orden del dia) y, si existe, el acta, listo para imprimir. */
    private void alImprimir() {
        Reunion r = tabla.getSelectionModel().getSelectedItem();
        if (r == null) {
            Ui.info("Selecciona una reunión.");
            return;
        }
        try {
            java.nio.file.Path carpeta = DatabaseManager.carpetaDatos().resolve("reuniones");
            java.nio.file.Files.createDirectories(carpeta);
            java.nio.file.Path fichero = carpeta.resolve("reunion-" + r.id() + ".pdf");
            try (PdfSimple pdf = new PdfSimple()) {
                pdf.logo(Sesion.entidadActiva());
                pdf.texto(Sesion.entidadActiva().getNombre(), 11, true);
                pdf.texto(r.realizada() ? "ACTA DE REUNIÓN" : "CONVOCATORIA DE REUNIÓN", 18, true);
                pdf.espacio(8);
                pdf.texto("Asunto: " + r.titulo(), 12, true);
                pdf.texto("Fecha: " + r.fecha() + (r.hora() == null ? "" : "   Hora: " + r.hora()), 11, false);
                if (r.lugar() != null) {
                    pdf.texto("Lugar: " + r.lugar(), 11, false);
                }
                pdf.espacio(10);
                pdf.texto("Orden del día", 12, true);
                pdf.texto(r.ordenDia() == null ? "(sin definir)" : r.ordenDia(), 11, false);
                if (r.acta() != null) {
                    pdf.espacio(10);
                    pdf.texto("Acta y acuerdos", 12, true);
                    pdf.texto(r.acta(), 11, false);
                }
                pdf.espacio(40);
                pdf.texto("Firma del secretario/a: ______________________      Vº Bº presidente/a: ______________________", 10, false);
                pdf.guardar(fichero);
            }
            java.awt.Desktop.getDesktop().open(fichero.toFile());
        } catch (java.io.IOException | RuntimeException e) {
            Ui.error("No se pudo generar el PDF: " + e.getMessage());
        }
    }

    private void alEliminar() {
        Reunion r = tabla.getSelectionModel().getSelectedItem();
        if (r == null) {
            Ui.info("Selecciona una reunión.");
        } else if (Ui.confirmar("¿Eliminar la reunión \"" + r.titulo() + "\"?")) {
            dao.eliminar(r.id());
            recargar();
        }
    }

    /** Dialogo de alta (base nula) o edicion; devuelve la reunion resultante. */
    private Optional<Reunion> formulario(Reunion base) {
        Dialog<Reunion> d = Ui.tema(new Dialog<>());
        d.setTitle(base == null ? "Nueva reunión" : "Reunión: " + base.titulo());
        ButtonType aceptar = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(aceptar, ButtonType.CANCEL);

        TextField fecha = new TextField(base == null ? LocalDate.now().toString() : base.fecha());
        TextField hora = new TextField(base == null ? "20:00" : Ui.vacio(base.hora()));
        TextField lugar = new TextField(base == null ? "" : Ui.vacio(base.lugar()));
        TextField titulo = new TextField(base == null ? "" : base.titulo());
        TextArea orden = new TextArea(base == null ? "" : Ui.vacio(base.ordenDia()));
        orden.setPrefRowCount(5);
        orden.setPromptText("Un punto por línea");
        TextArea acta = new TextArea(base == null ? "" : Ui.vacio(base.acta()));
        acta.setPrefRowCount(6);
        acta.setPromptText("Asistentes y acuerdos (se rellena tras la reunión)");
        CheckBox realizada = new CheckBox("Reunión celebrada");
        realizada.setSelected(base != null && base.realizada());
        Label error = new Label();
        error.setStyle("-fx-text-fill: #b00020;");

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.setPadding(new Insets(16));
        Node[][] filas = {{new Label("Fecha (aaaa-mm-dd)"), fecha}, {new Label("Hora (hh:mm)"), hora},
                {new Label("Lugar"), lugar}, {new Label("Asunto"), titulo}, {new Label("Orden del día"), orden},
                {new Label("Acta / acuerdos"), acta}, {new Label(""), realizada}};
        for (int i = 0; i < filas.length; i++) {
            g.add(filas[i][0], 0, i);
            g.add(filas[i][1], 1, i);
        }
        g.add(error, 0, filas.length, 2, 1);
        d.getDialogPane().setContent(g);

        d.getDialogPane().lookupButton(aceptar).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problema = validar(fecha.getText().trim(), hora.getText().trim(), titulo.getText().trim());
            if (problema != null) {
                error.setText(problema);
                ev.consume();
            }
        });
        d.setResultConverter(b -> b != aceptar ? null : new Reunion(base == null ? null : base.id(),
                Sesion.entidadActiva().getId(), fecha.getText().trim(), vacioANull(hora.getText()),
                vacioANull(lugar.getText()), titulo.getText().trim(), vacioANull(orden.getText()),
                vacioANull(acta.getText()), realizada.isSelected()));
        return d.showAndWait();
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String validar(String fecha, String hora, String titulo) {
        try {
            LocalDate.parse(fecha);
        } catch (DateTimeParseException e) {
            return "Fecha no válida (usa aaaa-mm-dd).";
        }
        if (!hora.isEmpty()) {
            try {
                LocalTime.parse(hora);
            } catch (DateTimeParseException e) {
                return "Hora no válida (usa hh:mm).";
            }
        }
        return titulo.isEmpty() ? "El asunto es obligatorio." : null;
    }
}
