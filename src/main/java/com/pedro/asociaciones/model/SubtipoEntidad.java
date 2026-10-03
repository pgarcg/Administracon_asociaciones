package com.pedro.asociaciones.model;

/**
 * Fila del catalogo {@code subtipo_entidad}. Segun el tipo de entidad al que
 * pertenece representa cosas distintas: para una entidad FESTERA es el
 * subtipo (falla, peña taurina, clavaria...); para una DEPORTIVA es la
 * disciplina (futbol, baloncesto...). Es una tabla abierta: el usuario puede
 * dar de alta nuevos valores desde la propia aplicacion.
 */
public class SubtipoEntidad {
    private final int id;
    private final int tipoEntidadId;
    private final String nombre;

    public SubtipoEntidad(int id, int tipoEntidadId, String nombre) {
        this.id = id;
        this.tipoEntidadId = tipoEntidadId;
        this.nombre = nombre;
    }

    public int getId() {
        return id;
    }

    public int getTipoEntidadId() {
        return tipoEntidadId;
    }

    public String getNombre() {
        return nombre;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
