package com.asociaciones.ui;

import com.asociaciones.dao.EntidadDao;
import com.asociaciones.dao.UsuarioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Rol;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.VBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ventana principal: selector de entidad activa y pestañas de socios, capital,
 * loterias y usuarios. Todo lo que se muestra pertenece a la entidad activa y
 * se limita segun el rol del usuario en ella.
 */
public class MainWindowController {

    @FXML private ComboBox<Entidad> comboEntidad;
    @FXML private Label etiquetaSesion;
    @FXML private TabPane pestanas;
    @FXML private MenuItem menuDesactivar;
    @FXML private VBox barraLateral;
    @FXML private Label tituloSeccion;

    private final Map<Seccion, Tab> tabs = new EnumMap<>(Seccion.class);
    private final Map<Seccion, Button> botonesNav = new EnumMap<>(Seccion.class);
    private SociosView sociosView;
    private Seccion seccionActual = Seccion.INICIO;

    private final EntidadDao entidadDao = new EntidadDao(DatabaseManager.getConnection());
    private final UsuarioDao usuarioDao = new UsuarioDao(DatabaseManager.getConnection());

    private final List<Vista> vistas = new ArrayList<>();
    private Tab pestanaUsuarios;
    private boolean cargando;

    @FXML
    private void initialize() {
        sociosView = new SociosView();
        anadirPestana(Seccion.INICIO, new HomeView(this::navegar));
        anadirPestana(Seccion.SOCIOS, sociosView);
        anadirPestana(Seccion.CAPITAL, new CapitalView());
        anadirPestana(Seccion.GRAFICOS, new GraficosView());
        anadirPestana(Seccion.FACTURAS, new FacturasView());
        anadirPestana(Seccion.INFORME, new InformeGastosView());
        anadirPestana(Seccion.LOTERIAS, new LoteriasView());
        anadirPestana(Seccion.REUNIONES, new ReunionesView());
        anadirPestana(Seccion.USUARIOS, new UsuariosView());
        pestanaUsuarios = tabs.get(Seccion.USUARIOS);
        construirBarraLateral();

        // Recarga la pestaña que se muestra: asi refleja cambios hechos en otras (cuotas -> capital, etc.).
        // Se escucha el ITEM (no el indice): al cambiar el indice, getSelectedItem() aun devuelve la pestaña anterior.
        pestanas.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> recargarSeleccionada());
        comboEntidad.setCellFactory(l -> new CeldaEntidad());
        comboEntidad.setButtonCell(new CeldaEntidad());
        comboEntidad.valueProperty().addListener((o, a, n) -> {
            if (!cargando && n != null) {
                activar(n);
            }
        });
        recargarEntidades(null);
    }

    private void anadirPestana(Seccion seccion, Vista vista) {
        Tab tab = new Tab(seccion.titulo(), vista.nodo());
        pestanas.getTabs().add(tab);
        vistas.add(vista);
        tabs.put(seccion, tab);
    }

    private void construirBarraLateral() {
        Label titulo = new Label("Asociaciones y Clubs");
        titulo.getStyleClass().add("sidebar-title");
        Label sub = new Label("Gestión de socios, capital y loterías");
        sub.setWrapText(true);
        sub.getStyleClass().add("sidebar-subtitle");
        barraLateral.getChildren().addAll(titulo, sub);
        barraLateral.getChildren().add(seccionLateral("GENERAL"));
        navegarBoton("Inicio", "inicio", Seccion.INICIO);
        barraLateral.getChildren().add(seccionLateral("PERSONAS"));
        navegarBoton("Socios / Festeros", "personas", Seccion.SOCIOS);
        navegarBoton("Abonados", "abonado", Seccion.ABONADOS);
        barraLateral.getChildren().add(seccionLateral("ECONOMÍA"));
        navegarBoton("Capital", "capital", Seccion.CAPITAL);
        navegarBoton("Gráficos", "grafico", Seccion.GRAFICOS);
        navegarBoton("Facturas y recibos", "factura", Seccion.FACTURAS);
        navegarBoton("Informe de gastos", "informe", Seccion.INFORME);
        navegarBoton("Loterías", "loteria", Seccion.LOTERIAS);
        barraLateral.getChildren().add(seccionLateral("ORGANIZACIÓN"));
        navegarBoton("Reuniones", "reunion", Seccion.REUNIONES);
        barraLateral.getChildren().add(seccionLateral("ADMINISTRACIÓN"));
        navegarBoton("Usuarios y roles", "usuarios", Seccion.USUARIOS);
    }

    private Label seccionLateral(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("sidebar-section");
        return l;
    }

    private void navegarBoton(String texto, String icono, Seccion seccion) {
        Button b = new Button(texto, Iconos.icono(icono, 18, "nav-icono"));
        b.setGraphicTextGap(12);
        b.getStyleClass().add("nav-button");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> navegar(seccion));
        botonesNav.put(seccion, b);
        barraLateral.getChildren().add(b);
    }

    /** Va a un apartado desde la barra lateral o desde los accesos de la pantalla de inicio. */
    private void navegar(Seccion seccion) {
        if (seccion == Seccion.USUARIOS && !Sesion.esAdmin()) {
            return;
        }
        seccionActual = seccion;
        Seccion destino = seccion == Seccion.ABONADOS ? Seccion.SOCIOS : seccion;
        if (seccion == Seccion.SOCIOS) {
            sociosView.filtrarPorCategoria(null);
        } else if (seccion == Seccion.ABONADOS) {
            sociosView.filtrarPorCategoria("Abonado");
        }
        Tab tab = tabs.get(destino);
        if (pestanas.getSelectionModel().getSelectedItem() == tab) {
            recargarSeleccionada();
        } else {
            pestanas.getSelectionModel().select(tab);
        }
        marcarNavegacion();
    }

    private void marcarNavegacion() {
        botonesNav.forEach((s, b) -> {
            b.getStyleClass().remove("activo");
            if (s == seccionActual) {
                b.getStyleClass().add("activo");
            }
        });
        tituloSeccion.setText(seccionActual == Seccion.INICIO && Sesion.entidadActiva() != null
                ? Sesion.entidadActiva().getNombre() : seccionActual.titulo());
    }

    private void recargarEntidades(Integer idAMantener) {
        cargando = true;
        List<Entidad> entidades = entidadDao.listarActivasDeUsuario(Sesion.usuario().id());
        comboEntidad.setItems(FXCollections.observableArrayList(entidades));
        Entidad elegida = entidades.stream().filter(e -> e.getId().equals(idAMantener)).findFirst()
                .orElse(entidades.isEmpty() ? null : entidades.get(0));
        comboEntidad.setValue(elegida);
        cargando = false;
        if (elegida != null) {
            activar(elegida);
        } else {
            Sesion.activar(null, Rol.CONSULTA);
            refrescarTodo();
        }
    }

    private void activar(Entidad entidad) {
        Rol rol = usuarioDao.rol(Sesion.usuario().id(), entidad.getId()).orElse(Rol.CONSULTA);
        Sesion.activar(entidad, rol);
        refrescarTodo();
    }

    private void refrescarTodo() {
        etiquetaSesion.setText("Usuario: " + Sesion.usuario().nombreUsuario()
                + (Sesion.entidadActiva() == null ? "" : "  ·  Rol: " + Sesion.rolActivo()));
        menuDesactivar.setDisable(!Sesion.esAdmin());
        botonesNav.get(Seccion.USUARIOS).setVisible(Sesion.esAdmin());
        botonesNav.get(Seccion.USUARIOS).setManaged(Sesion.esAdmin());
        if (!Sesion.esAdmin() && seccionActual == Seccion.USUARIOS) {
            seccionActual = Seccion.INICIO;
        }
        marcarNavegacion();
        // Solo el ADMIN ve la gestion de usuarios.
        if (!Sesion.esAdmin()) {
            pestanas.getTabs().remove(pestanaUsuarios);
        } else if (!pestanas.getTabs().contains(pestanaUsuarios)) {
            pestanas.getTabs().add(pestanaUsuarios);
        }
        recargarSeleccionada();
    }

    private void recargarSeleccionada() {
        Tab sel = pestanas.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        vistas.stream().filter(v -> v.nodo() == sel.getContent()).findFirst().ifPresent(Vista::recargar);
    }

    @FXML
    private void alAnadirEntidad() {
        // Quien crea una entidad queda como ADMIN de ella: solo puede hacerlo quien ya lo es de alguna.
        if (!usuarioDao.esAdminDeAlguna(Sesion.usuario().id())) {
            Ui.error("Solo un ADMIN puede añadir entidades.");
            return;
        }
        try {
            Set<Integer> antes = entidadDao.listarActivas().stream().map(Entidad::getId).collect(Collectors.toSet());
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/setup_entidad.fxml"));
            Parent root = loader.load();
            SetupEntidadController controller = loader.getController();
            controller.setCancelable(true);

            Stage dialogo = new Stage();
            dialogo.setTitle("Añadir nueva entidad");
            dialogo.initModality(Modality.APPLICATION_MODAL);
            dialogo.setScene(Ui.tema(new Scene(root)));
            dialogo.showAndWait();

            // El usuario que crea la entidad pasa a ser su ADMIN.
            Integer nueva = null;
            for (Entidad e : entidadDao.listarActivas()) {
                if (!antes.contains(e.getId())) {
                    usuarioDao.asignar(Sesion.usuario().id(), e.getId(), Rol.ADMIN);
                    nueva = e.getId();
                }
            }
            recargarEntidades(nueva != null ? nueva : activaId());
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la pantalla de alta de entidad", e);
        }
    }

    private Integer activaId() {
        return Sesion.entidadActiva() == null ? null : Sesion.entidadActiva().getId();
    }

    @FXML
    private void alEditarEntidad() {
        Entidad e = Sesion.entidadActiva();
        if (e == null) {
            return;
        }
        if (!Sesion.esAdmin()) {
            Ui.error("Solo un ADMIN puede editar los datos de la entidad.");
            return;
        }
        Ui.formulario("Editar entidad",
                v -> v.get(0).isBlank() ? "El nombre es obligatorio." : null,
                Ui.Campo.texto("Nombre", e.getNombre()),
                Ui.Campo.texto("CIF", e.getCif()),
                Ui.Campo.texto("Dirección", e.getDireccion()),
                Ui.Campo.texto("Localidad", e.getLocalidad()),
                Ui.Campo.texto("Provincia", e.getProvincia())).ifPresent(v -> {
            e.setNombre(v.get(0));
            e.setCif(v.get(1).isBlank() ? null : v.get(1));
            e.setDireccion(v.get(2).isBlank() ? null : v.get(2));
            e.setLocalidad(v.get(3).isBlank() ? null : v.get(3));
            e.setProvincia(v.get(4).isBlank() ? null : v.get(4));
            entidadDao.actualizar(e);
            recargarEntidades(e.getId());
        });
    }

    @FXML
    private void alCambiarLogo() {
        Entidad e = Sesion.entidadActiva();
        if (e == null) {
            return;
        }
        if (!Sesion.esAdmin()) {
            Ui.error("Solo un ADMIN puede cambiar el logo de la entidad.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Elegir logo de " + e.getNombre());
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        File origen = fc.showOpenDialog(pestanas.getScene().getWindow());
        if (origen == null) {
            return;
        }
        try {
            String nombre = origen.getName();
            String ext = nombre.contains(".") ? nombre.substring(nombre.lastIndexOf('.')).toLowerCase() : ".png";
            java.nio.file.Path carpeta = DatabaseManager.carpetaDatos().resolve("logos");
            java.nio.file.Files.createDirectories(carpeta);
            String destino = "entidad-" + e.getId() + "-" + System.currentTimeMillis() + ext;
            java.nio.file.Files.copy(origen.toPath(), carpeta.resolve(destino));
            if (new javafx.scene.image.Image(carpeta.resolve(destino).toUri().toString()).isError()) {
                java.nio.file.Files.deleteIfExists(carpeta.resolve(destino));
                Ui.error("No se pudo leer esa imagen. Prueba con un PNG o JPG.");
                return;
            }
            borrarLogoAnterior(e.getId());
            entidadDao.guardarLogo(e.getId(), "logos/" + destino);
            recargarEntidades(e.getId());
        } catch (IOException ex) {
            Ui.error("No se pudo guardar el logo: " + ex.getMessage());
        }
    }

    @FXML
    private void alQuitarLogo() {
        Entidad e = Sesion.entidadActiva();
        if (e == null || !Sesion.esAdmin()) {
            Ui.error("Solo un ADMIN puede cambiar el logo de la entidad.");
            return;
        }
        if (entidadDao.logo(e.getId()) == null) {
            Ui.info("La entidad ya usa el logo predefinido.");
        } else if (Ui.confirmar("¿Quitar el logo propio y volver al predefinido?")) {
            borrarLogoAnterior(e.getId());
            entidadDao.guardarLogo(e.getId(), null);
            recargarEntidades(e.getId());
        }
    }

    private void borrarLogoAnterior(int entidadId) {
        String anterior = entidadDao.logo(entidadId);
        if (anterior != null) {
            try {
                java.nio.file.Files.deleteIfExists(DatabaseManager.carpetaDatos().resolve(anterior));
            } catch (IOException ignorado) {
                // un fichero huerfano no afecta al funcionamiento
            }
        }
    }

    @FXML
    private void alDesactivarEntidad() {
        Entidad e = Sesion.entidadActiva();
        if (e != null && Sesion.esAdmin() && Ui.confirmar("¿Desactivar \"" + e.getNombre()
                + "\"? Dejará de aparecer, pero sus datos se conservan en la base de datos.")) {
            entidadDao.desactivar(e.getId());
            recargarEntidades(null);
            if (Sesion.entidadActiva() == null) {
                Ui.info("No te quedan entidades activas. Añade una desde el menú Entidades.");
            }
        }
    }

    @FXML
    private void alCopiaSeguridad() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Guardar copia de seguridad");
        fc.setInitialFileName("asociaciones-" + LocalDate.now() + ".zip");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Copia de seguridad", "*.zip"));
        File destino = fc.showSaveDialog(pestanas.getScene().getWindow());
        if (destino != null) {
            try {
                DatabaseManager.copiaSeguridad(destino.toPath());
                Ui.info("Copia guardada en:\n" + destino);
            } catch (RuntimeException e) {
                Ui.error(e.getMessage());
            }
        }
    }

    @FXML
    private void alRestaurar() {
        if (!Sesion.esAdmin()) {
            Ui.error("Solo un ADMIN puede restaurar una copia de seguridad.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Elegir copia de seguridad");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Copia de seguridad", "*.zip", "*.db"));
        File origen = fc.showOpenDialog(pestanas.getScene().getWindow());
        if (origen != null && Ui.confirmar("Se sustituirán TODOS los datos actuales por los de la copia "
                + "(se guarda antes una copia de seguridad de lo actual) y la aplicación se cerrará. ¿Continuar?")) {
            try {
                DatabaseManager.restaurar(origen.toPath());
                Ui.info("Copia restaurada. Vuelve a abrir la aplicación.");
                Platform.exit();
            } catch (RuntimeException e) {
                Ui.error(e.getMessage());
            }
        }
    }

    @FXML
    private void alCambiarPassword() {
        Ui.formulario("Cambiar mi contraseña", v -> {
            if (usuarioDao.autenticar(Sesion.usuario().nombreUsuario(), v.get(0).toCharArray()).isEmpty()) {
                return "La contraseña actual no es correcta.";
            }
            if (v.get(1).length() < 6) {
                return "La nueva contraseña debe tener al menos 6 caracteres.";
            }
            return v.get(1).equals(v.get(2)) ? null : "Las contraseñas nuevas no coinciden.";
        },
                Ui.Campo.password("Contraseña actual"),
                Ui.Campo.password("Nueva contraseña"),
                Ui.Campo.password("Repetir nueva")).ifPresent(v -> {
            usuarioDao.cambiarPassword(Sesion.usuario().id(), v.get(1).toCharArray());
            Ui.info("Contraseña cambiada.");
        });
    }

    /** Celda del selector de entidad: icono de su clase + nombre. */
    private static final class CeldaEntidad extends javafx.scene.control.ListCell<Entidad> {
        @Override
        protected void updateItem(Entidad e, boolean vacia) {
            super.updateItem(e, vacia);
            setText(vacia || e == null ? null : e.getNombre());
            setGraphic(vacia || e == null ? null : IconosEntidad.de(e, 18));
        }
    }
}
