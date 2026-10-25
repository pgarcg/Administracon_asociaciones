package com.asociaciones.ui;

import com.asociaciones.dao.CuotaDao;
import com.asociaciones.dao.FacturaDao;
import com.asociaciones.dao.LoteriaDao;
import com.asociaciones.dao.MovimientoDao;
import com.asociaciones.dao.SocioDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.Loteria;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Pantalla de inicio: resumen de la entidad y accesos directos a cada apartado. */
public class HomeView implements Vista {

    private final Consumer<Seccion> navegar;
    private final SocioDao socioDao = new SocioDao(DatabaseManager.getConnection());
    private final CuotaDao cuotaDao = new CuotaDao(DatabaseManager.getConnection());
    private final MovimientoDao movimientoDao = new MovimientoDao(DatabaseManager.getConnection());
    private final FacturaDao facturaDao = new FacturaDao(DatabaseManager.getConnection());
    private final LoteriaDao loteriaDao = new LoteriaDao(DatabaseManager.getConnection());

    private final VBox contenido = new VBox(18);
    private final ScrollPane raiz = new ScrollPane(contenido);

    public HomeView(Consumer<Seccion> navegar) {
        this.navegar = navegar;
        contenido.setPadding(new Insets(24, 28, 28, 28));
        raiz.setFitToWidth(true);
        raiz.setStyle("-fx-background-color: transparent; -fx-background: #f4f6fb;");
    }

    @Override
    public Node nodo() {
        return raiz;
    }

    @Override
    public void recargar() {
        contenido.getChildren().clear();
        Entidad e = Sesion.entidadActiva();
        if (e == null) {
            contenido.getChildren().add(titulo("Bienvenido", "No tienes ninguna entidad activa. Añade una desde el menú Entidades."));
            return;
        }
        int id = e.getId();
        boolean deportiva = e.getTipoEntidadId() == 2;
        Map<String, Integer> porCategoria = socioDao.contarActivosPorCategoria(id);
        int socios = porCategoria.values().stream().mapToInt(Integer::intValue).sum();
        int abonados = porCategoria.getOrDefault("Abonado", 0);
        double saldo = movimientoDao.saldo(id);
        double pendienteCuotas = cuotaDao.totalPendiente(id);
        List<Factura> facturas = facturaDao.listar(id);
        long facturasPendientes = facturas.stream().filter(f -> f.estado() == Factura.Estado.PENDIENTE).count();
        List<Loteria> loterias = loteriaDao.listar(id);

        Label insignia = new Label();
        insignia.setGraphic(IconosEntidad.de(e, 40));
        insignia.getStyleClass().add("entidad-insignia");
        HBox cabecera = new HBox(14, insignia, titulo(e.getNombre(),
                IconosEntidad.descripcion(e) + " · " + LocalDate.now().getYear()));
        cabecera.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        contenido.getChildren().add(cabecera);

        HBox kpis = new HBox(14,
                kpi("Socios activos", String.valueOf(socios), null),
                kpi("Abonados", String.valueOf(abonados), null),
                kpi("Saldo de caja", Ui.dinero(saldo), saldo >= 0 ? "positivo" : "negativo"),
                kpi("Cuotas por cobrar", Ui.dinero(pendienteCuotas), null),
                kpi("Facturas pendientes", String.valueOf(facturasPendientes), null));
        contenido.getChildren().addAll(seccionTitulo("RESUMEN"), kpis);

        contenido.getChildren().add(seccionTitulo("ACCESOS"));
        GridPane rejilla = new GridPane();
        rejilla.setHgap(16);
        rejilla.setVgap(16);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(33.3);
            c.setHgrow(Priority.ALWAYS);
            rejilla.getColumnConstraints().add(c);
        }
        String proximo = loterias.stream().filter(l -> l.fechaSorteo() != null && l.fechaSorteo().compareTo(LocalDate.now().toString()) >= 0)
                .map(l -> "Próximo: " + l.nombre() + " (" + l.fechaSorteo() + ")").reduce((a, b) -> b).orElse(loterias.size() + " números registrados");
        var tiles = new java.util.ArrayList<Node>(List.of(
                tile("personas", "c-indigo", deportiva ? "Socios y jugadores" : "Festeros / Socios", socios + " activos", Seccion.SOCIOS),
                tile("abonado", "c-ambar", "Abonados", abonados + " abonados", Seccion.ABONADOS),
                tile("factura", "c-azul", "Facturas y recibos", facturas.size() + " documentos · " + facturasPendientes + " pendientes", Seccion.FACTURAS),
                tile("capital", "c-verde", "Capital", "Saldo " + Ui.dinero(saldo), Seccion.CAPITAL),
                tile("loteria", "c-rosa", "Loterías", proximo, Seccion.LOTERIAS)));
        if (Sesion.esAdmin()) {
            tiles.add(tile("usuarios", "c-gris", "Usuarios y roles", "Accesos a la entidad", Seccion.USUARIOS));
        }
        for (int i = 0; i < tiles.size(); i++) {
            rejilla.add(tiles.get(i), i % 3, i / 3);
        }
        contenido.getChildren().add(rejilla);

        if (!porCategoria.isEmpty()) {
            HBox chips = new HBox(10);
            porCategoria.forEach((cat, n) -> {
                Label l = new Label(cat + ": " + n);
                l.getStyleClass().add("cabecera-usuario");
                chips.getChildren().add(l);
            });
            contenido.getChildren().addAll(seccionTitulo("SOCIOS POR CATEGORÍA"), chips);
        }
    }

    private VBox titulo(String titulo, String subtitulo) {
        Label t = new Label(titulo);
        t.getStyleClass().add("inicio-titulo");
        Label s = new Label(subtitulo);
        s.getStyleClass().add("inicio-subtitulo");
        return new VBox(2, t, s);
    }

    private Label seccionTitulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("seccion-titulo");
        return l;
    }

    private VBox kpi(String etiqueta, String valor, String estilo) {
        Label v = new Label(valor);
        v.getStyleClass().add("kpi-valor");
        if (estilo != null) {
            v.getStyleClass().add(estilo);
        }
        Label e = new Label(etiqueta);
        e.getStyleClass().add("kpi-etiqueta");
        VBox caja = new VBox(2, v, e);
        caja.getStyleClass().add("kpi");
        HBox.setHgrow(caja, Priority.ALWAYS);
        caja.setMaxWidth(Double.MAX_VALUE);
        return caja;
    }

    private VBox tile(String icono, String color, String titulo, String dato, Seccion destino) {
        Label i = new Label();
        i.setGraphic(Iconos.icono(icono, 26, "tile-svg"));
        i.getStyleClass().addAll("tile-icono", color);
        Label t = new Label(titulo);
        t.getStyleClass().add("tile-titulo");
        Label d = new Label(dato);
        d.getStyleClass().add("tile-dato");
        d.setWrapText(true);
        VBox caja = new VBox(8, i, t, d);
        caja.getStyleClass().add("tile");
        caja.setOnMouseClicked(ev -> navegar.accept(destino));
        GridPane.setHgrow(caja, Priority.ALWAYS);
        return caja;
    }
}
