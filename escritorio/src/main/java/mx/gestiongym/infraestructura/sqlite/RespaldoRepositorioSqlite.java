package mx.gestiongym.infraestructura.sqlite;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mx.gestiongym.aplicacion.ConexionWeb;
import mx.gestiongym.aplicacion.ContenidoRespaldo;
import mx.gestiongym.aplicacion.CopiaExterna;
import mx.gestiongym.aplicacion.CopiaLocal;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.LoteWeb;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.RespaldoRepositorio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.ValidacionException;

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
    public Optional<CopiaExterna> copiaExterna(String idNegocio) {
        return leer("SELECT carpeta, ultima_utc FROM copia_externa WHERE id_negocio = ?",
                r -> new CopiaExterna(Path.of(r.getString(1)),
                        r.getString(2) == null ? null : Instant.parse(r.getString(2))), idNegocio);
    }

    @Override
    public void guardarCarpeta(String idNegocio, Path carpeta, Movimiento movimiento) {
        if (carpeta != null) {
            comprobarCarpeta(carpeta);
        }
        base.enTransaccion(c -> {
            ejecutar(c, "DELETE FROM copia_externa WHERE id_negocio = ?", idNegocio);
            if (carpeta != null) {
                ejecutar(c, "INSERT INTO copia_externa (id_negocio, carpeta) VALUES (?, ?)", idNegocio,
                        carpeta.toAbsolutePath().toString());
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, idNegocio, movimiento);
            return null;
        });
    }

    private void comprobarCarpeta(Path carpeta) {
        if (base.contiene(carpeta)) {
            throw new ValidacionException("Esa es la carpeta del programa. Elige una USB o la carpeta de Google Drive.");
        }
        try {
            Files.delete(Files.createTempFile(carpeta, "prueba-", ".tmp"));
        } catch (IOException e) {
            throw new ValidacionException("No se puede guardar en esa carpeta. Elige otra.");
        }
    }

    @Override
    public void copiarFuera(Negocio negocio, Path carpeta, LocalDate dia, int conservar, Instant ahora) {
        // Con su propia carpeta, dos gimnasios pueden usar el mismo Drive sin mezclarse.
        String nombre = negocio.nombre().replaceAll("[^\\p{L}\\p{N} _-]", "").strip();
        String propia = "Respaldos " + nombre + " " + negocio.id().substring(0, 8);
        try {
            base.copiarFuera(carpeta.resolve(propia), dia, conservar);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        base.enTransaccion(c -> ejecutar(c, "UPDATE copia_externa SET ultima_utc = ? WHERE id_negocio = ? "
                + "AND carpeta = ?", ahora.toString(), negocio.id(), carpeta.toString()));
    }

    private static int ejecutar(Connection c, String sql, Object... valores) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                s.setObject(i + 1, valores[i]);
            }
            return s.executeUpdate();
        }
    }

    @Override
    public List<CopiaLocal> copias() {
        try {
            List<CopiaLocal> copias = new ArrayList<>();
            for (Path archivo : base.copias()) {
                copias.add(new CopiaLocal(archivo, Files.getLastModifiedTime(archivo).toInstant()));
            }
            copias.sort(Comparator.comparing(CopiaLocal::fecha).reversed());
            return copias;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public ContenidoRespaldo revisar(Path respaldo) {
        try {
            return base.abrirRespaldo(respaldo, c -> {
                try (var s = c.createStatement(); var r = s.executeQuery("""
                        SELECT nombre, (SELECT COUNT(*) FROM socios WHERE eliminado_utc IS NULL),
                               NULLIF(MAX(COALESCE((SELECT MAX(fecha_utc) FROM auditoria), ''),
                                          COALESCE((SELECT MAX(registrada_utc) FROM visitas), '')), '')
                        FROM negocios
                        """)) {
                    r.next();
                    return new ContenidoRespaldo(r.getString(1), r.getInt(2),
                            r.getString(3) == null ? null : Instant.parse(r.getString(3)));
                }
            });
        } catch (IOException | SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void restaurar(Path respaldo, Movimiento movimiento) {
        try {
            base.restaurar(respaldo, c -> {
                String idNegocio = texto(c, "SELECT id_negocio FROM negocios");
                conservarAjustes(c, idNegocio);
                // Todo se vuelve a subir. La cuenta sigue desde la actual: así, una subida que ya estaba en camino no
                // puede confirmar por error estos registros.
                long secuencia = ultimoCambio();
                ejecutar(c, "DELETE FROM cola_web");
                ejecutar(c, "UPDATE sqlite_sequence SET seq = MAX(seq, ?) WHERE name = 'cola_web'", secuencia);
                encolarTodo(c, idNegocio);
                String nombre = movimiento == null ? null : texto(c,
                        "SELECT nombre FROM usuarios WHERE id_usuario = ?", movimiento.idUsuario());
                if (nombre != null) { // Quien restaura puede no existir en un respaldo anterior a su cuenta.
                    BitacoraRepositorioSqlite.anotar(c, idNegocio, idNegocio, movimiento, nombre);
                }
                return null;
            });
        } catch (IOException | SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** La carpeta externa y el servidor son de este equipo, no del momento en que se hizo la copia. */
    private void conservarAjustes(Connection c, String idNegocio) throws SQLException {
        ejecutar(c, "DELETE FROM copia_externa");
        var externa = copiaExterna(idNegocio);
        if (externa.isPresent()) {
            Instant ultima = externa.get().ultima();
            ejecutar(c, "INSERT INTO copia_externa (id_negocio, carpeta, ultima_utc) VALUES (?, ?, ?)", idNegocio,
                    externa.get().carpeta().toString(), ultima == null ? null : ultima.toString());
        }
        var conexion = conexion(idNegocio);
        if (conexion.isPresent()) {
            ejecutar(c, "INSERT OR REPLACE INTO conexion_web (id_negocio, direccion, clave, ultima_subida_utc) "
                    + "VALUES (?, ?, ?, ?)", idNegocio, conexion.get().direccion(), conexion.get().clave(),
                    ultimaSubida(idNegocio).map(Instant::toString).orElse(null));
        }
    }

    private static String texto(Connection c, String sql, Object... valores) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                s.setObject(i + 1, valores[i]);
            }
            try (var r = s.executeQuery()) {
                return r.next() ? r.getString(1) : null;
            }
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
                encolarTodo(c, idNegocio); // El servidor nuevo no tiene lo que ya se había subido al anterior.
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

    private static void encolarTodo(Connection c, String idNegocio) throws SQLException {
        for (String tabla : TABLAS) {
            try (var s = c.prepareStatement("INSERT INTO cola_web (id_negocio, tabla, id_registro, datos) "
                    + "SELECT id_negocio, ?, id_registro, datos FROM web_" + tabla + " WHERE id_negocio = ?")) {
                s.setString(1, tabla);
                s.setString(2, idNegocio);
                s.executeUpdate();
            }
        }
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
