package com.asociaciones.model;

/** Participaciones de una loteria adquiridas por un socio o por un comprador externo. */
public record Participacion(Integer id, int loteriaId, Integer socioId, String comprador,
                            int cantidad, boolean pagada) {
}
