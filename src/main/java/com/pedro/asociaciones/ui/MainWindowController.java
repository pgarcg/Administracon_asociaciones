package com.pedro.asociaciones.ui;

import com.pedro.asociaciones.dao.EntidadDao;
import com.pedro.asociaciones.db.DatabaseManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Ventana principal (de momento un esqueleto): muestra las entidades ya
 * dadas de alta en esta instalacion y permite añadir nuevas, que es el
 * punto de extension hacia el escenario multi-entidad.
 */
public class MainWindowController {

    @FXML private ListView<String> listaEntidades;

    private final EntidadDao entidadDao = new EntidadDao(DatabaseManager.getConnection());

    @FXML
    private void initialize() {
        refrescarLista();
    }

    private void refrescarLista() {
        listaEntidades.setItems(FXCollections.observableArrayList(
                entidadDao.listarActivas().stream().map(e -> e.getNombre()).toList()));
    }

    @FXML
    private void alAnadirEntidad() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/setup_entidad.fxml"));
            Parent root = loader.load();
            SetupEntidadController controller = loader.getController();
            controller.setCancelable(true);

            Stage dialogo = new Stage();
            dialogo.setTitle("Añadir nueva entidad");
            dialogo.initModality(Modality.APPLICATION_MODAL);
            dialogo.setScene(new Scene(root));
            dialogo.showAndWait();

            refrescarLista();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la pantalla de alta de entidad", e);
        }
    }
}
