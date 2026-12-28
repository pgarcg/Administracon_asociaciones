package com.asociaciones.ui;

import com.asociaciones.dao.LoteriaDao;
import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.dao.SocioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Movimiento;
import com.asociaciones.model.Participacion;
import com.asociaciones.model.Socio;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Loterías de la entidad activa: números, participaciones y reparto de premios. */
public class LoteriasView implements Vista {

    static final String CATEGORIA = "Loterías";
    private static final String EXTERNO = "(comprador externo)";

    private final LoteriaDao dao = new LoteriaDao(DatabaseManager.getConnection());
    private final SocioDao socioDao = new SocioDao(DatabaseManager.getConnection());
    private final MovimientoDao movimientoDao = new MovimientoDao(DatabaseManager.getConnection());

    private final TableView<Loteria> tabla = new TableView<>();
    private final Button nueva = new Button("Nuevo número...");
    private final Button participaciones = new Button("Participaciones...");
    private final Button premio = new Button("Registrar premio...");
    private final Button reparto = new Button("Ver reparto...");
    private final Button eliminar = new Button("Eliminar");
    private final VBox raiz = new VBox(10);

    public LoteriasView() {
        tabla.getColumns().addAll(
                Ui.<Loteria>columna("Sorteo", Loteria::nombre),
                Ui.<Loteria>columna("Número", Loteria::numero),
                Ui.<Loteria>columna("Fecha", l -> Ui.vacio(l.fechaSorteo())),
                Ui.<Loteria>columna("Precio partic.", l -> Ui.dinero(l.precioParticipacion())),
                Ui.<Loteria>columna("Partic. totales", l -> String.valueOf(l.totalParticipaciones())),
                Ui.<Loteria>columna("Vendidas", l -> String.valueOf(dao.vendidas(l.id()))),
                Ui.<Loteria>columna("Premio", l -> l.premio() == null ? "-" : Ui.dinero(l.premio())));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        nueva.getStyleClass().add("primary");
        nueva.setOnAction(e -> alNueva());
        participaciones.setOnAction(e -> conSeleccion(this::alParticipaciones));
        premio.setOnAction(e -> conSeleccion(this::alPremio));
        reparto.setOnAction(e -> conSeleccion(this::alReparto));
        eliminar.setOnAction(e -> conSeleccion(this::alEliminar));

        raiz.setPadding(new Insets(12));
        raiz.getChildren().addAll(new HBox(8, nueva, participaciones, premio, reparto, eliminar), tabla);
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
        tabla.setItems(FXCollections.observableArrayList(dao.listar(Sesion.entidadActiva().getId())));
        for (Button b : List.of(nueva, premio, eliminar)) {
            b.setDisable(!Sesion.puedeEditar());
        }
    }

    private void conSeleccion(java.util.function.Consumer<Loteria> accion) {
        Loteria l = tabla.getSelectionModel().getSelectedItem();
        if (l == null) {
            Ui.info("Selecciona primero un número de la lista.");
        } else {
            accion.accept(l);
        }
    }

    private void alNueva() {
        Ui.formulario("Nuevo número de lotería", v -> {
            if (v.get(0).isBlank() || v.get(1).isBlank()) {
                return "Sorteo y número son obligatorios.";
            }
            if (!v.get(2).isBlank()) {
                try {
                    LocalDate.parse(v.get(2));
                } catch (DateTimeParseException e) {
                    return "Fecha no válida (usa aaaa-mm-dd).";
                }
            }
            try {
                if (Ui.parseImporte(v.get(3)) < 0) {
                    return "El precio no puede ser negativo.";
                }
                if (Integer.parseInt(v.get(4)) <= 0) {
                    return "Debe haber al menos 1 participación.";
                }
            } catch (IllegalArgumentException e) {
                return "Precio o nº de participaciones no válidos.";
            }
            return null;
        },
                Ui.Campo.texto("Sorteo (p. ej. Navidad)"),
                Ui.Campo.texto("Número"),
                Ui.Campo.texto("Fecha sorteo (aaaa-mm-dd)"),
                Ui.Campo.texto("Precio por participación (€)", "0"),
                Ui.Campo.texto("Participaciones totales", "100")).ifPresent(v -> {
            dao.crear(new Loteria(null, Sesion.entidadActiva().getId(), v.get(0), v.get(1),
                    v.get(2).isBlank() ? null : v.get(2), Ui.parseImporte(v.get(3)), Integer.parseInt(v.get(4)), null));
            recargar();
        });
    }

    private void alPremio(Loteria l) {
        Ui.formulario("Premio de " + l, v -> {
            try {
                return v.get(0).isBlank() || Ui.parseImporte(v.get(0)) >= 0 ? null : "Importe no válido.";
            } catch (IllegalArgumentException e) {
                return "Importe no válido.";
            }
        },
                Ui.Campo.texto("Premio total (€, vacío = sin premio)",
                        l.premio() == null ? "" : Ui.editable(l.premio()))).ifPresent(v -> {
            dao.registrarPremio(l.id(), v.get(0).isBlank() ? null : Ui.parseImporte(v.get(0)));
            recargar();
        });
    }

    private void alEliminar(Loteria l) {
        if (Ui.confirmar("¿Eliminar " + l + " y todas sus participaciones?")) {
            try {
                dao.eliminar(l.id());
            } catch (IllegalStateException ex) {
                Ui.error(ex.getMessage());
            }
            recargar();
        }
    }

    private Map<Integer, String> nombresSocios() {
        return socioDao.listar(Sesion.entidadActiva().getId(), true).stream()
                .collect(Collectors.toMap(Socio::id, Socio::nombre));
    }

    private void alReparto(Loteria l) {
        if (l.premio() == null) {
            Ui.info("Aún no hay premio registrado para este número.");
            return;
        }
        double porPart = l.premioPorParticipacion();
        StringBuilder sb = new StringBuilder();
        sb.append(l).append("\nPremio total: ").append(Ui.dinero(l.premio()))
                .append("  ·  por participación: ").append(Ui.dinero(porPart)).append("\n\n");
        int vendidas = 0;
        for (Participacion p : dao.listarParticipaciones(l.id())) {
            vendidas += p.cantidad();
            sb.append(String.format("%-30s %3d partic. -> %s%s%n", p.comprador(), p.cantidad(),
                    Ui.dinero(p.cantidad() * porPart), p.pagada() ? "" : "  (SIN PAGAR)"));
        }
        int sinVender = Math.max(0, l.totalParticipaciones() - vendidas);
        sb.append(String.format("%nSin vender (para la entidad): %d -> %s", sinVender, Ui.dinero(sinVender * porPart)));

        javafx.scene.control.TextArea area = new javafx.scene.control.TextArea(sb.toString());
        area.setEditable(false);
        area.setStyle("-fx-font-family: monospace;");
        Button registrar = new Button("Registrar parte de la entidad como ingreso");
        registrar.setDisable(!Sesion.puedeEditar() || sinVender == 0);
        Stage st = new Stage();
        registrar.setOnAction(e -> {
            movimientoDao.eliminarPorOrigen("LOTERIA:" + l.id()); // evita duplicar si se registra dos veces
            movimientoDao.crearConOrigen(new Movimiento(null, l.entidadId(), LocalDate.now().toString(),
                    Movimiento.Tipo.INGRESO, CATEGORIA, "Premio lotería " + l + " (no vendidas)", sinVender * porPart),
                    "LOTERIA:" + l.id());
            registrar.setDisable(true);
            Ui.info("Ingreso registrado en Capital.");
        });
        VBox contenido = new VBox(10, area, registrar);
        contenido.setPadding(new Insets(12));
        VBox.setVgrow(area, Priority.ALWAYS);
        st.setTitle("Reparto de " + l);
        st.initModality(Modality.APPLICATION_MODAL);
        st.setScene(Ui.tema(new Scene(contenido, 640, 440)));
        st.showAndWait();
    }

    private void alParticipaciones(Loteria l) {
        Map<Integer, String> socios = nombresSocios();
        TableView<Participacion> t = new TableView<>();
        t.getColumns().addAll(
                Ui.<Participacion>columna("Comprador", p -> p.comprador()),
                Ui.<Participacion>columna("Socio", p -> p.socioId() == null ? "Externo" : socios.getOrDefault(p.socioId(), "?")),
                Ui.<Participacion>columna("Cantidad", p -> String.valueOf(p.cantidad())),
                Ui.<Participacion>columna("Importe", p -> Ui.dinero(p.cantidad() * l.precioParticipacion())),
                Ui.<Participacion>columna("Pago", p -> p.pagada() ? "Pagada" : "Pendiente"));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Label estado = new Label();
        Runnable refrescar = () -> {
            int seleccion = t.getSelectionModel().getSelectedIndex();
            t.setItems(FXCollections.observableArrayList(dao.listarParticipaciones(l.id())));
            if (seleccion >= 0 && seleccion < t.getItems().size()) {
                t.getSelectionModel().select(seleccion);
            }
            estado.setText("Vendidas " + dao.vendidas(l.id()) + " de " + l.totalParticipaciones());
        };
        refrescar.run();

        Button anadir = new Button("Añadir venta...");
        anadir.setOnAction(e -> {
            List<String> opciones = new ArrayList<>();
            opciones.add(EXTERNO);
            Map<String, Integer> porNombre = new java.util.HashMap<>();
            socioDao.listar(Sesion.entidadActiva().getId(), false).forEach(s -> {
                opciones.add(s.nombre());
                porNombre.put(s.nombre(), s.id());
            });
            int quedan = l.totalParticipaciones() - dao.vendidas(l.id());
            Ui.formulario("Venta de participaciones", v -> {
                if (v.get(0).equals(EXTERNO) && v.get(1).isBlank()) {
                    return "Indica el nombre del comprador externo.";
                }
                try {
                    int c = Integer.parseInt(v.get(2));
                    if (c <= 0) {
                        return "La cantidad debe ser mayor que 0.";
                    }
                    if (c > quedan) {
                        return "Solo quedan " + quedan + " participaciones.";
                    }
                } catch (NumberFormatException ex) {
                    return "Cantidad no válida.";
                }
                return null;
            },
                    Ui.Campo.lista("Socio", opciones),
                    Ui.Campo.texto("Nombre (si es externo)"),
                    Ui.Campo.texto("Cantidad", "1"),
                    Ui.Campo.lista("¿Pagada ahora?", List.of("No", "Sí"))).ifPresent(v -> {
                Integer socioId = porNombre.get(v.get(0));
                String comprador = socioId != null ? v.get(0) : v.get(1);
                boolean pagada = v.get(3).equals("Sí");
                int cantidad = Integer.parseInt(v.get(2));
                int id = dao.crearParticipacion(new Participacion(null, l.id(), socioId, comprador, cantidad, pagada));
                if (pagada) {
                    registrarCobro(l, comprador, cantidad, id);
                }
                refrescar.run();
                tabla.refresh();
                if (id == 0) {
                    Ui.error("No se pudo guardar la venta.");
                }
            });
        });
        Button cobrar = new Button("Marcar como pagada");
        cobrar.setOnAction(e -> {
            Participacion p = t.getSelectionModel().getSelectedItem();
            if (p == null || p.pagada()) {
                Ui.info("Selecciona una venta pendiente de pago.");
                return;
            }
            dao.marcarPagada(p.id());
            registrarCobro(l, p.comprador(), p.cantidad(), p.id());
            refrescar.run();
        });
        Button quitar = new Button("Eliminar venta");
        quitar.setOnAction(e -> {
            Participacion p = t.getSelectionModel().getSelectedItem();
            if (p != null && Ui.confirmar("¿Eliminar esta venta? Si estaba pagada, también se elimina su ingreso en Capital.")) {
                try {
                    dao.eliminarParticipacion(p.id());
                    movimientoDao.eliminarPorOrigen("PART:" + p.id());
                } catch (IllegalStateException ex) {
                    Ui.error(ex.getMessage());
                }
                refrescar.run();
                tabla.refresh();
            }
        });
        Button documento = new Button("Factura / recibo de entrega...");
        documento.setOnAction(e -> {
            Participacion p = t.getSelectionModel().getSelectedItem();
            if (p == null) {
                Ui.info("Selecciona una venta.");
            } else {
                FacturaAcciones.documentoParticipacion(l, p);
            }
        });
        documento.setDisable(!Sesion.puedeEditar());
        for (Button b : List.of(anadir, cobrar, quitar)) {
            b.setDisable(!Sesion.puedeEditar());
        }

        VBox contenido = new VBox(10, new HBox(8, anadir, cobrar, quitar, documento), t, estado,
                new Label("Al cobrar participaciones se registra un ingreso en Capital."));
        contenido.setPadding(new Insets(12));
        VBox.setVgrow(t, Priority.ALWAYS);
        Stage st = new Stage();
        st.setTitle("Participaciones de " + l);
        st.initModality(Modality.APPLICATION_MODAL);
        st.setScene(Ui.tema(new Scene(contenido, 640, 420)));
        st.showAndWait();
    }

    private void registrarCobro(Loteria l, String comprador, int cantidad, int participacionId) {
        double importe = cantidad * l.precioParticipacion();
        if (importe > 0) {
            movimientoDao.crearConOrigen(new Movimiento(null, l.entidadId(), LocalDate.now().toString(),
                    Movimiento.Tipo.INGRESO, CATEGORIA, "Participaciones " + l + " - " + comprador, importe),
                    "PART:" + participacionId);
        }
    }
}
