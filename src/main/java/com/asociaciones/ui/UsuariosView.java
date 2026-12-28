package com.asociaciones.ui;

import com.asociaciones.dao.UsuarioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Usuario;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Usuarios con acceso a la entidad activa y su rol. Solo el ADMIN puede modificarlos. */
public class UsuariosView implements Vista {

    private record Fila(Usuario usuario, Rol rol) {
    }

    private final UsuarioDao dao = new UsuarioDao(DatabaseManager.getConnection());
    private final TableView<Fila> tabla = new TableView<>();
    private final Button anadir = new Button("Dar acceso a usuario...");
    private final Button cambiarRol = new Button("Cambiar rol...");
    private final Button restablecer = new Button("Restablecer contraseña...");
    private final Button quitar = new Button("Quitar acceso");
    private final VBox raiz = new VBox(10);

    public UsuariosView() {
        tabla.getColumns().addAll(
                Ui.<Fila>columna("Usuario", f -> f.usuario().nombreUsuario()),
                Ui.<Fila>columna("Nombre", f -> Ui.vacio(f.usuario().nombreCompleto())),
                Ui.<Fila>columna("Email", f -> Ui.vacio(f.usuario().email())),
                Ui.<Fila>columna("Rol", f -> f.rol().name()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        anadir.getStyleClass().add("primary");
        anadir.setOnAction(e -> alAnadir());
        cambiarRol.setOnAction(e -> conSeleccion(this::alCambiarRol));
        restablecer.setOnAction(e -> conSeleccion(this::alRestablecer));
        quitar.setOnAction(e -> conSeleccion(this::alQuitar));

        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(new HBox(8, anadir, cambiarRol, restablecer, quitar), tabla,
                new Label("ADMIN: todo · GESTOR: modifica datos · CONSULTA: solo lectura"));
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
        tabla.setItems(FXCollections.observableArrayList(dao.listarPorEntidad(entidadId).stream()
                .map(u -> new Fila(u, dao.rol(u.id(), entidadId).orElse(Rol.CONSULTA))).toList()));
        for (Button b : List.of(anadir, cambiarRol, restablecer, quitar)) {
            b.setDisable(!Sesion.esAdmin());
        }
    }

    private void conSeleccion(java.util.function.Consumer<Fila> accion) {
        Fila f = tabla.getSelectionModel().getSelectedItem();
        if (f == null) {
            Ui.info("Selecciona primero un usuario.");
        } else {
            accion.accept(f);
        }
    }

    private long administradores() {
        return tabla.getItems().stream().filter(f -> f.rol() == Rol.ADMIN).count();
    }

    private void alAnadir() {
        List<String> roles = Arrays.stream(Rol.values()).map(Enum::name).toList();
        Ui.formulario("Dar acceso a la entidad", v -> {
            if (v.get(0).isBlank()) {
                return "El nombre de usuario es obligatorio.";
            }
            int entidadId = Sesion.entidadActiva().getId();
            if (dao.buscarPorNombre(v.get(0)).flatMap(u -> dao.rol(u.id(), entidadId)).isPresent()) {
                return "Ese usuario ya tiene acceso: usa \"Cambiar rol\".";
            }
            if (!dao.existeNombre(v.get(0)) && v.get(3).length() < 6) {
                return "Usuario nuevo: la contraseña debe tener al menos 6 caracteres.";
            }
            return null;
        },
                Ui.Campo.texto("Usuario"),
                Ui.Campo.texto("Nombre completo (solo si es nuevo)"),
                Ui.Campo.texto("Email (solo si es nuevo)"),
                Ui.Campo.password("Contraseña (solo si es nuevo)"),
                Ui.Campo.lista("Rol", roles)).ifPresent(v -> {
            int usuarioId = dao.buscarPorNombre(v.get(0)).map(Usuario::id)
                    .orElseGet(() -> dao.crear(v.get(0), v.get(1), v.get(2), v.get(3).toCharArray()));
            dao.asignar(usuarioId, Sesion.entidadActiva().getId(), Rol.valueOf(v.get(4)));
            recargar();
        });
    }

    private void alCambiarRol(Fila f) {
        List<String> roles = Arrays.stream(Rol.values()).map(Enum::name).toList();
        Ui.formulario("Rol de " + f.usuario(), v -> {
            boolean dejaDeSerAdmin = f.rol() == Rol.ADMIN && !v.get(0).equals(Rol.ADMIN.name());
            return dejaDeSerAdmin && administradores() <= 1 ? "Debe quedar al menos un ADMIN en la entidad." : null;
        }, Ui.Campo.lista("Rol", roles)).ifPresent(v -> {
            dao.asignar(f.usuario().id(), Sesion.entidadActiva().getId(), Rol.valueOf(v.get(0)));
            refrescarSesionSiEsYo(f);
            recargar();
        });
    }

    private void alRestablecer(Fila f) {
        if (!dao.puedeRestablecerPassword(Sesion.usuario().id(), f.usuario().id())) {
            Ui.error("Este usuario también accede a entidades en las que no eres ADMIN: no puedes cambiar su contraseña.");
            return;
        }
        Ui.formulario("Nueva contraseña de " + f.usuario(),
                v -> v.get(0).length() < 6 ? "Mínimo 6 caracteres." : null,
                Ui.Campo.password("Nueva contraseña")).ifPresent(v ->
                dao.cambiarPassword(f.usuario().id(), v.get(0).toCharArray()));
    }

    private void alQuitar(Fila f) {
        if (f.rol() == Rol.ADMIN && administradores() <= 1) {
            Ui.error("Debe quedar al menos un ADMIN en la entidad.");
        } else if (Ui.confirmar("¿Quitar el acceso de " + f.usuario() + " a esta entidad?")) {
            dao.desvincular(f.usuario().id(), Sesion.entidadActiva().getId());
            refrescarSesionSiEsYo(f);
            recargar();
        }
    }

    private void refrescarSesionSiEsYo(Fila f) {
        if (f.usuario().id().equals(Sesion.usuario().id())) {
            Optional<Rol> nuevo = dao.rol(f.usuario().id(), Sesion.entidadActiva().getId());
            Sesion.activar(Sesion.entidadActiva(), nuevo.orElse(Rol.CONSULTA));
        }
    }
}
