package com.asociaciones.ui;

import com.asociaciones.dao.CuotaDao;
import com.asociaciones.dao.SocioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Cuota;
import com.asociaciones.model.Socio;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.Scene;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Socios de la entidad activa: altas, bajas y cuotas. */
public class SociosView implements Vista {

    private final SocioDao socioDao = new SocioDao(DatabaseManager.getConnection());
    private final CuotaDao cuotaDao = new CuotaDao(DatabaseManager.getConnection());

    private final TableView<Socio> tabla = new TableView<>();
    private final CheckBox verBajas = new CheckBox("Ver también las bajas");
    private final ComboBox<String> filtroCategoria = new ComboBox<>();
    private static final String TODAS = "Todas las categorías";
    private final Label resumen = new Label();
    private final Button nuevo = new Button("Nuevo socio...");
    private final Button editar = new Button("Editar...");
    private final Button baja = new Button("Dar de baja / reactivar");
    private final Button cuotas = new Button("Cuotas del socio...");
    private final Button cuotaMasiva = new Button("Cuota a todos los socios...");
    private final VBox raiz = new VBox(10);

    public SociosView() {
        tabla.getColumns().addAll(
                Ui.<Socio>columna("Nombre", Socio::nombre),
                Ui.<Socio>columna("Categoría", s -> s.categoria() == null ? "—" : s.categoria()),
                Ui.<Socio>columna("DNI", s -> Ui.vacio(s.dni())),
                Ui.<Socio>columna("Teléfono", s -> Ui.vacio(s.telefono())),
                Ui.<Socio>columna("Email", s -> Ui.vacio(s.email())),
                Ui.<Socio>columna("Alta", Socio::fechaAlta),
                Ui.<Socio>columna("Estado", s -> s.activo() ? "Activo" : "Baja " + s.fechaBaja()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        verBajas.setOnAction(e -> recargar());
        nuevo.setOnAction(e -> alNuevo());
        editar.setOnAction(e -> seleccionado().ifPresent(this::alEditar));
        baja.setOnAction(e -> seleccionado().ifPresent(this::alCambiarBaja));
        cuotas.setOnAction(e -> seleccionado().ifPresent(this::alVerCuotas));
        cuotaMasiva.setOnAction(e -> alCuotaMasiva());

        filtroCategoria.setOnAction(e -> recargar());
        nuevo.getStyleClass().add("primary");
        FlowPane botones = new FlowPane(8, 8, nuevo, editar, baja, cuotas, cuotaMasiva, filtroCategoria, verBajas);
        botones.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        for (Button b : List.of(nuevo, editar, baja, cuotas, cuotaMasiva)) {
            b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        }
        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(botones, tabla, resumen);
        VBox.setVgrow(tabla, javafx.scene.layout.Priority.ALWAYS);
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
        prepararFiltro();
        String filtro = filtroCategoria.getValue();
        List<Socio> socios = socioDao.listar(entidadId, verBajas.isSelected()).stream()
                .filter(s -> filtro == null || TODAS.equals(filtro) || filtro.equals(s.categoria())).toList();
        tabla.setItems(FXCollections.observableArrayList(socios));
        long activos = socios.stream().filter(Socio::activo).count();
        resumen.setText(activos + " socios activos · cuotas pendientes de cobro: "
                + Ui.dinero(cuotaDao.totalPendiente(entidadId)));
        boolean editable = Sesion.puedeEditar();
        for (Button b : List.of(nuevo, editar, baja, cuotaMasiva)) {
            b.setDisable(!editable);
        }
    }

    /** Categorias habituales segun el tipo de entidad (el id 2 del catalogo es el club deportivo). */
    public static List<String> categorias(com.asociaciones.model.Entidad entidad) {
        return entidad != null && entidad.getTipoEntidadId() == 2
                ? List.of("Socio", "Abonado", "Jugador", "Directivo", "Colaborador")
                : List.of("Festero", "Abonado", "Colaborador", "Infantil", "Directivo");
    }

    private void prepararFiltro() {
        List<String> opciones = new java.util.ArrayList<>();
        opciones.add(TODAS);
        opciones.addAll(categorias(Sesion.entidadActiva()));
        if (!opciones.equals(filtroCategoria.getItems())) {
            String actual = filtroCategoria.getValue();
            filtroCategoria.getItems().setAll(opciones);
            filtroCategoria.setValue(actual != null && opciones.contains(actual) ? actual : TODAS);
        }
    }

    /** Muestra solo una categoria (la usan los accesos directos de la pantalla de inicio). */
    public void filtrarPorCategoria(String categoria) {
        prepararFiltro();
        filtroCategoria.setValue(categoria == null ? TODAS : categoria);
    }

    private Optional<Socio> seleccionado() {
        Socio s = tabla.getSelectionModel().getSelectedItem();
        if (s == null) {
            Ui.info("Selecciona primero un socio de la lista.");
        }
        return Optional.ofNullable(s);
    }

    private void alNuevo() {
        pedirDatos("Nuevo socio", null).ifPresent(v -> {
            socioDao.crear(new Socio(null, Sesion.entidadActiva().getId(), v.get(0), v.get(1), v.get(2), v.get(3), null, null, v.get(4)));
            recargar();
        });
    }

    private void alEditar(Socio s) {
        pedirDatos("Editar socio", s).ifPresent(v -> {
            socioDao.actualizar(new Socio(s.id(), s.entidadId(), v.get(0), v.get(1), v.get(2), v.get(3), s.fechaAlta(), s.fechaBaja(), v.get(4)));
            recargar();
        });
    }

    private Optional<List<String>> pedirDatos(String titulo, Socio s) {
        return Ui.formulario(titulo,
                v -> v.get(0).isBlank() ? "El nombre es obligatorio." : null,
                Ui.Campo.texto("Nombre", s == null ? "" : s.nombre()),
                Ui.Campo.texto("DNI", s == null ? "" : Ui.vacio(s.dni())),
                Ui.Campo.texto("Teléfono", s == null ? "" : Ui.vacio(s.telefono())),
                Ui.Campo.texto("Email", s == null ? "" : Ui.vacio(s.email())),
                new Ui.Campo("Categoría", s != null && s.categoria() != null ? s.categoria() : categorias(Sesion.entidadActiva()).get(0),
                        categorias(Sesion.entidadActiva()), false));
    }

    private void alCambiarBaja(Socio s) {
        if (s.activo()) {
            if (Ui.confirmar("¿Dar de baja a " + s.nombre() + "? Sus datos se conservan.")) {
                socioDao.darDeBaja(s.id());
            }
        } else {
            socioDao.reactivar(s.id());
        }
        recargar();
    }

    private void alCuotaMasiva() {
        Ui.formulario("Cuota a todos los socios activos",
                v -> v.get(0).isBlank() ? "El concepto es obligatorio." : validarImporte(v.get(1)),
                Ui.Campo.texto("Concepto", "Cuota " + LocalDate.now().getYear()),
                Ui.Campo.texto("Importe (€)")).ifPresent(v -> {
            double importe = Ui.parseImporte(v.get(1));
            List<Socio> activos = socioDao.listar(Sesion.entidadActiva().getId(), false);
            if (Ui.confirmar("Se cargarán " + Ui.dinero(importe) + " a " + activos.size() + " socios. ¿Continuar?")) {
                String hoy = LocalDate.now().toString();
                activos.forEach(s -> cuotaDao.crear(new Cuota(null, s.id(), v.get(0), importe, hoy, false, null)));
                recargar();
            }
        });
    }

    static String validarImporte(String texto) {
        try {
            if (Ui.parseImporte(texto) <= 0) {
                return "El importe debe ser mayor que 0.";
            }
            return null;
        } catch (IllegalArgumentException e) {
            return "Importe no válido.";
        }
    }

    private void alVerCuotas(Socio socio) {
        TableView<Cuota> t = new TableView<>();
        t.getColumns().addAll(
                Ui.<Cuota>columna("Concepto", Cuota::concepto),
                Ui.<Cuota>columna("Importe", c -> Ui.dinero(c.importe())),
                Ui.<Cuota>columna("Fecha", Cuota::fecha),
                Ui.<Cuota>columna("Estado", c -> c.pagada() ? "Pagada " + c.fechaPago() : "Pendiente"));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Runnable refrescar = () -> {
            int seleccion = t.getSelectionModel().getSelectedIndex();
            t.setItems(FXCollections.observableArrayList(cuotaDao.listarPorSocio(socio.id())));
            if (seleccion >= 0 && seleccion < t.getItems().size()) {
                t.getSelectionModel().select(seleccion); // mantiene la fila tras cobrar/anular/editar
            }
        };
        refrescar.run();

        Button anadir = new Button("Añadir cuota...");
        anadir.setOnAction(e -> Ui.formulario("Nueva cuota",
                v -> v.get(0).isBlank() ? "El concepto es obligatorio." : validarImporte(v.get(1)),
                Ui.Campo.texto("Concepto", "Cuota " + LocalDate.now().getYear()),
                Ui.Campo.texto("Importe (€)")).ifPresent(v -> {
            cuotaDao.crear(new Cuota(null, socio.id(), v.get(0), Ui.parseImporte(v.get(1)),
                    LocalDate.now().toString(), false, null));
            refrescar.run();
        }));
        Button cobrar = new Button("Marcar como cobrada");
        cobrar.setOnAction(e -> {
            Cuota c = t.getSelectionModel().getSelectedItem();
            if (c == null || c.pagada()) {
                Ui.info("Selecciona una cuota pendiente.");
                return;
            }
            try {
                cuotaDao.cobrar(c, socio.entidadId(), socio.nombre());
            } catch (IllegalStateException ex) {
                Ui.error(ex.getMessage());
            }
            refrescar.run();
            recargar();
        });
        Button anular = new Button("Anular cobro");
        anular.setOnAction(e -> {
            Cuota c = t.getSelectionModel().getSelectedItem();
            if (c == null || !c.pagada()) {
                Ui.info("Selecciona una cuota cobrada.");
            } else if (Ui.confirmar("La cuota volverá a pendiente y se eliminará su ingreso en Capital. ¿Continuar?")) {
                cuotaDao.anularCobro(c);
                refrescar.run();
                recargar();
            }
        });
        Button editarCuota = new Button("Editar...");
        editarCuota.setOnAction(e -> {
            Cuota c = t.getSelectionModel().getSelectedItem();
            if (c == null || c.pagada()) {
                Ui.info("Selecciona una cuota pendiente (las cobradas se anulan primero).");
                return;
            }
            Ui.formulario("Editar cuota",
                    v -> v.get(0).isBlank() ? "El concepto es obligatorio." : validarImporte(v.get(1)),
                    Ui.Campo.texto("Concepto", c.concepto()),
                    Ui.Campo.texto("Importe (€)", String.valueOf(c.importe()))).ifPresent(v -> {
                cuotaDao.actualizarPendiente(new Cuota(c.id(), c.socioId(), v.get(0), Ui.parseImporte(v.get(1)),
                        c.fecha(), false, null));
                refrescar.run();
                recargar();
            });
        });
        Button borrar = new Button("Eliminar");
        borrar.setOnAction(e -> {
            Cuota c = t.getSelectionModel().getSelectedItem();
            if (c == null || c.pagada()) {
                Ui.info("Selecciona una cuota pendiente (las cobradas se anulan primero).");
            } else if (Ui.confirmar("¿Eliminar la cuota \"" + c.concepto() + "\"?")) {
                try {
                    cuotaDao.eliminarPendiente(c.id());
                } catch (IllegalStateException ex) {
                    Ui.error(ex.getMessage());
                }
                refrescar.run();
                recargar();
            }
        });
        Button facturar = new Button("Factura de la cuota...");
        facturar.setOnAction(e -> {
            Cuota c = t.getSelectionModel().getSelectedItem();
            if (c == null) {
                Ui.info("Selecciona una cuota.");
            } else {
                FacturaAcciones.facturarCuota(c, socio);
            }
        });
        facturar.setDisable(!Sesion.puedeEditar());
        for (Button b : List.of(anadir, cobrar, anular, editarCuota, borrar)) {
            b.setDisable(!Sesion.puedeEditar());
        }

        VBox contenido = new VBox(10, new HBox(8, anadir, cobrar, anular, editarCuota, borrar, facturar), t,
                new Label("Al cobrar una cuota se registra automáticamente un ingreso en Capital."));
        contenido.setPadding(new Insets(12));
        Stage st = new Stage();
        st.setTitle("Cuotas de " + socio.nombre());
        st.initModality(Modality.APPLICATION_MODAL);
        st.setScene(Ui.tema(new Scene(contenido, 640, 420)));
        st.showAndWait();
    }
}
