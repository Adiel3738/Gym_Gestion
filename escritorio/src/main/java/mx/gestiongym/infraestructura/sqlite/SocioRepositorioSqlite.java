package mx.gestiongym.infraestructura.sqlite;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.ResumenSocios;
import mx.gestiongym.aplicacion.ReporteAltas;
import mx.gestiongym.aplicacion.SocioRepositorio;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;

public class SocioRepositorioSqlite implements SocioRepositorio {

    private static final String COLUMNAS =
            "id_socio, numero, nombre, telefono, correo, observaciones, activo, creado_utc, version";

    private final BaseDatos base;

    public SocioRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Socio crear(String idNegocio, DatosSocio d, Movimiento movimiento) {
        // El número se calcula dentro del mismo INSERT para que dos altas no lo repitan.
        String sql = """
                INSERT INTO socios (id_socio, id_negocio, numero, nombre, telefono, correo, observaciones,
                                    creado_utc, nombre_busqueda, telefono_busqueda)
                SELECT ?, ?, COALESCE(MAX(numero), 0) + 1, ?, ?, ?, ?, ?, ?, ?
                FROM socios WHERE id_negocio = ?
                """;
        String id = UUID.randomUUID().toString();
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement(sql)) {
                s.setString(1, id);
                s.setString(2, idNegocio);
                s.setString(3, d.nombre());
                s.setString(4, d.telefono());
                s.setString(5, d.correo());
                s.setString(6, d.observaciones());
                s.setString(7, Instant.now().toString());
                s.setString(8, normalizar(d.nombre()));
                s.setString(9, soloDigitos(d.telefono()));
                s.setString(10, idNegocio);
                s.executeUpdate();
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, id, movimiento);
            try (var s = c.prepareStatement("SELECT " + COLUMNAS + " FROM socios WHERE id_socio = ?")) {
                s.setString(1, id);
                try (var r = s.executeQuery()) {
                    r.next();
                    return leer(r);
                }
            }
        });
    }

    @Override
    public boolean actualizar(String idNegocio, Socio leido, DatosSocio d, Movimiento movimiento) {
        String sql = """
                UPDATE socios SET nombre = ?, telefono = ?, correo = ?, observaciones = ?,
                                  nombre_busqueda = ?, telefono_busqueda = ?, version = version + 1
                WHERE id_socio = ? AND id_negocio = ? AND version = ?
                """;
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement(sql)) {
                s.setString(1, d.nombre());
                s.setString(2, d.telefono());
                s.setString(3, d.correo());
                s.setString(4, d.observaciones());
                s.setString(5, normalizar(d.nombre()));
                s.setString(6, soloDigitos(d.telefono()));
                s.setString(7, leido.id());
                s.setString(8, idNegocio);
                s.setInt(9, leido.version());
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, leido.id(), movimiento);
            return true;
        });
    }

    @Override
    public boolean cambiarEstado(String idNegocio, Socio leido, boolean activo, Movimiento movimiento) {
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("UPDATE socios SET activo = ?, version = version + 1 "
                    + "WHERE id_socio = ? AND id_negocio = ? AND version = ?")) {
                s.setInt(1, activo ? 1 : 0);
                s.setString(2, leido.id());
                s.setString(3, idNegocio);
                s.setInt(4, leido.version());
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, leido.id(), movimiento);
            return true;
        });
    }

    @Override
    public List<Socio> buscar(String idNegocio, String texto, boolean incluirInactivos, int limite) {
        String digitos = texto.matches("[\\d\\s()+-]+") ? soloDigitos(texto) : "";
        String sql = "SELECT " + COLUMNAS + " " + """
                FROM socios
                WHERE id_negocio = ? AND (activo = 1 OR ?)
                  AND (instr(nombre_busqueda, ?) > 0
                       OR (? <> '' AND (CAST(numero AS TEXT) = ? OR instr(telefono_busqueda, ?) > 0)))
                ORDER BY nombre_busqueda, numero LIMIT ?
                """;
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            s.setString(1, idNegocio);
            s.setBoolean(2, incluirInactivos);
            s.setString(3, normalizar(texto));
            s.setString(4, digitos);
            s.setString(5, digitos);
            s.setString(6, digitos);
            s.setInt(7, limite);
            try (var r = s.executeQuery()) {
                List<Socio> socios = new ArrayList<>();
                while (r.next()) {
                    socios.add(leer(r));
                }
                return socios;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public ResumenSocios resumen(String idNegocio, Instant altasDesde, int limiteRecientes) {
        String conteo = """
                SELECT COALESCE(SUM(activo), 0), COALESCE(SUM(creado_utc >= ?), 0)
                FROM socios WHERE id_negocio = ?
                """;
        String ultimos = "SELECT " + COLUMNAS
                + " FROM socios WHERE id_negocio = ? ORDER BY creado_utc DESC, numero DESC LIMIT ?";
        try (var c = base.conectar(); var s = c.prepareStatement(conteo); var u = c.prepareStatement(ultimos)) {
            // Sin la Z final, el texto también incluye fracciones del primer segundo.
            s.setString(1, altasDesde.toString().replace("Z", ""));
            s.setString(2, idNegocio);
            u.setString(1, idNegocio);
            u.setInt(2, limiteRecientes);
            try (var r = s.executeQuery(); var f = u.executeQuery()) {
                List<Socio> recientes = new ArrayList<>();
                while (f.next()) {
                    recientes.add(leer(f));
                }
                r.next();
                return new ResumenSocios(r.getInt(1), r.getInt(2), recientes);
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public ReporteAltas reporteAltas(String idNegocio, Instant desde, Instant hastaExclusivo) {
        String sql = """
                SELECT COUNT(*), COALESCE(SUM(activo), 0) FROM socios
                WHERE id_negocio = ? AND creado_utc >= ? AND creado_utc < ?
                """;
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            s.setString(1, idNegocio);
            // Los límites a medianoche incluyen las fracciones del primer segundo de cada día.
            s.setString(2, desde.toString().replace("Z", ""));
            s.setString(3, hastaExclusivo.toString().replace("Z", ""));
            try (var r = s.executeQuery()) {
                r.next();
                return new ReporteAltas(r.getInt(1), r.getInt(2));
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    private static Socio leer(ResultSet r) throws SQLException {
        return new Socio(r.getString("id_socio"), r.getInt("numero"), r.getString("nombre"),
                r.getString("telefono"), r.getString("correo"), r.getString("observaciones"),
                r.getInt("activo") == 1, Instant.parse(r.getString("creado_utc")), r.getInt("version"));
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    private static String soloDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }
}
