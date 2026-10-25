package com.asociaciones.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Utilidades minimas para no repetir el codigo JDBC en cada DAO. */
public final class Jdbc {

    @FunctionalInterface
    public interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    private Jdbc() {
    }

    public static <T> List<T> consultar(Connection conn, String sql, Mapeador<T> mapeador, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            asignar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(mapeador.mapear(rs));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error de consulta: " + e.getMessage(), e);
        }
    }

    /** Ejecuta INSERT/UPDATE/DELETE. Devuelve el id generado en un INSERT, o 0 si no aplica. */
    public static int actualizar(Connection conn, String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignar(ps, params);
            ps.executeUpdate();
            if (sql.stripLeading().regionMatches(true, 0, "INSERT", 0, 6)) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getInt(1) : 0;
                }
            }
            return 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Error de escritura: " + e.getMessage(), e);
        }
    }

    public static double escalar(Connection conn, String sql, Object... params) {
        List<Double> r = consultar(conn, sql, rs -> rs.getDouble(1), params);
        return r.isEmpty() ? 0 : r.get(0);
    }

    private static void asignar(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }
}
