package com.asociaciones.model;

/** Socio de una entidad. Esta de baja cuando {@code fechaBaja} no es nula. */
public record Socio(Integer id, int entidadId, String nombre, String dni, String telefono,
                    String email, String fechaAlta, String fechaBaja, String categoria) {

    public Socio(Integer id, int entidadId, String nombre, String dni, String telefono,
                 String email, String fechaAlta, String fechaBaja) {
        this(id, entidadId, nombre, dni, telefono, email, fechaAlta, fechaBaja, null);
    }

    public boolean activo() {
        return fechaBaja == null || fechaBaja.isBlank();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
