package com.asociaciones.model;

/** Reunion de una entidad: convocatoria (fecha, hora, lugar, orden del dia) y, despues, su acta. */
public record Reunion(Integer id, int entidadId, String fecha, String hora, String lugar, String titulo,
                      String ordenDia, String acta, boolean realizada) {
}
