package com.asociaciones.dao;

import com.asociaciones.db.DatabaseManager;
import com.asociaciones.model.Entidad;
import com.asociaciones.model.Factura;
import com.asociaciones.model.FacturaLinea;
import com.asociaciones.model.Socio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Montaje comun de las pruebas de DAOs: base SQLite en memoria con dos entidades y utilidades para crear datos. */
abstract class DaoTestBase {

    protected Connection conn;
    protected int entidadId;
    protected int otraEntidadId;

    @BeforeEach
    void preparar() throws Exception {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        conn.createStatement().execute("PRAGMA foreign_keys = ON");
        DatabaseManager.aplicarEsquema(conn);
        entidadId = new EntidadDao(conn).crear(new Entidad("Uno", 1, 1));
        otraEntidadId = new EntidadDao(conn).crear(new Entidad("Dos", 2, null));
    }

    @AfterEach
    void cerrar() throws Exception {
        conn.close();
    }

    protected int socio(int entidad, String nombre) {
        return new SocioDao(conn).crear(new Socio(null, entidad, nombre, null, null, null, null, null));
    }

    protected Factura factura(int entidad, Factura.Tipo tipo, Factura.Documento doc, String numero, String fecha,
                              Integer cuotaId, Integer partId, FacturaLinea... lineas) {
        return new Factura(null, entidad, tipo, doc, numero, fecha, "Tercero", null, null, null, "Varios", null,
                Factura.Estado.PENDIENTE, null, cuotaId, partId, List.of(lineas));
    }

    protected static FacturaLinea linea(double cant, double precio, double iva) {
        return new FacturaLinea(null, "Concepto", cant, precio, iva);
    }

    protected void assertAutoCommit() {
        try {
            assertTrue(conn.getAutoCommit());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
