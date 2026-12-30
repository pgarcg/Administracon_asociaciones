package com.asociaciones.dao;

import com.asociaciones.db.Jdbc;
import com.asociaciones.model.Rol;
import com.asociaciones.model.Usuario;
import com.asociaciones.util.PasswordUtil;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Acceso a {@code usuario} y {@code usuario_entidad} (accesos y roles). */
public class UsuarioDao {

    private final Connection connection;

    public UsuarioDao(Connection connection) {
        this.connection = connection;
    }

    public boolean existeAlguno() {
        return Jdbc.escalar(connection, "SELECT COUNT(*) FROM usuario") > 0;
    }

    public boolean existeNombre(String nombreUsuario) {
        return Jdbc.escalar(connection, "SELECT COUNT(*) FROM usuario WHERE nombre_usuario = ? COLLATE NOCASE",
                nombreUsuario) > 0;
    }

    public int crear(String nombreUsuario, String nombreCompleto, String email, char[] password) {
        return Jdbc.actualizar(connection,
                "INSERT INTO usuario (nombre_usuario, nombre_completo, email, password_hash) VALUES (?, ?, ?, ?)",
                nombreUsuario, nombreCompleto, email, PasswordUtil.hash(password));
    }

    public void cambiarPassword(int usuarioId, char[] password) {
        Jdbc.actualizar(connection, "UPDATE usuario SET password_hash = ? WHERE id = ?",
                PasswordUtil.hash(password), usuarioId);
    }

    /**
     * La contraseña da acceso a todas las entidades del usuario, asi que solo puede restablecerla
     * quien sea ADMIN en todas ellas (o el propio usuario).
     */
    public boolean puedeRestablecerPassword(int actorId, int usuarioId) {
        return actorId == usuarioId
                || entidadesDe(usuarioId).stream().allMatch(e -> rol(actorId, e).orElse(null) == Rol.ADMIN);
    }

    /** Devuelve el usuario si el nombre y la contraseña son correctos. */
    public Optional<Usuario> autenticar(String nombreUsuario, char[] password) {
        List<Object[]> filas = Jdbc.consultar(connection,
                "SELECT id, nombre_usuario, nombre_completo, email, password_hash FROM usuario "
                        + "WHERE nombre_usuario = ? COLLATE NOCASE",
                rs -> new Object[]{mapear(rs), rs.getString("password_hash")}, nombreUsuario);
        if (filas.isEmpty() || !PasswordUtil.verificar(password, (String) filas.get(0)[1])) {
            return Optional.empty();
        }
        return Optional.of((Usuario) filas.get(0)[0]);
    }

    public Optional<Usuario> buscarPorNombre(String nombreUsuario) {
        return Jdbc.consultar(connection,
                "SELECT id, nombre_usuario, nombre_completo, email FROM usuario WHERE nombre_usuario = ? COLLATE NOCASE",
                UsuarioDao::mapear, nombreUsuario).stream().findFirst();
    }

    public List<Usuario> listarPorEntidad(int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT u.id, u.nombre_usuario, u.nombre_completo, u.email FROM usuario u "
                        + "JOIN usuario_entidad ue ON ue.usuario_id = u.id WHERE ue.entidad_id = ? "
                        + "ORDER BY u.nombre_usuario COLLATE NOCASE",
                UsuarioDao::mapear, entidadId);
    }

    public Optional<Rol> rol(int usuarioId, int entidadId) {
        return Jdbc.consultar(connection,
                "SELECT rol FROM usuario_entidad WHERE usuario_id = ? AND entidad_id = ?",
                rs -> Rol.valueOf(rs.getString(1)), usuarioId, entidadId).stream().findFirst();
    }

    /**
     * Vincula (o cambia el rol de) un usuario con una entidad.
     *
     * @throws IllegalStateException si el cambio dejaria la entidad sin ningun ADMIN.
     */
    public void asignar(int usuarioId, int entidadId, Rol rol) {
        if (rol != Rol.ADMIN && rol(usuarioId, entidadId).orElse(null) == Rol.ADMIN
                && Jdbc.escalar(connection, "SELECT COUNT(*) FROM usuario_entidad WHERE entidad_id = ? AND rol = 'ADMIN'",
                entidadId) <= 1) {
            throw new IllegalStateException("Debe quedar al menos un ADMIN en la entidad.");
        }
        Jdbc.actualizar(connection,
                "INSERT INTO usuario_entidad (usuario_id, entidad_id, rol) VALUES (?, ?, ?) "
                        + "ON CONFLICT(usuario_id, entidad_id) DO UPDATE SET rol = excluded.rol",
                usuarioId, entidadId, rol.name());
    }

    public void desvincular(int usuarioId, int entidadId) {
        Jdbc.actualizar(connection, "DELETE FROM usuario_entidad WHERE usuario_id = ? AND entidad_id = ?",
                usuarioId, entidadId);
    }

    /** True si es ADMIN de alguna entidad, activa o no: requisito para dar de alta otra. */
    public boolean esAdminDeAlguna(int usuarioId) {
        return Jdbc.escalar(connection, "SELECT COUNT(*) FROM usuario_entidad WHERE usuario_id = ? AND rol = 'ADMIN'",
                usuarioId) > 0;
    }

    /** Entidades activas a las que tiene acceso el usuario. */
    public List<Integer> entidadesDe(int usuarioId) {
        return Jdbc.consultar(connection,
                "SELECT ue.entidad_id FROM usuario_entidad ue JOIN entidad e ON e.id = ue.entidad_id "
                        + "WHERE ue.usuario_id = ? AND e.activa = 1", rs -> rs.getInt(1), usuarioId);
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(rs.getInt("id"), rs.getString("nombre_usuario"),
                rs.getString("nombre_completo"), rs.getString("email"));
    }
}
