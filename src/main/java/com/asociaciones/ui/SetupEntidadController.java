package com.asociaciones.ui;

import com.asociaciones.dao.EntidadDao;
import com.asociaciones.dao.SubtipoEntidadDao;
import com.asociaciones.dao.TipoEntidadDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.SubtipoEntidad;
import com.asociaciones.model.TipoEntidad;
import com.asociaciones.model.TipoEntidadCodigo;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;

import java.util.Optional;

/**
 * Controlador de la "base de entrada principal": la pantalla que decide QUE
 * es la entidad que se va a gestionar (asociacion festera de que subtipo, o
 * club deportivo de que disciplina) antes de dejar usar el resto de la app.
 *
 * Se reutiliza tanto para el alta de la primera entidad al arrancar la
 * aplicacion por primera vez, como para dar de alta entidades adicionales
 * mas adelante desde el menu de gestion de entidades.
 */
public class SetupEntidadController {

    @FXML private TextField campoNombre;
    @FXML private ComboBox<TipoEntidad> comboTipoEntidad;
    @FXML private Label etiquetaSubtipo;
    @FXML private ComboBox<SubtipoEntidad> comboSubtipo;
    @FXML private Button botonNuevoSubtipo;
    @FXML private TextField campoCif;
    @FXML private TextField campoDireccion;
    @FXML private TextField campoLocalidad;
    @FXML private TextField campoProvincia;
    @FXML private Label etiquetaError;
    @FXML private Button botonGuardar;
    @FXML private Button botonCancelar;

    private final TipoEntidadDao tipoEntidadDao = new TipoEntidadDao(DatabaseManager.getConnection());
    private final SubtipoEntidadDao subtipoEntidadDao = new SubtipoEntidadDao(DatabaseManager.getConnection());
    private final EntidadDao entidadDao = new EntidadDao(DatabaseManager.getConnection());

    private Entidad entidadCreada;
    private boolean cancelable = true;

    @FXML
    private void initialize() {
        comboTipoEntidad.setItems(FXCollections.observableArrayList(tipoEntidadDao.listarTodos()));
        comboTipoEntidad.valueProperty().addListener((obs, anterior, nuevo) -> alCambiarTipo(nuevo));
        comboTipoEntidad.setCellFactory(l -> celdaTipo());
        comboTipoEntidad.setButtonCell(celdaTipo());
        comboSubtipo.setCellFactory(l -> celdaSubtipo());
        comboSubtipo.setButtonCell(celdaSubtipo());
        comboTipoEntidad.getSelectionModel().selectFirst();
    }

    private javafx.scene.control.ListCell<TipoEntidad> celdaTipo() {
        return new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(TipoEntidad t, boolean vacia) {
                super.updateItem(t, vacia);
                setText(vacia || t == null ? null : t.getNombre());
                setGraphic(vacia || t == null ? null : IconosEntidad.icono(t.getCodigoEnum(), null, 18));
            }
        };
    }

    /** El icono del subtipo depende tambien del tipo elegido (p. ej. "Otro" festero vs deportivo). */
    private javafx.scene.control.ListCell<SubtipoEntidad> celdaSubtipo() {
        return new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(SubtipoEntidad s, boolean vacia) {
                super.updateItem(s, vacia);
                TipoEntidad tipo = comboTipoEntidad.getValue();
                setText(vacia || s == null ? null : s.getNombre());
                setGraphic(vacia || s == null ? null
                        : IconosEntidad.icono(tipo == null ? null : tipo.getCodigoEnum(), s.getNombre(), 18));
            }
        };
    }

    /** Si es false (primer arranque, sin ninguna entidad todavia) se oculta "Cancelar". */
    public void setCancelable(boolean cancelable) {
        this.cancelable = cancelable;
        botonCancelar.setVisible(cancelable);
        botonCancelar.setManaged(cancelable);
    }

    public Optional<Entidad> getEntidadCreada() {
        return Optional.ofNullable(entidadCreada);
    }

    private void alCambiarTipo(TipoEntidad tipo) {
        if (tipo == null) {
            return;
        }
        TipoEntidadCodigo codigo = tipo.getCodigoEnum();
        etiquetaSubtipo.setText(codigo == TipoEntidadCodigo.DEPORTIVA ? "Disciplina" : "Subtipo");
        comboSubtipo.setItems(FXCollections.observableArrayList(subtipoEntidadDao.listarPorTipo(tipo.getId())));
        comboSubtipo.getSelectionModel().selectFirst();
    }

    @FXML
    private void alAnadirSubtipo() {
        TipoEntidad tipo = comboTipoEntidad.getValue();
        if (tipo == null) {
            return;
        }
        boolean esDeportiva = tipo.getCodigoEnum() == TipoEntidadCodigo.DEPORTIVA;
        String etiqueta = esDeportiva ? "Nueva disciplina" : "Nuevo subtipo";
        TextInputDialog dialog = Ui.tema(new TextInputDialog());
        dialog.setTitle(etiqueta);
        dialog.setHeaderText(etiqueta + " para " + tipo.getNombre());
        dialog.setContentText("Nombre:");
        dialog.showAndWait().ifPresent(nombre -> {
            String limpio = nombre.strip();
            if (limpio.isEmpty()) {
                return;
            }
            int nuevoId;
            try {
                nuevoId = subtipoEntidadDao.crear(tipo.getId(), limpio);
            } catch (IllegalStateException e) {
                mostrarError("No se pudo añadir \"" + limpio + "\": " + e.getMessage());
                return;
            }
            comboSubtipo.setItems(FXCollections.observableArrayList(subtipoEntidadDao.listarPorTipo(tipo.getId())));
            comboSubtipo.getItems().stream()
                    .filter(s -> s.getId() == nuevoId)
                    .findFirst()
                    .ifPresent(comboSubtipo::setValue);
        });
    }

    @FXML
    private void alGuardar() {
        String nombre = campoNombre.getText() == null ? "" : campoNombre.getText().strip();
        TipoEntidad tipo = comboTipoEntidad.getValue();
        SubtipoEntidad subtipo = comboSubtipo.getValue();

        if (nombre.isEmpty() || tipo == null) {
            mostrarError("Indica al menos el nombre y el tipo de entidad.");
            return;
        }

        Entidad entidad = new Entidad(nombre, tipo.getId(), subtipo == null ? null : subtipo.getId());
        entidad.setCif(vacioComoNull(campoCif.getText()));
        entidad.setDireccion(vacioComoNull(campoDireccion.getText()));
        entidad.setLocalidad(vacioComoNull(campoLocalidad.getText()));
        entidad.setProvincia(vacioComoNull(campoProvincia.getText()));

        try {
            entidadDao.crear(entidad);
        } catch (IllegalStateException e) {
            mostrarError("No se pudo guardar la entidad: " + e.getMessage());
            return;
        }
        entidadCreada = entidad;
        cerrarVentana();
    }

    @FXML
    private void alCancelar() {
        entidadCreada = null;
        cerrarVentana();
    }

    private String vacioComoNull(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.strip();
        return limpio.isEmpty() ? null : limpio;
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje);
        etiquetaError.setVisible(true);
        etiquetaError.setManaged(true);
    }

    private void cerrarVentana() {
        Stage stage = (Stage) botonGuardar.getScene().getWindow();
        stage.close();
    }
}
