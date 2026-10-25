package com.asociaciones;

import com.asociaciones.ui.MainApp;

/**
 * Punto de entrada para el paquete instalable. JavaFX no arranca si la clase principal hereda de
 * {@code Application} y va por classpath; este lanzador intermedio lo evita.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
