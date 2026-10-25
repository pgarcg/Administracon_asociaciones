package com.asociaciones.model;

/** Apunte de capital: ingreso o gasto de una entidad. */
public record Movimiento(Integer id, int entidadId, String fecha, Tipo tipo, String categoria,
                         String concepto, double importe) {

    public enum Tipo { INGRESO, GASTO }
}
