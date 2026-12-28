package com.asociaciones.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Pequeños ayudantes para construir tablas y formularios sin repetir codigo. */
public final class Ui {

    private Ui() {
    }

    /** Hoja de estilos de la aplicacion (tema azul marino / indigo). */
    private static final String CSS = Ui.class.getResource("/css/app.css").toExternalForm();

    public static Scene tema(Scene escena) {
        escena.getStylesheets().add(CSS);
        return escena;
    }

    public static <T extends Dialog<?>> T tema(T dialogo) {
        dialogo.getDialogPane().getStylesheets().add(CSS);
        return dialogo;
    }

    /** Descripcion de un campo de formulario. Con {@code opciones} se muestra un desplegable. */
    public record Campo(String etiqueta, String inicial, List<String> opciones, boolean password) {
        public static Campo texto(String etiqueta) {
            return new Campo(etiqueta, "", null, false);
        }

        public static Campo texto(String etiqueta, String inicial) {
            return new Campo(etiqueta, inicial == null ? "" : inicial, null, false);
        }

        public static Campo lista(String etiqueta, List<String> opciones) {
            return new Campo(etiqueta, opciones.isEmpty() ? "" : opciones.get(0), opciones, false);
        }

        public static Campo password(String etiqueta) {
            return new Campo(etiqueta, "", null, true);
        }
    }

    public static <T> TableColumn<T, String> columna(String titulo, Function<T, String> extractor) {
        TableColumn<T, String> col = new TableColumn<>(titulo);
        col.setCellValueFactory(c -> new SimpleStringProperty(extractor.apply(c.getValue())));
        col.setPrefWidth(130);
        return col;
    }

    /** Evita que los botones de una barra de acciones se recorten con "..." al estrecharse la ventana. */
    public static void fijarBotones(Node contenedor) {
        for (Node n : contenedor.lookupAll(".button")) {
            if (n instanceof Button b) {
                b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            }
        }
    }

    public static String dinero(double importe) {
        return String.format(Locale.forLanguageTag("es-ES"), "%,.2f €", importe);
    }

    public static String vacio(String s) {
        return s == null ? "" : s;
    }

    /** Miles con punto ("1.000", "12.345,6"); el primer grupo no puede empezar por 0. */
    private static final Pattern CON_MILES = Pattern.compile("[+-]?[1-9]\\d{0,2}(\\.\\d{3})+(,\\d*)?");
    /** Sin miles, con coma o punto decimal ("12,50", "12.50", ",5"). */
    private static final Pattern SIMPLE = Pattern.compile("[+-]?(\\d+([.,]\\d*)?|[.,]\\d+)");

    /**
     * Convierte un importe escrito a la española ("1.234,56", "1.000", "12,50") o con punto decimal
     * ("12.50"); lanza IllegalArgumentException si no es valido.
     */
    public static double parseImporte(String texto) {
        String t = texto.strip();
        if (CON_MILES.matcher(t).matches()) {
            t = t.replace(".", "");
        } else if (!SIMPLE.matcher(t).matches()) {
            throw new IllegalArgumentException("Importe no valido: " + texto);
        }
        double valor = Double.parseDouble(t.replace(',', '.'));
        if (Double.isInfinite(valor)) {
            throw new IllegalArgumentException("Importe no valido: " + texto);
        }
        return valor;
    }

    /** Numero para rellenar un campo editable: con coma decimal, para que no se lea como miles. */
    public static String editable(double valor) {
        return BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    public static void error(String mensaje) {
        tema(new Alert(Alert.AlertType.ERROR, mensaje)).showAndWait();
    }

    public static void info(String mensaje) {
        tema(new Alert(Alert.AlertType.INFORMATION, mensaje)).showAndWait();
    }

    public static boolean confirmar(String mensaje) {
        Optional<ButtonType> r = tema(new Alert(Alert.AlertType.CONFIRMATION, mensaje, ButtonType.YES, ButtonType.NO)).showAndWait();
        return r.isPresent() && r.get() == ButtonType.YES;
    }

    /**
     * Muestra un formulario modal y devuelve los valores en el orden de los campos.
     * El validador devuelve un mensaje de error (el dialogo sigue abierto) o {@code null} si todo es correcto.
     */
    public static Optional<List<String>> formulario(String titulo, Function<List<String>, String> validador,
                                                    Campo... campos) {
        Dialog<List<String>> dialogo = tema(new Dialog<>());
        dialogo.setTitle(titulo);
        ButtonType aceptar = new ButtonType("Aceptar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(aceptar, ButtonType.CANCEL);

        GridPane rejilla = new GridPane();
        rejilla.setHgap(10);
        rejilla.setVgap(8);
        rejilla.setPadding(new Insets(16));
        List<Node> controles = new ArrayList<>();
        for (int i = 0; i < campos.length; i++) {
            Campo c = campos[i];
            Node control;
            if (c.opciones() != null) {
                ComboBox<String> combo = new ComboBox<>();
                combo.getItems().addAll(c.opciones());
                combo.setValue(c.inicial());
                combo.setPrefWidth(260);
                control = combo;
            } else if (c.password()) {
                PasswordField pf = new PasswordField();
                pf.setPrefWidth(260);
                control = pf;
            } else {
                TextField tf = new TextField(c.inicial());
                tf.setPrefWidth(260);
                control = tf;
            }
            controles.add(control);
            rejilla.add(new Label(c.etiqueta()), 0, i);
            rejilla.add(control, 1, i);
        }
        Label etiquetaError = new Label();
        etiquetaError.setStyle("-fx-text-fill: #b00020;");
        rejilla.add(etiquetaError, 0, campos.length, 2, 1);
        dialogo.getDialogPane().setContent(rejilla);

        dialogo.getDialogPane().lookupButton(aceptar).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problema = validador.apply(valores(controles));
            if (problema != null) {
                etiquetaError.setText(problema);
                ev.consume();
            }
        });
        dialogo.setResultConverter(b -> b == aceptar ? valores(controles) : null);
        return dialogo.showAndWait();
    }

    private static List<String> valores(List<Node> controles) {
        List<String> v = new ArrayList<>();
        for (Node n : controles) {
            if (n instanceof ComboBox<?> cb) {
                v.add(cb.getValue() == null ? "" : cb.getValue().toString().strip());
            } else if (n instanceof PasswordField pf) {
                v.add(pf.getText()); // las contraseñas no se recortan
            } else if (n instanceof TextField tf) {
                v.add(tf.getText().strip());
            }
        }
        return v;
    }
}
