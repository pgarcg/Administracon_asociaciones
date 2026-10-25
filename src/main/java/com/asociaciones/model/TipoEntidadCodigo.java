package com.asociaciones.model;

/**
 * Codigos fijos de tipo de entidad. El catalogo real vive en la tabla
 * {@code tipo_entidad}; este enum solo sirve para poder distinguir en el
 * codigo Java el comportamiento propio de cada tipo (por ejemplo, si hay
 * que pedir "subtipo" o "disciplina").
 */
public enum TipoEntidadCodigo {
    FESTERA,
    DEPORTIVA,
    RELIGIOSA,
    MUSICAL,
    OTRO;

    public static TipoEntidadCodigo fromCodigo(String codigo) {
        if (codigo == null) {
            return OTRO;
        }
        try {
            return TipoEntidadCodigo.valueOf(codigo.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OTRO;
        }
    }
}
