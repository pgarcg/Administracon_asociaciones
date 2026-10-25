package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Socio;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Acceso a la tabla {@code socio}. */
public class SocioDao {

    private static final String COLUMNAS = "id, entidad_id, nombre, dni, telefono, email, fecha_alta, fecha_baja, categoria";

    private final Connection connection;

    public SocioDao(Connection connection) {
        this.connection = connection;
    }

    public List<Socio> listar(int entidadId, boolean incluirBajas) {
        String sql = "SELECT " + COLUMNAS + " FROM socio WHERE entidad_id = ? "
                + (incluirBajas ? "" : "AND fecha_baja IS NULL ") + "ORDER BY nombre COLLATE NOCASE";
        return Jdbc.consultar(connection, sql, SocioDao::mapear, entidadId);
    }

    public int crear(Socio s) {
        return Jdbc.actualizar(connection,
                "INSERT INTO socio (entidad_id, nombre, dni, telefono, email, categoria) VALUES (?, ?, ?, ?, ?, ?)",
                s.entidadId(), s.nombre(), s.dni(), s.telefono(), s.email(), s.categoria());
    }

    public void actualizar(Socio s) {
        Jdbc.actualizar(connection, "UPDATE socio SET nombre = ?, dni = ?, telefono = ?, email = ?, categoria = ? WHERE id = ?",
                s.nombre(), s.dni(), s.telefono(), s.email(), s.categoria(), s.id());
    }

    public void darDeBaja(int socioId) {
        Jdbc.actualizar(connection, "UPDATE socio SET fecha_baja = date('now') WHERE id = ?", socioId);
    }

    public void reactivar(int socioId) {
        Jdbc.actualizar(connection, "UPDATE socio SET fecha_baja = NULL WHERE id = ?", socioId);
    }

    /** Socios activos por categoria (las nulas cuentan como "Sin categoría"). */
    public java.util.Map<String, Integer> contarActivosPorCategoria(int entidadId) {
        java.util.Map<String, Integer> r = new java.util.LinkedHashMap<>();
        Jdbc.consultar(connection,
                "SELECT COALESCE(categoria, 'Sin categoría'), COUNT(*) FROM socio "
                        + "WHERE entidad_id = ? AND fecha_baja IS NULL GROUP BY 1 ORDER BY 1",
                rs -> r.put(rs.getString(1), rs.getInt(2)), entidadId);
        return r;
    }

    private static Socio mapear(ResultSet rs) throws SQLException {
        return new Socio(rs.getInt("id"), rs.getInt("entidad_id"), rs.getString("nombre"),
                rs.getString("dni"), rs.getString("telefono"), rs.getString("email"),
                rs.getString("fecha_alta"), rs.getString("fecha_baja"), rs.getString("categoria"));
    }
}
