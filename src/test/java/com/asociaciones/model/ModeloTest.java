package com.asociaciones.model;

import com.asociaciones.ui.Sesion;
import com.asociaciones.ui.Ui;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModeloTest {

    @AfterEach
    void limpiarSesion() {
        Sesion.iniciar(null);
    }

    @Test
    void permisosPorRol() {
        assertTrue(Rol.ADMIN.puedeEditar());
        assertTrue(Rol.GESTOR.puedeEditar());
        assertFalse(Rol.CONSULTA.puedeEditar());
    }

    @Test
    void sesionNuevaEsDeSoloLecturaHastaActivarEntidad() {
        Sesion.iniciar(new Usuario(1, "ana", "Ana", null));
        assertFalse(Sesion.puedeEditar());
        assertFalse(Sesion.esAdmin());
        assertNull(Sesion.entidadActiva());
        Sesion.activar(new Entidad("E", 1, null), Rol.GESTOR);
        assertTrue(Sesion.puedeEditar());
        assertFalse(Sesion.esAdmin());
        Sesion.activar(new Entidad("E", 1, null), Rol.ADMIN);
        assertTrue(Sesion.esAdmin());
    }

    @Test
    void reiniciarSesionOlvidaLosPermisosAnteriores() {
        Sesion.iniciar(new Usuario(1, "ana", "Ana", null));
        Sesion.activar(new Entidad("E", 1, null), Rol.ADMIN);
        Sesion.iniciar(new Usuario(2, "bob", "Bob", null));
        assertFalse(Sesion.esAdmin());
        assertNull(Sesion.entidadActiva());
        assertEquals("bob", Sesion.usuario().nombreUsuario());
    }

    @Test
    void codigoDeTipoDeEntidadEsTolerante() {
        assertEquals(TipoEntidadCodigo.DEPORTIVA, TipoEntidadCodigo.fromCodigo("deportiva"));
        assertEquals(TipoEntidadCodigo.MUSICAL, TipoEntidadCodigo.fromCodigo("  MUSICAL "));
        assertEquals(TipoEntidadCodigo.OTRO, TipoEntidadCodigo.fromCodigo("desconocido"));
        assertEquals(TipoEntidadCodigo.OTRO, TipoEntidadCodigo.fromCodigo(null));
        assertEquals(TipoEntidadCodigo.OTRO, TipoEntidadCodigo.fromCodigo(""));
    }

    @Test
    void socioActivoSegunFechaDeBaja() {
        assertTrue(new Socio(1, 1, "A", null, null, null, null, null).activo());
        assertTrue(new Socio(1, 1, "A", null, null, null, null, "  ").activo());
        assertFalse(new Socio(1, 1, "A", null, null, null, null, "2026-01-01").activo());
    }

    @Test
    void entidadNuevaEstaActivaPorDefecto() {
        assertTrue(new Entidad("X", 1, null).isActiva());
        assertEquals("X", new Entidad("X", 1, null).toString());
    }

    @Test
    void facturaVinculadaSoloSiTieneCuotaOParticipacion() {
        var libre = new Factura(1, 1, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "1", "2026-01-01", "T", null, null,
                null, null, null, Factura.Estado.PENDIENTE, null, null, null, java.util.List.of());
        var conCuota = new Factura(1, 1, Factura.Tipo.EMITIDA, Factura.Documento.FACTURA, "1", "2026-01-01", "T", null, null,
                null, null, null, Factura.Estado.PENDIENTE, null, 3, null, java.util.List.of());
        assertFalse(libre.vinculada());
        assertTrue(conCuota.vinculada());
    }

    @Test
    void lineaDeFacturaCalculaBaseIvaYTotal() {
        FacturaLinea l = new FacturaLinea(null, "x", 3, 19.99, 21);
        assertEquals(59.97, l.base(), 0.0001);
        assertEquals(12.5937, l.iva(), 0.0001);
        assertEquals(72.5637, l.total(), 0.0001);
        assertEquals(0, new FacturaLinea(null, "x", 0, 100, 21).total(), 0);
    }

    @Test
    void importesAceptanComaPuntoYEspacios() {
        assertEquals(12.5, Ui.parseImporte(" 12,5 "), 0.0001);
        assertEquals(12.5, Ui.parseImporte("12.5"), 0.0001);
        assertEquals(0, Ui.parseImporte("0"), 0);
        assertEquals(1000, Ui.parseImporte("1000"), 0);
    }

    @Test
    void elPuntoDeMilesNoSeConfundeConDecimales() {
        assertEquals(1000, Ui.parseImporte("1.000"), 0);
        assertEquals(1234.56, Ui.parseImporte("1.234,56"), 0.0001);
        assertEquals(1234567, Ui.parseImporte("1.234.567"), 0);
        assertEquals(0.125, Ui.parseImporte("0.125"), 0.0001);
    }

    @Test
    void elValorEditableVuelveALeerseIgual() {
        for (double v : new double[]{0, 12.5, 1.125, 1000, 12345678.9}) {
            assertEquals(v, Ui.parseImporte(Ui.editable(v)), 0.000001);
        }
    }

    @Test
    void importesMalFormadosSeRechazanConMensajeClaro() {
        for (String malo : new String[]{"12,5,3", "1.00,50", "1,000.50", "5d", "1e3", "12 €", "--3", "1e", "uno"}) {
            var ex = assertThrows(IllegalArgumentException.class, () -> Ui.parseImporte(malo), malo);
            assertTrue(ex.getMessage().contains("Importe no valido"));
        }
        assertThrows(NullPointerException.class, () -> Ui.parseImporte(null));
    }
}
