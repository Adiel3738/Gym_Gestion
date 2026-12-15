package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.NegocioRepositorio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

public class NegocioRepositorioSqlite implements NegocioRepositorio {

    private static final String CAMPOS = "id_negocio, nombre, telefono, direccion, logo, version_perfil";
    private final BaseDatos base;

    public NegocioRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Optional<Negocio> buscar() {
        try (var c = base.conectar();
             var s = c.prepareStatement("SELECT " + CAMPOS + " FROM negocios ORDER BY creado_utc LIMIT 1");
             var r = s.executeQuery()) {
            return r.next() ? Optional.of(leer(r)) : Optional.empty();
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public void guardar(Negocio negocio) {
        insertar(negocio, false);
    }

    @Override
    public boolean configurarPrimero(Negocio negocio) {
        return insertar(negocio, true);
    }

    private boolean insertar(Negocio negocio, boolean soloPrimero) {
        try (var c = base.conectar();
             var s = c.prepareStatement("""
                     INSERT INTO negocios (id_negocio, nombre, telefono, direccion, logo, creado_utc)
                     SELECT ?, ?, ?, ?, ?, ?
                     WHERE ? = 0 OR NOT EXISTS (SELECT 1 FROM negocios)
                     """)) {
            s.setString(1, negocio.id());
            s.setString(2, negocio.nombre());
            s.setString(3, siTieneTexto(negocio.telefono()));
            s.setString(4, siTieneTexto(negocio.direccion()));
            s.setString(5, negocio.logo());
            s.setString(6, Instant.now().toString());
            s.setBoolean(7, soloPrimero);
            return s.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Negocio perfil(String idNegocio) {
        try (var c = base.conectar()) {
            return buscarPerfil(c, idNegocio);
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Negocio actualizarPerfil(Negocio perfil, Usuario administrador) {
        return base.enTransaccion(c -> {
            Negocio anterior = buscarPerfil(c, perfil.id());
            if (anterior.versionPerfil() != perfil.versionPerfil()) {
                throw new ValidacionException("El gimnasio cambió en otra ventana. Cierra el formulario y vuelve a abrirlo.");
            }
            exigirMismaCuenta(c, perfil.id(), administrador);
            List<Movimiento> cambios = cambios(anterior, perfil, administrador.id());
            if (cambios.isEmpty()) {
                return anterior;
            }
            try (var s = c.prepareStatement("""
                    UPDATE negocios SET nombre = ?, telefono = ?, direccion = ?, logo = ?,
                                        version_perfil = version_perfil + 1
                    WHERE id_negocio = ?
                    """)) {
                s.setString(1, perfil.nombre());
                s.setString(2, siTieneTexto(perfil.telefono()));
                s.setString(3, siTieneTexto(perfil.direccion()));
                s.setString(4, perfil.logo());
                s.setString(5, perfil.id());
                s.executeUpdate();
            }
            for (Movimiento cambio : cambios) {
                BitacoraRepositorioSqlite.anotar(c, perfil.id(), perfil.id(), cambio, administrador.nombre());
            }
            return buscarPerfil(c, perfil.id());
        });
    }

    private static Negocio buscarPerfil(Connection c, String id) throws SQLException {
        try (var s = c.prepareStatement("SELECT " + CAMPOS + " FROM negocios WHERE id_negocio = ?")) {
            s.setString(1, id);
            try (var r = s.executeQuery()) {
                if (r.next()) {
                    return leer(r);
                }
                throw new ValidacionException("No se encontró la configuración del gimnasio.");
            }
        }
    }

    private static void exigirMismaCuenta(Connection c, String idNegocio, Usuario usuario) throws SQLException {
        try (var s = c.prepareStatement("""
                SELECT 1 FROM usuarios
                WHERE id_negocio = ? AND id_usuario = ? AND version = ? AND activo = 1
                """)) {
            s.setString(1, idNegocio);
            s.setString(2, usuario.id());
            s.setInt(3, usuario.version());
            try (var r = s.executeQuery()) {
                if (!r.next()) {
                    throw new ValidacionException("La cuenta cambió. Confirma de nuevo tu contraseña.");
                }
            }
        }
    }

    private static List<Movimiento> cambios(Negocio antes, Negocio despues, String actor) {
        List<Movimiento> cambios = new ArrayList<>();
        agregarCambio(cambios, actor, "Nombre del gimnasio cambiado", antes.nombre(), despues.nombre());
        agregarCambio(cambios, actor, "Teléfono del gimnasio cambiado", antes.telefono(), despues.telefono());
        agregarCambio(cambios, actor, "Dirección del gimnasio cambiada", antes.direccion(), despues.direccion());
        if (!Objects.equals(antes.logo(), despues.logo())) {
            String detalle = despues.logo() == null ? "Se quitó el logo del gimnasio."
                    : antes.logo() == null ? "Se agregó el logo del gimnasio." : "Se reemplazó el logo del gimnasio.";
            cambios.add(new Movimiento(actor, Permiso.EDITAR_GIMNASIO, "Logo del gimnasio cambiado", detalle));
        }
        return cambios;
    }

    private static void agregarCambio(List<Movimiento> cambios, String actor, String accion,
                                      String antes, String despues) {
        if (!antes.equals(despues)) {
            cambios.add(new Movimiento(actor, Permiso.EDITAR_GIMNASIO, accion,
                    "«" + antes + "» → «" + despues + "»"));
        }
    }

    private static Negocio leer(ResultSet r) throws SQLException {
        return new Negocio(r.getString(1), r.getString(2), r.getString(3), r.getString(4),
                r.getString(5), r.getInt(6));
    }

    private static String siTieneTexto(String texto) {
        return texto.isEmpty() ? null : texto;
    }
}
