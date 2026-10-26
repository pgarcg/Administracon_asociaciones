package com.asociaciones.ui;

/** Apartados de la aplicacion a los que se llega desde la barra lateral y la pantalla de inicio. */
public enum Seccion {
    INICIO("Inicio"),
    SOCIOS("Socios"),
    ABONADOS("Abonados"),
    CAPITAL("Capital"),
    GRAFICOS("Gráficos"),
    FACTURAS("Facturas"),
    INFORME("Informe de gastos"),
    LOTERIAS("Loterías"),
    REUNIONES("Reuniones"),
    USUARIOS("Usuarios");

    private final String titulo;

    Seccion(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }
}
