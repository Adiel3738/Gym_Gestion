package mx.gestiongym.infraestructura.sqlite;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.gestiongym.aplicacion.ConexionWeb;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.LoteWeb;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.RespaldoRepositorio;

public class RespaldoRepositorioSqlite implements RespaldoRepositorio {

    /** Primero las que otras necesitan. */
    private static final List<String> TABLAS = List.of("negocios", "usuarios", "socios", "planes", "pagos",
            "membresias", "visitas", "auditoria");

    private final BaseDatos base;

    public RespaldoRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @FunctionalInterface
    private interface Lectura<T> {
        T leer(ResultSet r) throws SQLException;
    }

    /** El primer renglón; vacío si no hay o si lo leído es null. */
    private <T> Optional<T> leer(String sql, Lectura<T> lectura, Object... valores) {
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                s.setObject(i + 1, valores[i]);
            }
            try (var r = s.executeQuery()) {
                return r.next() ? Optional.ofNullable(lectura.leer(r)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public long ultimoCambio() {
        // Sigue aumentando aunque la cola se vacíe.
        return leer("SELECT seq FROM sqlite_sequence WHERE name = 'cola_web'", r -> r.getLong(1)).orElse(0L);
    }

    @Override
    public void copiar(LocalDate dia, int conservar) {
        try {
            base.respaldarDia(dia, conservar);
        } catch (IOException | SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Optional<Instant> ultimaCopia() {
        try {
            return base.ultimaCopiaDiaria();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Optional<ConexionWeb> conexion(String idNegocio) {
        return leer("SELECT direccion, clave FROM conexion_web WHERE id_negocio = ?",
                r -> new ConexionWeb(r.getString(1), r.getString(2)), idNegocio);
    }

    @Override
    public void guardarConexion(String idNegocio, ConexionWeb conexion, Movimiento movimiento) {
        base.enTransaccion(c -> {
            if (cambiaDeServidor(c, idNegocio, conexion)) {
                for (String tabla : TABLAS) { // El servidor nuevo no tiene lo que ya se había subido al anterior.
                    try (var s = c.prepareStatement("INSERT INTO cola_web (id_negocio, tabla, id_registro, datos) "
                            + "SELECT id_negocio, ?, id_registro, datos FROM web_" + tabla + " WHERE id_negocio = ?")) {
                        s.setString(1, tabla);
                        s.setString(2, idNegocio);
                        s.executeUpdate();
                    }
                }
            }
            try (var s = c.prepareStatement("""
                    INSERT INTO conexion_web (id_negocio, direccion, clave) VALUES (?, ?, ?)
                    ON CONFLICT (id_negocio) DO UPDATE SET
                        ultima_subida_utc = CASE WHEN direccion = excluded.direccion THEN ultima_subida_utc END,
                        direccion = excluded.direccion, clave = excluded.clave
                    """)) {
                s.setString(1, idNegocio);
                s.setString(2, conexion.direccion());
                s.setString(3, conexion.clave());
                s.executeUpdate();
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, idNegocio, movimiento);
            return null;
        });
    }

    private static boolean cambiaDeServidor(Connection c, String idNegocio, ConexionWeb nueva) throws SQLException {
        try (var s = c.prepareStatement("SELECT 1 FROM conexion_web WHERE id_negocio = ? AND direccion <> ?")) {
            s.setString(1, idNegocio);
            s.setString(2, nueva.direccion());
            try (var r = s.executeQuery()) {
                return r.next();
            }
        }
    }

    @Override
    public Optional<Instant> ultimaSubida(String idNegocio) {
        return leer("SELECT ultima_subida_utc FROM conexion_web WHERE id_negocio = ?", r -> r.getString(1), idNegocio)
                .map(Instant::parse);
    }

    @Override
    public long porSubir(String idNegocio) {
        return leer("SELECT COUNT(*) FROM cola_web WHERE id_negocio = ?", r -> r.getLong(1), idNegocio).orElse(0L);
    }

    @Override
    public Optional<LoteWeb> siguienteLote(String idNegocio, ConexionWeb conexion, int limite) {
        return leer("""
                SELECT MAX(secuencia), json_object('eventos', json_group_array(json_object('id', id_evento,
                       'tabla', tabla, 'registro', id_registro, 'creado', creado_utc, 'datos', json(datos))
                       ORDER BY secuencia))
                FROM (SELECT *, SUM(octet_length(datos)) OVER (ORDER BY secuencia) - octet_length(datos) AS antes
                      FROM (SELECT * FROM cola_web WHERE id_negocio = ? AND EXISTS (
                          SELECT 1 FROM conexion_web c
                          WHERE c.id_negocio = cola_web.id_negocio AND c.direccion = ? AND c.clave = ?
                      ) ORDER BY secuencia LIMIT ?))
                WHERE antes < 2000000 -- Varios cambios de logo juntos no deben pasar el máximo del servidor.
                HAVING COUNT(*) > 0
                """, r -> new LoteWeb(idNegocio, r.getLong(1), r.getString(2)),
                idNegocio, conexion.direccion(), conexion.clave(), limite);
    }

    @Override
    public boolean confirmar(LoteWeb lote, ConexionWeb conexion, Instant ahora) {
        return base.enTransaccion(c -> {
            // Las escrituras se guardan de una en una, así que no puede aparecer después una secuencia menor.
            try (var s = c.prepareStatement("DELETE FROM cola_web WHERE id_negocio = ? AND secuencia <= ?");
                 var u = c.prepareStatement("""
                         UPDATE conexion_web SET ultima_subida_utc = ?
                         WHERE id_negocio = ? AND direccion = ? AND clave = ?
                         """)) {
                u.setString(1, ahora.toString());
                u.setString(2, lote.idNegocio());
                u.setString(3, conexion.direccion());
                u.setString(4, conexion.clave());
                if (u.executeUpdate() == 0) {
                    return false;
                }
                s.setString(1, lote.idNegocio());
                s.setLong(2, lote.hasta());
                s.executeUpdate();
            }
            return true;
        });
    }
}
