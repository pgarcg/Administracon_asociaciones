package com.asociaciones.ui;

import com.asociaciones.dao.SocioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Socio;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Dialogo para crear una factura o recibo (emitido o recibido) con varias lineas. */
public final class FacturaEditor {

    /** Resultado del editor: la factura y si debe quedar marcada como pagada al guardarla. */
    public record Resultado(Factura factura, boolean pagada) {
    }

    private static final String SIN_SOCIO = "(otro / no es socio)";

    private FacturaEditor() {
    }

    /** Categorias habituales segun el tipo de entidad (el id 2 del catalogo es el club deportivo). */
    public static List<String> categorias(Entidad entidad, Factura.Tipo tipo) {
        List<String> c = new ArrayList<>();
        if (tipo == Factura.Tipo.EMITIDA) {
            c.addAll(List.of("Cuotas", "Loterías", "Alquiler de material", "Patrocinio", "Otros ingresos"));
        } else {
            c.addAll(List.of("Alquiler de material", "Contratación DJ / orquesta", "Contratación de servicios",
                    "Comida y bebida", "Suministros", "Otros gastos"));
            if (entidad.getTipoEntidadId() == 2) {
                c.add(1, "Material deportivo");
                c.add(2, "Instalaciones y arbitrajes");
            }
        }
        return c;
    }

    /**
     * @param plantilla datos de partida (p. ej. al facturar una cuota); puede ser {@code null}.
     */
    public static Optional<Resultado> abrir(Entidad entidad, Factura.Tipo tipo, Factura.Documento documento,
                                            Factura plantilla) {
        boolean emitida = tipo == Factura.Tipo.EMITIDA;
        boolean vinculada = plantilla != null && plantilla.vinculada();
        String nombreDoc = documento == Factura.Documento.RECIBO ? "recibo" : "factura";

        Dialog<Resultado> dialogo = Ui.tema(new Dialog<>());
        dialogo.setTitle((emitida ? "Nueva " : "Registrar ") + nombreDoc + (emitida ? " emitida" : " recibida"));
        ButtonType guardar = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);

        TextField fecha = new TextField(plantilla != null ? plantilla.fecha() : LocalDate.now().toString());
        TextField numero = new TextField();
        TextField tercero = new TextField(plantilla != null ? plantilla.terceroNombre() : "");
        TextField nif = new TextField(plantilla != null && plantilla.terceroNif() != null ? plantilla.terceroNif() : "");
        TextField direccion = new TextField(plantilla != null && plantilla.terceroDireccion() != null
                ? plantilla.terceroDireccion() : "");
        TextField notas = new TextField(plantilla != null && plantilla.notas() != null ? plantilla.notas() : "");
        ComboBox<String> categoria = new ComboBox<>(FXCollections.observableArrayList(categorias(entidad, tipo)));
        categoria.setEditable(true);
        categoria.setValue(plantilla != null && plantilla.categoria() != null ? plantilla.categoria() : categoria.getItems().get(0));
        ComboBox<String> pagada = new ComboBox<>(FXCollections.observableArrayList("No", "Sí"));
        pagada.setValue(plantilla != null && plantilla.estado() == Factura.Estado.PAGADA ? "Sí" : "No");

        SocioDao socioDao = new SocioDao(DatabaseManager.getConnection());
        List<Socio> socios = socioDao.listar(entidad.getId(), false);
        ComboBox<String> socio = new ComboBox<>();
        socio.getItems().add(SIN_SOCIO);
        socios.forEach(s -> socio.getItems().add(s.nombre()));
        Integer[] socioId = {plantilla != null ? plantilla.socioId() : null};
        socio.setValue(SIN_SOCIO);
        if (socioId[0] != null) {
            socios.stream().filter(s -> s.id().equals(socioId[0])).findFirst().ifPresent(s -> socio.setValue(s.nombre()));
        }
        socio.valueProperty().addListener((o, a, n) -> {
            Socio elegido = socios.stream().filter(s -> s.nombre().equals(n)).findFirst().orElse(null);
            socioId[0] = elegido == null ? null : elegido.id();
            if (elegido != null) {
                tercero.setText(elegido.nombre());
                nif.setText(Ui.vacio(elegido.dni()));
            }
        });

        ObservableList<FacturaLinea> lineas = FXCollections.observableArrayList(
                plantilla != null ? plantilla.lineas() : List.of());
        TableView<FacturaLinea> tabla = new TableView<>(lineas);
        tabla.getColumns().addAll(
                Ui.<FacturaLinea>columna("Descripción", FacturaLinea::descripcion),
                Ui.<FacturaLinea>columna("Cant.", l -> String.valueOf(l.cantidad())),
                Ui.<FacturaLinea>columna("Precio", l -> Ui.dinero(l.precioUnitario())),
                Ui.<FacturaLinea>columna("IVA %", l -> String.valueOf(l.ivaPct())),
                Ui.<FacturaLinea>columna("Importe", l -> Ui.dinero(l.total())));
        tabla.setPrefHeight(170);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Label totales = new Label();
        Runnable calcular = () -> {
            double base = lineas.stream().mapToDouble(FacturaLinea::base).sum();
            double iva = lineas.stream().mapToDouble(FacturaLinea::iva).sum();
            totales.setText("Base " + Ui.dinero(base) + "  ·  IVA " + Ui.dinero(iva) + "  ·  TOTAL " + Ui.dinero(base + iva));
        };
        lineas.addListener((javafx.collections.ListChangeListener<FacturaLinea>) c -> calcular.run());
        calcular.run();

        Button anadirLinea = new Button("Añadir línea...");
        anadirLinea.setOnAction(e -> pedirLinea(null).ifPresent(lineas::add));
        Button editarLinea = new Button("Editar línea...");
        editarLinea.setOnAction(e -> {
            int i = tabla.getSelectionModel().getSelectedIndex();
            if (i >= 0) {
                pedirLinea(lineas.get(i)).ifPresent(l -> lineas.set(i, l));
            }
        });
        Button quitarLinea = new Button("Quitar línea");
        quitarLinea.setOnAction(e -> {
            FacturaLinea l = tabla.getSelectionModel().getSelectedItem();
            if (l != null) {
                lineas.remove(l);
            }
        });

        GridPane rejilla = new GridPane();
        rejilla.setHgap(10);
        rejilla.setVgap(8);
        int fila = 0;
        rejilla.addRow(fila++, new Label("Fecha (aaaa-mm-dd)"), fecha);
        if (!emitida) {
            rejilla.addRow(fila++, new Label("Nº de factura del proveedor"), numero);
        }
        if (emitida) {
            rejilla.addRow(fila++, new Label("Socio"), socio);
        }
        rejilla.addRow(fila++, new Label(emitida ? "Cliente" : "Proveedor"), tercero);
        rejilla.addRow(fila++, new Label("NIF / CIF"), nif);
        rejilla.addRow(fila++, new Label("Dirección"), direccion);
        rejilla.addRow(fila++, new Label("Categoría"), categoria);
        rejilla.addRow(fila++, new Label("Observaciones"), notas);
        if (!vinculada) {
            rejilla.addRow(fila, new Label(emitida ? "¿Ya cobrada?" : "¿Ya pagada?"), pagada);
        }
        for (var n : List.of(fecha, numero, tercero, nif, direccion, notas)) {
            n.setPrefWidth(340);
            GridPane.setHgrow(n, Priority.ALWAYS);
        }

        Label error = new Label();
        error.setStyle("-fx-text-fill: #b00020;");
        VBox contenido = new VBox(10, rejilla, new HBox(8, anadirLinea, editarLinea, quitarLinea), tabla, totales, error);
        contenido.setPadding(new Insets(14));
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().setPrefWidth(620);

        dialogo.getDialogPane().lookupButton(guardar).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problema = validar(fecha.getText(), tercero.getText(), emitida ? "x" : numero.getText(), lineas);
            if (problema != null) {
                error.setText(problema);
                ev.consume();
            }
        });
        dialogo.setResultConverter(b -> {
            if (b != guardar) {
                return null;
            }
            Factura f = new Factura(null, entidad.getId(), tipo, documento, emitida ? "" : numero.getText().strip(),
                    fecha.getText().strip(), tercero.getText().strip(), nullSiVacio(nif.getText()),
                    nullSiVacio(direccion.getText()), socioId[0], nullSiVacio(categoria.getValue()),
                    nullSiVacio(notas.getText()), Factura.Estado.PENDIENTE, null,
                    plantilla == null ? null : plantilla.cuotaId(), plantilla == null ? null : plantilla.participacionId(),
                    new ArrayList<>(lineas));
            return new Resultado(f, !vinculada && "Sí".equals(pagada.getValue()));
        });
        return dialogo.showAndWait();
    }

    private static String validar(String fecha, String tercero, String numero, List<FacturaLinea> lineas) {
        try {
            LocalDate.parse(fecha.strip());
        } catch (DateTimeParseException e) {
            return "Fecha no válida (usa aaaa-mm-dd).";
        }
        if (tercero.isBlank()) {
            return "Indica el nombre del cliente / proveedor.";
        }
        if (numero.isBlank()) {
            return "Indica el número de la factura del proveedor.";
        }
        if (lineas.isEmpty()) {
            return "Añade al menos una línea.";
        }
        return null;
    }

    private static Optional<FacturaLinea> pedirLinea(FacturaLinea actual) {
        return Ui.formulario(actual == null ? "Nueva línea" : "Editar línea", v -> {
            if (v.get(0).isBlank()) {
                return "La descripción es obligatoria.";
            }
            try {
                if (Ui.parseImporte(v.get(1)) <= 0) {
                    return "La cantidad debe ser mayor que 0.";
                }
                Ui.parseImporte(v.get(2));
                double iva = Ui.parseImporte(v.get(3));
                if (iva < 0 || iva > 100) {
                    return "IVA entre 0 y 100.";
                }
            } catch (IllegalArgumentException e) {
                return "Cantidad, precio o IVA no válidos.";
            }
            return null;
        },
                Ui.Campo.texto("Descripción", actual == null ? "" : actual.descripcion()),
                Ui.Campo.texto("Cantidad", actual == null ? "1" : String.valueOf(actual.cantidad())),
                Ui.Campo.texto("Precio unitario (€, sin IVA)", actual == null ? "" : String.valueOf(actual.precioUnitario())),
                new Ui.Campo("IVA %", actual == null ? "0" : String.valueOf((int) actual.ivaPct()),
                        List.of("0", "4", "10", "21"), false)).map(v ->
                new FacturaLinea(actual == null ? null : actual.id(), v.get(0), Ui.parseImporte(v.get(1)),
                        Ui.parseImporte(v.get(2)), Ui.parseImporte(v.get(3))));
    }

    private static String nullSiVacio(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
