package mx.gestiongym.infraestructura.sqlite;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Reporte.Parte;
import mx.gestiongym.aplicacion.ReporteRepositorio;
import mx.gestiongym.dominio.FormaPago;

public class ReporteRepositorioSqlite implements ReporteRepositorio {

    private static final String COBRADO = " FROM pagos p JOIN usuarios u ON u.id_usuario = p.id_usuario "
            + "WHERE p.id_negocio = ? AND p.cancelado_utc IS NULL AND p.cobrado_utc >= ? AND p.cobrado_utc < ?";

    private final BaseDatos base;

    public ReporteRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @FunctionalInterface
    private interface Lectura<T> {
        T leer(ResultSet r) throws SQLException;
    }

    private <T> List<T> consultar(String sql, Lectura<T> lectura, Object... valores) {
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                s.setObject(i + 1, valores[i]);
            }
            try (var r = s.executeQuery()) {
                List<T> filas = new ArrayList<>();
                while (r.next()) {
                    filas.add(lectura.leer(r));
                }
                return filas;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    /** Sin la Z final, los límites también ordenan bien las fracciones de su primer segundo. */
    private static String limite(Instant momento) {
        return momento.toString().replace("Z", "");
    }

    @Override
    public List<Parte> ingresos(String idNegocio, Agrupacion agrupacion, Instant desde, Instant hasta) {
        // Se agrupa por cuenta y no por nombre: dos empleados pueden llamarse igual.
        String grupo = switch (agrupacion) {
            case CONCEPTO -> "p.concepto";
            case FORMA -> "p.forma";
            case EMPLEADO -> "p.id_usuario";
        };
        String nombre = agrupacion == Agrupacion.EMPLEADO ? "u.nombre" : grupo;
        return consultar("SELECT " + nombre + ", SUM(p.total_centavos) AS total" + COBRADO + " GROUP BY " + grupo
                        + " ORDER BY total DESC, 1",
                r -> new Parte(agrupacion == Agrupacion.FORMA ? FormaPago.valueOf(r.getString(1)).toString()
                        : r.getString(1), r.getLong(2)), idNegocio, limite(desde), limite(hasta));
    }

    @Override
    public int cobros(String idNegocio, Instant desde, Instant hasta) {
        return consultar("SELECT COUNT(*)" + COBRADO, r -> r.getInt(1), idNegocio, limite(desde), limite(hasta))
                .getFirst();
    }

    @Override
    public List<Hora> visitas(String idNegocio, LocalDate desde, LocalDate hasta) {
        // Los primeros 13 caracteres son la fecha y la hora: AAAA-MM-DDTHH.
        return consultar("SELECT substr(v.registrada_utc, 1, 13) AS hora, v.id_socio IS NULL AS suelta, COUNT(*) "
                        + "FROM visitas v" + VisitaRepositorioSqlite.VALIDAS
                        + "AND v.dia BETWEEN ? AND ? GROUP BY hora, suelta",
                r -> new Hora(Instant.parse(r.getString(1) + ":00:00Z"), r.getBoolean(2), r.getInt(3)),
                idNegocio, desde.toString(), hasta.toString());
    }

    @Override
    public List<Parte> masConstantes(String idNegocio, LocalDate desde, LocalDate hasta, int limite) {
        return consultar("SELECT s.nombre, t.total FROM (SELECT id_socio, COUNT(*) AS total FROM visitas "
                        + "WHERE id_negocio = ? AND dia BETWEEN ? AND ? AND id_socio IS NOT NULL "
                        + "AND anulada_utc IS NULL GROUP BY id_socio) t "
                        + "JOIN socios s ON s.id_socio = t.id_socio AND s.eliminado_utc IS NULL ORDER BY t.total DESC, s.nombre LIMIT ?",
                r -> new Parte(r.getString(1), r.getLong(2)), idNegocio, desde.toString(), hasta.toString(), limite);
    }
}
