package com.asociaciones.ui;

import com.asociaciones.model.Entidad;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Usuario;

/** Usuario autenticado y entidad activa de la sesion en curso. */
public final class Sesion {

    private static Usuario usuario;
    private static Entidad entidadActiva;
    private static Rol rolActivo = Rol.CONSULTA;

    private Sesion() {
    }

    public static Usuario usuario() {
        return usuario;
    }

    public static Entidad entidadActiva() {
        return entidadActiva;
    }

    public static Rol rolActivo() {
        return rolActivo;
    }

    public static boolean puedeEditar() {
        return rolActivo.puedeEditar();
    }

    public static boolean esAdmin() {
        return rolActivo == Rol.ADMIN;
    }

    public static void iniciar(Usuario u) {
        usuario = u;
        entidadActiva = null;
        rolActivo = Rol.CONSULTA;
    }

    public static void activar(Entidad e, Rol rol) {
        entidadActiva = e;
        rolActivo = rol;
    }
}
