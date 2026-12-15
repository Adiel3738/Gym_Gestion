package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mx.gestiongym.aplicacion.BitacoraRepositorio;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Evento;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.Rol;

public class BitacoraRepositorioSqlite implements BitacoraRepositorio {

    private final BaseDatos base;

    public BitacoraRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public List<Evento> recientes(String idNegocio, int limite) {
        String sql = """
                SELECT a.fecha_utc, COALESCE(a.nombre_usuario, u.nombre), a.accion, a.detalle
                FROM auditoria a JOIN usuarios u ON u.id_usuario = a.id_usuario
                WHERE a.id_negocio = ? ORDER BY a.fecha_utc DESC, a.rowid DESC LIMIT ?
                """;
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            s.setString(1, idNegocio);
            s.setInt(2, limite);
            try (var r = s.executeQuery()) {
                List<Evento> eventos = new ArrayList<>();
                while (r.next()) {
                    eventos.add(new Evento(Instant.parse(r.getString(1)), r.getString(2), r.getString(3),
                            r.getString(4)));
                }
                return eventos;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    /**
     * Usa la conexión del cambio para que ambos se guarden o se cancelen juntos. Vuelve a revisar el permiso
     * porque pudo retirarse después de la primera comprobación; aquí nadie más puede escribir en la base.
     */
    static void anotar(Connection c, String idNegocio, String idRegistro, Movimiento m) throws SQLException {
        anotar(c, idNegocio, idRegistro, m, null);
    }

    static void anotar(Connection c, String idNegocio, String idRegistro, Movimiento m, String nombreUsuario)
            throws SQLException {
        if (m.permiso() != null) {
            exigirPermiso(c, idNegocio, m);
        }
        try (var s = c.prepareStatement("""
                INSERT INTO auditoria (id_evento, id_negocio, id_usuario, accion, id_registro, detalle, fecha_utc,
                                       nombre_usuario)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            s.setString(1, UUID.randomUUID().toString());
            s.setString(2, idNegocio);
            s.setString(3, m.idUsuario());
            s.setString(4, m.accion());
            s.setString(5, idRegistro);
            s.setString(6, m.detalle());
            s.setString(7, Instant.now().toString());
            s.setString(8, nombreUsuario);
            s.executeUpdate();
        }
    }

    static void exigirPermiso(Connection c, String idNegocio, Movimiento m) throws SQLException {
        try (var s = c.prepareStatement(
                "SELECT rol FROM usuarios WHERE id_usuario = ? AND id_negocio = ? AND activo = 1")) {
            s.setString(1, m.idUsuario());
            s.setString(2, idNegocio);
            try (var r = s.executeQuery()) {
                if (!r.next() || !Rol.valueOf(r.getString(1)).puede(m.permiso())) {
                    throw new AccesoDenegadoException("Tus permisos cambiaron y no se guardó nada.");
                }
            }
        }
    }
}
