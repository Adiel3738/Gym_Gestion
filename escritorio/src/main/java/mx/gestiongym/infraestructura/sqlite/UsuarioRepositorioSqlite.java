package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import mx.gestiongym.aplicacion.Credencial;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.UsuarioRepositorio;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;

public class UsuarioRepositorioSqlite implements UsuarioRepositorio {

    private static final String COLUMNAS = "id_usuario, nombre, acceso, rol, activo, version";

    // Un bloqueo más lejano que la pausa normal indica que se atrasó el reloj, así que no cuenta.
    private static final String SIN_BLOQUEO =
            " (bloqueado_hasta_utc IS NULL OR bloqueado_hasta_utc <= ? OR bloqueado_hasta_utc > ?)";

    private final BaseDatos base;

    public UsuarioRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public boolean hayUsuarios(String idNegocio) {
        return !listar(idNegocio).isEmpty();
    }

    @Override
    public List<Usuario> listar(String idNegocio) {
        return consultar("WHERE id_negocio = ? ORDER BY activo DESC, nombre COLLATE NOCASE", idNegocio);
    }

    @Override
    public Optional<Usuario> buscar(String idNegocio, String idUsuario) {
        return consultar("WHERE id_negocio = ? AND id_usuario = ?", idNegocio, idUsuario).stream().findFirst();
    }

    private List<Usuario> consultar(String condicion, String... valores) {
        try (var c = base.conectar();
             var s = c.prepareStatement("SELECT " + COLUMNAS + " FROM usuarios " + condicion)) {
            for (int i = 0; i < valores.length; i++) {
                s.setString(i + 1, valores[i]);
            }
            try (var r = s.executeQuery()) {
                List<Usuario> usuarios = new ArrayList<>();
                while (r.next()) {
                    usuarios.add(leer(r));
                }
                return usuarios;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Optional<Credencial> credencial(String idNegocio, String acceso) {
        try (var c = base.conectar(); var s = c.prepareStatement("SELECT " + COLUMNAS
                + ", hash_contrasena, hash_recuperacion, bloqueado_hasta_utc FROM usuarios"
                + " WHERE id_negocio = ? AND acceso = ?")) {
            s.setString(1, idNegocio);
            s.setString(2, acceso);
            try (var r = s.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                String bloqueo = r.getString("bloqueado_hasta_utc");
                return Optional.of(new Credencial(leer(r), r.getString("hash_contrasena"),
                        r.getString("hash_recuperacion"), bloqueo == null ? null : Instant.parse(bloqueo)));
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public void registrarFallo(String idUsuario, int limite, Supplier<Instant> reloj, Duration pausa) {
        base.enTransaccion(c -> {
            Instant ahora = reloj.get();
            Instant bloquearHasta = ahora.plus(pausa);
            try (var s = c.prepareStatement("""
                    UPDATE usuarios SET
                        bloqueado_hasta_utc = CASE WHEN intentos_fallidos + 1 >= ? THEN ? END,
                        intentos_fallidos = CASE WHEN intentos_fallidos + 1 >= ? THEN 0 ELSE intentos_fallidos + 1 END
                    WHERE id_usuario = ? AND""" + SIN_BLOQUEO)) {
                s.setInt(1, limite);
                s.setString(2, bloquearHasta.toString());
                s.setInt(3, limite);
                s.setString(4, idUsuario);
                s.setString(5, ahora.toString());
                s.setString(6, bloquearHasta.toString());
                return s.executeUpdate();
            }
        });
    }

    @Override
    public boolean limpiarFallos(String idUsuario, Supplier<Instant> reloj, Duration pausa) {
        return base.enTransaccion(c -> {
            Instant ahora = reloj.get();
            try (var s = c.prepareStatement("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta_utc = NULL "
                    + "WHERE id_usuario = ? AND" + SIN_BLOQUEO)) {
                s.setString(1, idUsuario);
                s.setString(2, ahora.toString());
                s.setString(3, ahora.plus(pausa).toString());
                return s.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean crearPrimero(String idNegocio, Usuario nuevo, String hash, String hashRecuperacion,
                                Movimiento movimiento) {
        return insertar(idNegocio, nuevo, hash, hashRecuperacion, movimiento,
                "NOT EXISTS (SELECT 1 FROM usuarios WHERE id_negocio = ?)", idNegocio);
    }

    @Override
    public boolean crear(String idNegocio, Usuario nuevo, String hash, Movimiento movimiento) {
        return insertar(idNegocio, nuevo, hash, null, movimiento,
                "NOT EXISTS (SELECT 1 FROM usuarios WHERE id_negocio = ? AND acceso = ?)", idNegocio, nuevo.acceso());
    }

    private boolean insertar(String idNegocio, Usuario u, String hash, String hashRecuperacion, Movimiento movimiento,
                             String condicion, String... valores) {
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("""
                    INSERT INTO usuarios (id_usuario, id_negocio, nombre, acceso, rol, hash_contrasena,
                                          hash_recuperacion, creado_utc)
                    SELECT ?, ?, ?, ?, ?, ?, ?, ? WHERE\s""" + condicion)) {
                s.setString(1, u.id());
                s.setString(2, idNegocio);
                s.setString(3, u.nombre());
                s.setString(4, u.acceso());
                s.setString(5, u.rol().name());
                s.setString(6, hash);
                s.setString(7, hashRecuperacion);
                s.setString(8, Instant.now().toString());
                for (int i = 0; i < valores.length; i++) {
                    s.setString(9 + i, valores[i]);
                }
                return anotarSiCambio(c, s.executeUpdate(), idNegocio, u.id(), movimiento);
            }
        });
    }

    @Override
    public boolean actualizar(String idNegocio, Usuario leido, String nombre, Rol rol, boolean activo,
                              Movimiento movimiento) {
        return base.enTransaccion(c -> {
            // La última condición impide dejar al gimnasio sin un administrador que pueda recuperar su acceso.
            try (var s = c.prepareStatement("""
                    UPDATE usuarios SET nombre = ?, rol = ?, activo = ?, version = version + 1
                    WHERE id_usuario = ? AND id_negocio = ? AND version = ?
                      AND (? OR rol <> 'ADMINISTRADOR' OR activo = 0
                           OR EXISTS (SELECT 1 FROM usuarios o WHERE o.id_negocio = ? AND o.id_usuario <> ?
                                        AND o.rol = 'ADMINISTRADOR' AND o.activo = 1
                                        AND o.hash_recuperacion IS NOT NULL))
                    """)) {
                s.setString(1, nombre);
                s.setString(2, rol.name());
                s.setInt(3, activo ? 1 : 0);
                s.setString(4, leido.id());
                s.setString(5, idNegocio);
                s.setInt(6, leido.version());
                s.setBoolean(7, activo && rol == Rol.ADMINISTRADOR);
                s.setString(8, idNegocio);
                s.setString(9, leido.id());
                return anotarSiCambio(c, s.executeUpdate(), idNegocio, leido.id(), movimiento);
            }
        });
    }

    @Override
    public boolean cambiarContrasena(String idNegocio, Usuario leido, String hash, String hashRecuperacion,
                                     Movimiento movimiento) {
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("""
                    UPDATE usuarios SET hash_contrasena = COALESCE(?, hash_contrasena),
                                        hash_recuperacion = COALESCE(?, hash_recuperacion),
                                        intentos_fallidos = 0, bloqueado_hasta_utc = NULL, version = version + 1
                    WHERE id_usuario = ? AND id_negocio = ? AND version = ?
                    """)) {
                s.setString(1, hash);
                s.setString(2, hashRecuperacion);
                s.setString(3, leido.id());
                s.setString(4, idNegocio);
                s.setInt(5, leido.version());
                return anotarSiCambio(c, s.executeUpdate(), idNegocio, leido.id(), movimiento);
            }
        });
    }

    private static boolean anotarSiCambio(Connection c, int filas, String idNegocio, String idRegistro,
                                          Movimiento movimiento) throws SQLException {
        if (filas == 0) {
            return false;
        }
        BitacoraRepositorioSqlite.anotar(c, idNegocio, idRegistro, movimiento);
        return true;
    }

    private static Usuario leer(ResultSet r) throws SQLException {
        return new Usuario(r.getString("id_usuario"), r.getString("nombre"), r.getString("acceso"),
                Rol.valueOf(r.getString("rol")), r.getInt("activo") == 1, r.getInt("version"));
    }
}
