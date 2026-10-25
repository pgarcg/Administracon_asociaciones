package com.asociaciones.model;

/** Linea de una factura o recibo. */
public record FacturaLinea(Integer id, String descripcion, double cantidad, double precioUnitario, double ivaPct) {

    public double base() {
        return cantidad * precioUnitario;
    }

    public double iva() {
        return base() * ivaPct / 100.0;
    }

    public double total() {
        return base() + iva();
    }
}
