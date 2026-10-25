package com.asociaciones.dao;

import com.asociaciones.model.SubtipoEntidad;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Acceso al catalogo {@code subtipo_entidad} (subtipos festeros o
 * disciplinas deportivas, segun el tipo de entidad). Es una tabla abierta:
 * ademas de listar, permite dar de alta nuevos valores desde la aplicacion.
 */
public class SubtipoEntidadDao {

    private final Connection connection;

    public SubtipoEntidadDao(Connection connection) {
        this.connection = connection;
    }

    public List<SubtipoEntidad> listarPorTipo(int tipoEntidadId) {
        String sql = "SELECT id, tipo_entidad_id, nombre FROM subtipo_entidad "
                + "WHERE tipo_entidad_id = ? ORDER BY nombre";
        List<SubtipoEntidad> resultado = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, tipoEntidadId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(new SubtipoEntidad(
                            rs.getInt("id"), rs.getInt("tipo_entidad_id"), rs.getString("nombre")));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron listar los subtipos de entidad", e);
        }
        return resultado;
    }

    /** Nombre del subtipo, o null si el id es null o no existe. */
    public String nombre(Integer id) {
        if (id == null) {
            return null;
        }
        try (PreparedStatement ps = connection.prepareStatement("SELECT nombre FROM subtipo_entidad WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el subtipo de entidad", e);
        }
    }

    /**
     * Da de alta un nuevo subtipo/disciplina para un tipo de entidad y devuelve su id.
     * Si ya existe uno con el mismo nombre (sin distinguir mayusculas) devuelve el existente.
     */
    public int crear(int tipoEntidadId, String nombre) {
        String limpio = nombre.strip();
        Integer existente = buscarIdPorNombre(tipoEntidadId, limpio);
        if (existente != null) {
            return existente;
        }
        String sql = "INSERT INTO subtipo_entidad (tipo_entidad_id, nombre) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tipoEntidadId);
            ps.setString(2, limpio);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new IllegalStateException("No se genero id para el nuevo subtipo de entidad");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo crear el subtipo de entidad", e);
        }
    }

    private Integer buscarIdPorNombre(int tipoEntidadId, String nombre) {
        String sql = "SELECT id FROM subtipo_entidad WHERE tipo_entidad_id = ? AND nombre = ? COLLATE NOCASE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, tipoEntidadId);
            ps.setString(2, nombre);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo buscar el subtipo de entidad", e);
        }
    }
}
