package com.pedro.asociaciones.ui;

import com.pedro.asociaciones.dao.EntidadDao;
import com.pedro.asociaciones.db.DatabaseManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Punto de entrada de la aplicacion.
 *
 * Primer arranque: no hay ninguna entidad todavia -> se muestra la pantalla
 * de "Configuracion inicial" (la base de entrada principal) de forma
 * obligatoria, sin opcion de cancelar, para fijar que somos.
 *
 * Arranques siguientes: ya existe al menos una entidad -> se abre
 * directamente la ventana principal, donde se pueden añadir mas entidades
 * cuando haga falta.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stagePrincipal) throws Exception {
        // Fuerza la creacion de la conexion y del esquema antes de decidir que pantalla mostrar.
        EntidadDao entidadDao = new EntidadDao(DatabaseManager.getConnection());

        if (!entidadDao.existeAlgunaEntidad()) {
            mostrarConfiguracionInicialObligatoria();
            // Si se cerro la ventana (X) sin guardar, no hay nada que gestionar: salimos.
            if (!entidadDao.existeAlgunaEntidad()) {
                Platform.exit();
                return;
            }
        }

        mostrarVentanaPrincipal(stagePrincipal);
    }

    @Override
    public void stop() {
        DatabaseManager.close();
    }

    private void mostrarConfiguracionInicialObligatoria() throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/setup_entidad.fxml"));
        Parent root = loader.load();
        SetupEntidadController controller = loader.getController();
        controller.setCancelable(false);

        Stage stageSetup = new Stage();
        stageSetup.setTitle("Configuracion inicial - Control de Asociaciones y Clubs");
        stageSetup.initModality(Modality.APPLICATION_MODAL);
        stageSetup.setScene(new Scene(root));
        stageSetup.showAndWait();
    }

    private void mostrarVentanaPrincipal(Stage stagePrincipal) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main_window.fxml"));
        Parent root = loader.load();

        stagePrincipal.setTitle("Control de Asociaciones y Clubs");
        stagePrincipal.setScene(new Scene(root, 800, 600));
        stagePrincipal.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
