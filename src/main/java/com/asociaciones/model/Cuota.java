package com.asociaciones.model;

/** Cuota (o recibo) cargada a un socio. */
public record Cuota(Integer id, int socioId, String concepto, double importe, String fecha,
                    boolean pagada, String fechaPago) {
}
