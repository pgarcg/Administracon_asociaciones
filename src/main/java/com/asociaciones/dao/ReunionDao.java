package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Reunion;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Acceso a la tabla {@code reunion}. */
public class ReunionDao {

    private final Connection connection;

    public ReunionDao(Connection connection) {
        this.connection = connection;
    }

    public List<Reunion> listar(int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT id, entidad_id, fecha, hora, lugar, titulo, orden_dia, acta, realizada FROM reunion "
                        + "WHERE entidad_id = ? ORDER BY fecha DESC, hora DESC, id DESC",
                ReunionDao::mapear, entidadId);
    }

    public void crear(Reunion r) {
        Jdbc.actualizar(connection,
                "INSERT INTO reunion (entidad_id, fecha, hora, lugar, titulo, orden_dia, acta, realizada) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                r.entidadId(), r.fecha(), r.hora(), r.lugar(), r.titulo(), r.ordenDia(), r.acta(), r.realizada() ? 1 : 0);
    }

    public void actualizar(Reunion r) {
        Jdbc.actualizar(connection,
                "UPDATE reunion SET fecha = ?, hora = ?, lugar = ?, titulo = ?, orden_dia = ?, acta = ?, realizada = ? "
                        + "WHERE id = ?",
                r.fecha(), r.hora(), r.lugar(), r.titulo(), r.ordenDia(), r.acta(), r.realizada() ? 1 : 0, r.id());
    }

    public void eliminar(int id) {
        Jdbc.actualizar(connection, "DELETE FROM reunion WHERE id = ?", id);
    }

    private static Reunion mapear(ResultSet rs) throws SQLException {
        return new Reunion(rs.getInt("id"), rs.getInt("entidad_id"), rs.getString("fecha"), rs.getString("hora"),
                rs.getString("lugar"), rs.getString("titulo"), rs.getString("orden_dia"), rs.getString("acta"),
                rs.getInt("realizada") == 1);
    }
}
