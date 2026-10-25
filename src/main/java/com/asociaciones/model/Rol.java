package com.asociaciones.model;

/** Permisos de un usuario sobre una entidad. */
public enum Rol {
    /** Todo, incluida la gestion de usuarios de la entidad. */
    ADMIN,
    /** Altas, bajas y modificaciones de datos. */
    GESTOR,
    /** Solo lectura. */
    CONSULTA;

    public boolean puedeEditar() {
        return this != CONSULTA;
    }
}
