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

        raiz.setPadding(new Insets(12));
        HBox barra1 = new HBox(8, emitir, recibo, recibida, new Label("   Ver:"), filtro);
        barra1.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        raiz.getChildren().addAll(barra1,
                new HBox(8, ver, pagar, deshacer, anular), tabla, resumen,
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
        for (Button b : List.of(emitir, recibo, recibida, pagar, deshacer, anular)) {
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
                    dao.marcarPagada(guardada);
                }
                recargar();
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
