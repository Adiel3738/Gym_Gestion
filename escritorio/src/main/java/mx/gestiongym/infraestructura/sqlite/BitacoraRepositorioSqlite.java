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

public class BitacoraRepositorioSqlite implements BitacoraRepositorio {

    private final BaseDatos base;

    public BitacoraRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public List<Evento> recientes(String idNegocio, int limite) {
        String sql = """
                SELECT a.fecha_utc, u.nombre, a.accion, a.detalle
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

    /** Usa la conexión del cambio para que ambos se guarden o se cancelen juntos. */
    static void anotar(Connection c, String idNegocio, String idRegistro, Movimiento m) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO auditoria (id_evento, id_negocio, id_usuario, accion, id_registro, detalle, fecha_utc)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            s.setString(1, UUID.randomUUID().toString());
            s.setString(2, idNegocio);
            s.setString(3, m.idUsuario());
            s.setString(4, m.accion());
            s.setString(5, idRegistro);
            s.setString(6, m.detalle());
            s.setString(7, Instant.now().toString());
            s.executeUpdate();
        }
    }
}
