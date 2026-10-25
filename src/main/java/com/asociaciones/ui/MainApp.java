package com.asociaciones.ui;

import com.asociaciones.dao.EntidadDao;
import com.asociaciones.dao.UsuarioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Usuario;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;
import java.util.Optional;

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

        UsuarioDao usuarioDao = new UsuarioDao(DatabaseManager.getConnection());
        Optional<Usuario> usuario = usuarioDao.existeAlguno()
                ? pedirLogin(usuarioDao)
                : crearAdministradorInicial(usuarioDao, entidadDao);
        if (usuario.isEmpty()) {
            Platform.exit();
            return;
        }
        Sesion.iniciar(usuario.get());

        mostrarVentanaPrincipal(stagePrincipal);
    }

    /** Primer arranque con usuarios: crea el ADMIN de todas las entidades existentes. */
    private Optional<Usuario> crearAdministradorInicial(UsuarioDao usuarioDao, EntidadDao entidadDao) {
        Optional<List<String>> datos = Ui.formulario("Crear administrador",
                v -> {
                    if (v.get(0).isBlank()) {
                        return "El usuario es obligatorio.";
                    }
                    if (v.get(2).length() < 6) {
                        return "La contraseña debe tener al menos 6 caracteres.";
                    }
                    return v.get(2).equals(v.get(3)) ? null : "Las contraseñas no coinciden.";
                },
                Ui.Campo.texto("Usuario", "admin"),
                Ui.Campo.texto("Nombre completo"),
                Ui.Campo.password("Contraseña"),
                Ui.Campo.password("Repetir contraseña"));
        if (datos.isEmpty()) {
            return Optional.empty();
        }
        List<String> v = datos.get();
        int id = usuarioDao.crear(v.get(0), v.get(1), null, v.get(2).toCharArray());
        entidadDao.listarActivas().forEach(e -> usuarioDao.asignar(id, e.getId(), Rol.ADMIN));
        return Optional.of(new Usuario(id, v.get(0), v.get(1), null));
    }

    private Optional<Usuario> pedirLogin(UsuarioDao usuarioDao) {
        String aviso = null;
        while (true) {
            final String mensaje = aviso;
            Optional<List<String>> datos = Ui.formulario(
                    "Acceso - Control de Asociaciones y Clubs", v -> null,
                    Ui.Campo.texto(mensaje == null ? "Usuario" : "Usuario (" + mensaje + ")"),
                    Ui.Campo.password("Contraseña"));
            if (datos.isEmpty()) {
                return Optional.empty();
            }
            Optional<Usuario> u = usuarioDao.autenticar(datos.get().get(0), datos.get().get(1).toCharArray());
            if (u.isPresent()) {
                return u;
            }
            aviso = "usuario o contraseña incorrectos";
        }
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
        stageSetup.setScene(Ui.tema(new Scene(root)));
        stageSetup.showAndWait();
    }

    private void mostrarVentanaPrincipal(Stage stagePrincipal) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main_window.fxml"));
        Parent root = loader.load();

        stagePrincipal.setTitle("Control de Asociaciones y Clubs");
        stagePrincipal.setScene(Ui.tema(new Scene(root, 1180, 740)));
        stagePrincipal.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
