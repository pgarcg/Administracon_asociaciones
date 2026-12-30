package com.asociaciones.ui;

import com.asociaciones.dao.FacturaDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Factura;
import com.asociaciones.util.FacturaHtml;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/** Facturas y recibos de la entidad activa: emitidos (ingresos) y recibidos (gastos). */
public class FacturasView implements Vista {

    private static final String TODAS = "Todas";
    private static final String EMITIDAS = "Emitidas";
    private static final String RECIBIDAS = "Recibidas (gastos)";

    private final FacturaDao dao = new FacturaDao(DatabaseManager.getConnection());

    private final TableView<Factura> tabla = new TableView<>();
    private final ComboBox<String> filtro = new ComboBox<>(FXCollections.observableArrayList(TODAS, EMITIDAS, RECIBIDAS));
    private final Label resumen = new Label();
    private final Button emitir = new Button("Nueva factura...");
    private final Button recibo = new Button("Nuevo recibo...");
    private final Button recibida = new Button("Registrar factura recibida...");
    private final Button ver = new Button("Ver / imprimir");
    private final Button pagar = new Button("Marcar pagada");
    private final Button deshacer = new Button("Deshacer pago");
    private final Button anular = new Button("Anular");
    private final Button adjuntar = new Button("Adjuntar factura...");
    private final Button verFoto = new Button("Ver adjunto");
    private final VBox raiz = new VBox(10);

    public FacturasView() {
        tabla.getColumns().addAll(
                Ui.<Factura>columna("Nº", Factura::numero),
                Ui.<Factura>columna("Fecha", Factura::fecha),
                Ui.<Factura>columna("Documento", f -> FacturaHtml.titulo(f)),
                Ui.<Factura>columna("Cliente / proveedor", Factura::terceroNombre),
                Ui.<Factura>columna("Categoría", f -> Ui.vacio(f.categoria())),
                Ui.<Factura>columna("Total", f -> Ui.dinero(f.total())),
                Ui.<Factura>columna("Estado", f -> f.estado().name()));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        filtro.setValue(TODAS);
        filtro.setOnAction(e -> recargar());

        emitir.getStyleClass().add("primary");
        emitir.setOnAction(e -> nueva(Factura.Tipo.EMITIDA, Factura.Documento.FACTURA));
        recibo.setOnAction(e -> nueva(Factura.Tipo.EMITIDA, Factura.Documento.RECIBO));
        recibida.setOnAction(e -> nueva(Factura.Tipo.RECIBIDA, Factura.Documento.FACTURA));
        ver.setOnAction(e -> conSeleccion(f -> FacturaAcciones.mostrar(Sesion.entidadActiva(), f)));
        pagar.setOnAction(e -> conSeleccion(this::alPagar));
        deshacer.setOnAction(e -> conSeleccion(this::alDeshacer));
        anular.setOnAction(e -> conSeleccion(this::alAnular));
        adjuntar.setOnAction(e -> conSeleccion(this::alAdjuntar));
        verFoto.setOnAction(e -> conSeleccion(this::alVerFoto));

        raiz.setPadding(new Insets(12));
        HBox barra1 = new HBox(8, emitir, recibo, recibida, new Label("   Ver:"), filtro);
        barra1.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        raiz.getChildren().addAll(barra1,
                new HBox(8, ver, pagar, deshacer, anular, adjuntar, verFoto), tabla, resumen,
                new Label("Las facturas no se borran (numeración correlativa): se anulan. "
                        + "Las de cuotas y loterías se crean desde esas pestañas."));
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
        List<Factura> todas = dao.listar(entidadId);
        tabla.setItems(FXCollections.observableArrayList(todas.stream().filter(f -> switch (filtro.getValue()) {
            case EMITIDAS -> f.tipo() == Factura.Tipo.EMITIDA;
            case RECIBIDAS -> f.tipo() == Factura.Tipo.RECIBIDA;
            default -> true;
        }).toList()));
        double[] t = dao.totales(entidadId);
        resumen.setText("Total emitido: " + Ui.dinero(t[0]) + "   Total recibido (gastos): " + Ui.dinero(t[1]));
        for (Button b : List.of(emitir, recibo, recibida, pagar, deshacer, anular, adjuntar)) {
            b.setDisable(!Sesion.puedeEditar());
        }
    }

    private void conSeleccion(Consumer<Factura> accion) {
        Factura f = tabla.getSelectionModel().getSelectedItem();
        if (f == null) {
            Ui.info("Selecciona primero una factura de la lista.");
        } else {
            accion.accept(f);
        }
    }

    private void nueva(Factura.Tipo tipo, Factura.Documento documento) {
        FacturaEditor.abrir(Sesion.entidadActiva(), tipo, documento, null).ifPresent(r -> {
            try {
                Factura guardada = dao.crear(r.factura());
                if (r.pagada()) {
                    dao.marcarPagada(guardada, guardada.fecha());
                }
                recargar();
                if (tipo == Factura.Tipo.RECIBIDA && Ui.confirmar("Factura registrada. ¿Adjuntar ahora la factura (foto o escaneo)?")) {
                    alAdjuntar(guardada);
                }
                if (tipo == Factura.Tipo.EMITIDA && Ui.confirmar(
                        "Documento " + guardada.numero() + " creado. ¿Abrirlo para imprimir?")) {
                    FacturaAcciones.mostrar(Sesion.entidadActiva(), guardada);
                }
            } catch (RuntimeException e) {
                Ui.error(e.getMessage() != null && e.getMessage().contains("UNIQUE")
                        ? "Ya existe un documento con ese número." : e.getMessage());
            }
        });
    }

    /** Copia la foto o escaneo elegido a la carpeta de datos y lo asocia a la factura. */
    private void alAdjuntar(Factura f) {
        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setTitle("Adjuntar factura " + f.numero());
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter(
                "Imágenes", "*.jpg", "*.jpeg", "*.png", "*.bmp", "*.gif"));
        java.io.File origen = fc.showOpenDialog(raiz.getScene().getWindow());
        if (origen == null) {
            return;
        }
        try {
            String nombre = origen.getName();
            String ext = nombre.contains(".") ? nombre.substring(nombre.lastIndexOf('.')).toLowerCase() : ".jpg";
            java.nio.file.Path carpeta = DatabaseManager.carpetaDatos().resolve("facturas");
            java.nio.file.Files.createDirectories(carpeta);
            String destino = "factura-" + f.id() + "-" + System.currentTimeMillis() + ext;
            java.nio.file.Files.copy(origen.toPath(), carpeta.resolve(destino));
            dao.guardarImagen(f.id(), "facturas/" + destino);
            Ui.info("Factura adjuntada a " + f.numero() + ".");
        } catch (java.io.IOException | RuntimeException e) {
            Ui.error("No se pudo adjuntar la factura: " + e.getMessage());
        }
    }

    private void alVerFoto(Factura f) {
        String ruta = dao.imagen(f.id());
        java.nio.file.Path fichero = ruta == null ? null : DatabaseManager.carpetaDatos().resolve(ruta);
        if (fichero == null || !java.nio.file.Files.exists(fichero)) {
            Ui.info("Esta factura no tiene factura adjunta. Usa \"Adjuntar factura...\".");
            return;
        }
        javafx.scene.image.ImageView vista = new javafx.scene.image.ImageView(
                new javafx.scene.image.Image(fichero.toUri().toString()));
        vista.setPreserveRatio(true);
        vista.setFitWidth(780);
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(vista);
        scroll.setPrefSize(820, 640);
        javafx.scene.control.Dialog<Void> d = Ui.tema(new javafx.scene.control.Dialog<>());
        d.setTitle("Factura " + f.numero());
        d.getDialogPane().setContent(scroll);
        d.getDialogPane().getButtonTypes().add(javafx.scene.control.ButtonType.CLOSE);
        d.showAndWait();
    }

    private void alPagar(Factura f) {
        if (f.estado() != Factura.Estado.PENDIENTE) {
            Ui.info("Solo se pueden marcar como pagadas las facturas pendientes.");
        } else if (f.vinculada()) {
            Ui.info("Esta factura sigue el cobro de su cuota o venta de lotería: cóbrala desde esa pestaña.");
        } else {
            dao.marcarPagada(f);
            recargar();
        }
    }

    private void alDeshacer(Factura f) {
        if (f.estado() != Factura.Estado.PAGADA || f.vinculada()) {
            Ui.info("Solo se puede deshacer el pago de facturas propias ya pagadas "
                    + "(las de cuotas/loterías se anulan desde su cobro).");
        } else if (Ui.confirmar("La factura vuelve a pendiente y se elimina su apunte en Capital. ¿Continuar?")) {
            dao.revertirPago(f);
            recargar();
        }
    }

    private void alAnular(Factura f) {
        if (f.estado() == Factura.Estado.ANULADA) {
            Ui.info("Ya está anulada.");
        } else if (Ui.confirmar("¿Anular " + f.numero() + "? Se conserva el número, pero deja de contar en los totales.")) {
            dao.anular(f);
            recargar();
        }
    }
}
