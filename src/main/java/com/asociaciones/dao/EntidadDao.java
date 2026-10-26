package com.asociaciones.dao;

import com.asociaciones.model.Entidad;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Acceso a la tabla {@code entidad}: las asociaciones/clubs que gestiona la instalacion. */
public class EntidadDao {

    private final Connection connection;

    public EntidadDao(Connection connection) {
        this.connection = connection;
    }

    public boolean existeAlgunaEntidad() {
        String sql = "SELECT COUNT(*) FROM entidad";
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo comprobar si existen entidades", e);
        }
    }

    public List<Entidad> listarActivas() {
        String sql = "SELECT id, nombre, tipo_entidad_id, subtipo_entidad_id, cif, direccion, "
                + "localidad, provincia, activa FROM entidad WHERE activa = 1 ORDER BY nombre";
        List<Entidad> resultado = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                resultado.add(mapear(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron listar las entidades", e);
        }
        return resultado;
    }

    /** Entidades activas a las que tiene acceso el usuario. */
    public List<Entidad> listarActivasDeUsuario(int usuarioId) {
        return listarActivas().stream()
                .filter(e -> new UsuarioDao(connection).entidadesDe(usuarioId).contains(e.getId()))
                .toList();
    }

    public void actualizar(Entidad e) {
        String sql = "UPDATE entidad SET nombre = ?, cif = ?, direccion = ?, localidad = ?, provincia = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, e.getNombre());
            ps.setString(2, e.getCif());
            ps.setString(3, e.getDireccion());
            ps.setString(4, e.getLocalidad());
            ps.setString(5, e.getProvincia());
            ps.setInt(6, e.getId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("No se pudo actualizar la entidad", ex);
        }
    }

    /** Baja logica: la entidad y sus datos se conservan, pero deja de aparecer. */
    public void desactivar(int entidadId) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE entidad SET activa = 0 WHERE id = ?")) {
            ps.setInt(1, entidadId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("No se pudo desactivar la entidad", ex);
        }
    }

    public int crear(Entidad entidad) {
        String sql = "INSERT INTO entidad (nombre, tipo_entidad_id, subtipo_entidad_id, cif, "
                + "direccion, localidad, provincia, activa) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entidad.getNombre());
            ps.setInt(2, entidad.getTipoEntidadId());
            if (entidad.getSubtipoEntidadId() != null) {
                ps.setInt(3, entidad.getSubtipoEntidadId());
            } else {
                ps.setNull(3, java.sql.Types.INTEGER);
            }
            ps.setString(4, entidad.getCif());
            ps.setString(5, entidad.getDireccion());
            ps.setString(6, entidad.getLocalidad());
            ps.setString(7, entidad.getProvincia());
            ps.setInt(8, entidad.isActiva() ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    entidad.setId(id);
                    return id;
                }
            }
            throw new IllegalStateException("No se genero id para la nueva entidad");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo crear la entidad", e);
        }
    }

    /** Ruta (relativa a la carpeta de datos) del logo propio de la entidad, o null si usa el predefinido. */
    public String logo(int entidadId) {
        return com.asociaciones.db.Jdbc.consultar(connection, "SELECT logo FROM entidad WHERE id = ?",
                rs -> rs.getString(1), entidadId).stream().findFirst().orElse(null);
    }

    public void guardarLogo(int entidadId, String ruta) {
        com.asociaciones.db.Jdbc.actualizar(connection, "UPDATE entidad SET logo = ? WHERE id = ?", ruta, entidadId);
    }

    private Entidad mapear(ResultSet rs) throws SQLException {
        Entidad entidad = new Entidad();
        entidad.setId(rs.getInt("id"));
        entidad.setNombre(rs.getString("nombre"));
        entidad.setTipoEntidadId(rs.getInt("tipo_entidad_id"));
        int subtipoId = rs.getInt("subtipo_entidad_id");
        entidad.setSubtipoEntidadId(rs.wasNull() ? null : subtipoId);
        entidad.setCif(rs.getString("cif"));
        entidad.setDireccion(rs.getString("direccion"));
        entidad.setLocalidad(rs.getString("localidad"));
        entidad.setProvincia(rs.getString("provincia"));
        entidad.setActiva(rs.getInt("activa") == 1);
        return entidad;
    }
}
