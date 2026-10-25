package com.asociaciones.model;

/** Persona que accede a la aplicacion (no es un socio). */
public record Usuario(Integer id, String nombreUsuario, String nombreCompleto, String email) {

    @Override
    public String toString() {
        return nombreUsuario;
    }
}
