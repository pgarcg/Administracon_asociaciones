package com.asociaciones.ui;

import javafx.scene.Node;

/** Pestaña de la ventana principal que depende de la entidad activa y del rol del usuario. */
public interface Vista {

    Node nodo();

    /** Vuelve a leer los datos de la entidad activa (y reaplica los permisos). */
    void recargar();
}
