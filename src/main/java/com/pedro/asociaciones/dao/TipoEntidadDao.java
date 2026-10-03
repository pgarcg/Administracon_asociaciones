package com.pedro.asociaciones.dao;

import com.pedro.asociaciones.model.TipoEntidad;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Acceso de solo lectura al catalogo {@code tipo_entidad}. */
public class TipoEntidadDao {

    private final Connection connection;

    public TipoEntidadDao(Connection connection) {
        this.connection = connection;
    }

    public List<TipoEntidad> listarTodos() {
        String sql = "SELECT id, codigo, nombre FROM tipo_entidad ORDER BY id";
        List<TipoEntidad> resultado = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                resultado.add(new TipoEntidad(rs.getInt("id"), rs.getString("codigo"), rs.getString("nombre")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron listar los tipos de entidad", e);
        }
        return resultado;
    }
}
