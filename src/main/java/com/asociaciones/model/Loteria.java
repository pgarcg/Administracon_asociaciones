package com.asociaciones.model;

/** Numero de loteria jugado por la entidad, dividido en participaciones. */
public record Loteria(Integer id, int entidadId, String nombre, String numero, String fechaSorteo,
                      double precioParticipacion, int totalParticipaciones, Double premio) {

    /** Premio que corresponde a cada participacion (0 si aun no hay premio). */
    public double premioPorParticipacion() {
        if (premio == null || totalParticipaciones <= 0) {
            return 0;
        }
        return premio / totalParticipaciones;
    }

    @Override
    public String toString() {
        return nombre + " (" + numero + ")";
    }
}
