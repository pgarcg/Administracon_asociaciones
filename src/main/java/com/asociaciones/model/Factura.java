package com.asociaciones.model;

import java.util.List;

/**
 * Factura o recibo. EMITIDA: la entidad cobra a un tercero (ingreso). RECIBIDA: un proveedor
 * factura a la entidad (gasto). Si procede de una cuota o de una participacion de loteria, el dinero
 * ya se contabiliza desde su origen y la factura solo lo documenta.
 */
public record Factura(Integer id, int entidadId, Tipo tipo, Documento documento, String numero, String fecha,
                      String terceroNombre, String terceroNif, String terceroDireccion, Integer socioId,
                      String categoria, String notas, Estado estado, String fechaPago,
                      Integer cuotaId, Integer participacionId, List<FacturaLinea> lineas) {

    public enum Tipo { EMITIDA, RECIBIDA }

    public enum Documento { FACTURA, RECIBO }

    public enum Estado { PENDIENTE, PAGADA, ANULADA }

    public double base() {
        return lineas.stream().mapToDouble(FacturaLinea::base).sum();
    }

    public double iva() {
        return lineas.stream().mapToDouble(FacturaLinea::iva).sum();
    }

    public double total() {
        return base() + iva();
    }

    /** True si el cobro/pago ya se registra en Capital desde otro origen (cuota o loteria). */
    public boolean vinculada() {
        return cuotaId != null || participacionId != null;
    }
}
