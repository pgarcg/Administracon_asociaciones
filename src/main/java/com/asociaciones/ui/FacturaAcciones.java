package com.asociaciones.ui;

import com.asociaciones.dao.FacturaDao;
import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Cuota;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Loteria;
import com.asociaciones.model.Participacion;
import com.asociaciones.model.Socio;
import com.asociaciones.util.FacturaHtml;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Operaciones de facturacion compartidas por las pestañas (cuotas, loterias, facturas). */
public final class FacturaAcciones {

    private FacturaAcciones() {
    }

    private static FacturaDao dao() {
        return new FacturaDao(DatabaseManager.getConnection());
    }

    /** Factura de una cuota. Si ya existe una no anulada, la muestra en vez de duplicarla. */
    public static void facturarCuota(Cuota cuota, Socio socio) {
        Entidad entidad = Sesion.entidadActiva();
        FacturaDao dao = dao();
        Optional<Factura> existente = dao.buscarPorCuota(cuota.id());
        if (existente.isPresent()) {
            Ui.info("Esta cuota ya tiene la factura " + existente.get().numero() + ". Se abrirá para imprimir.");
            mostrar(entidad, existente.get());
            return;
        }
        Factura plantilla = new Factura(null, entidad.getId(), Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "",
                LocalDate.now().toString(), socio.nombre(), socio.dni(), null, socio.id(), "Cuotas", null,
                cuota.pagada() ? Factura.Estado.PAGADA : Factura.Estado.PENDIENTE, null, cuota.id(), null,
                List.of(new FacturaLinea(null, cuota.concepto(), 1, cuota.importe(), 0)));
        crearDesdePlantilla(entidad, dao, plantilla);
    }

    /**
     * Documento de una venta de loteria: factura si esta pagada, recibo de entrega si solo se ha entregado.
     */
    public static void documentoParticipacion(Loteria loteria, Participacion p) {
        Entidad entidad = Sesion.entidadActiva();
        FacturaDao dao = dao();
        Factura.Documento doc = p.pagada() ? Factura.Documento.FACTURA : Factura.Documento.RECIBO;
        Optional<Factura> existente = dao.buscarPorParticipacion(p.id(), doc);
        if (existente.isPresent()) {
            Ui.info("Esta venta ya tiene el documento " + existente.get().numero() + ". Se abrirá para imprimir.");
            mostrar(entidad, existente.get());
            return;
        }
        String desc = p.cantidad() + " participación(es) de lotería " + loteria.nombre() + " nº " + loteria.numero();
        Factura plantilla = new Factura(null, entidad.getId(), Factura.Tipo.EMITIDA, doc, "",
                LocalDate.now().toString(), p.comprador(), null, null, p.socioId(), "Loterías",
                p.pagada() ? null : "Entrega de participaciones pendiente de pago.",
                p.pagada() ? Factura.Estado.PAGADA : Factura.Estado.PENDIENTE, null, null, p.id(),
                List.of(new FacturaLinea(null, desc, p.cantidad(), loteria.precioParticipacion(), 0)));
        crearDesdePlantilla(entidad, dao, plantilla);
    }

    private static void crearDesdePlantilla(Entidad entidad, FacturaDao dao, Factura plantilla) {
        FacturaEditor.abrir(entidad, plantilla.tipo(), plantilla.documento(), plantilla).ifPresent(r -> {
            Factura guardada = dao.crear(r.factura());
            dao.sincronizarEstados(entidad.getId());
            mostrar(entidad, guardada);
        });
    }

    /** Genera el documento en un fichero temporal y lo abre en el navegador para imprimir o guardar como PDF. */
    public static void mostrar(Entidad entidad, Factura f) {
        try {
            Factura actual = f.id() == null ? f : dao().listar(f.entidadId()).stream()
                    .filter(x -> x.id().equals(f.id())).findFirst().orElse(f);
            String nombre = FacturaHtml.titulo(actual).replace(' ', '_') + "_" + actual.numero().replace('/', '-') + "_";
            Path fichero = Files.createTempFile(nombre, ".html");
            Files.writeString(fichero, FacturaHtml.generar(entidad, actual), StandardCharsets.UTF_8);
            fichero.toFile().deleteOnExit();
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(fichero.toUri());
            } else {
                Ui.info("Documento generado en:\n" + fichero);
            }
        } catch (IOException | RuntimeException e) {
            Ui.error("No se pudo generar el documento: " + e.getMessage());
        }
    }
}
