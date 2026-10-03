package com.pedro.asociaciones.model;

/** Fila del catalogo {@code tipo_entidad}: Asociacion festera, Club deportivo, Otra. */
public class TipoEntidad {
    private final int id;
    private final String codigo;
    private final String nombre;

    public TipoEntidad(int id, String codigo, String nombre) {
        this.id = id;
        this.codigo = codigo;
        this.nombre = nombre;
    }

    public int getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public TipoEntidadCodigo getCodigoEnum() {
        return TipoEntidadCodigo.fromCodigo(codigo);
    }

    @Override
    public String toString() {
        return nombre;
    }
}
