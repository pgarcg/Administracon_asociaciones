package com.asociaciones.dao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Utilidades JDBC de la capa de acceso a datos. */
class JdbcTest extends DaoTestBase {

    @Test
    void jdbcActualizarDevuelveIdSoloEnInsert() {
        int id = com.asociaciones.db.Jdbc.actualizar(conn,
                "INSERT INTO entidad (nombre, tipo_entidad_id) VALUES (?, 1)", "Nueva");
        assertTrue(id > 0);
        assertEquals(0, com.asociaciones.db.Jdbc.actualizar(conn, "UPDATE entidad SET nombre = ? WHERE id = ?", "N2", id));
        assertEquals(0, com.asociaciones.db.Jdbc.escalar(conn, "SELECT COUNT(*) FROM entidad WHERE id = ?", 987654), 0);
        assertEquals(0, com.asociaciones.db.Jdbc.escalar(conn, "SELECT 1 WHERE 0 = 1"), 0);
    }
}
