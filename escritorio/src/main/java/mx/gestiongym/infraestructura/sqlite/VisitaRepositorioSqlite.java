package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import mx.gestiongym.aplicacion.Cobro;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Entrada;
import mx.gestiongym.aplicacion.Entrada.Resultado;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.Visita;
import mx.gestiongym.aplicacion.VisitaRepositorio;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;

public class VisitaRepositorioSqlite implements VisitaRepositorio {

    /** Al cancelar el cobro de una visita suelta, la visita deja de contar. */
    static final String VALIDAS = " LEFT JOIN pagos p ON p.id_pago = v.id_pago "
            + "WHERE v.id_negocio = ? AND p.cancelado_utc IS NULL ";

    private final BaseDatos base;

    public VisitaRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Entrada registrar(String idNegocio, String digitos, LocalDate hoy, Instant ahora, Instant repetidaDesde,
                             Movimiento m) {
        return base.enTransaccion(c -> {
            // Las visitas ya guardan quién y cuándo; repetirlas en la bitácora taparía los demás cambios.
            BitacoraRepositorioSqlite.exigirPermiso(c, idNegocio, m);
            List<Socio> encontrados = identificar(c, idNegocio, digitos);
            if (encontrados.size() != 1) {
                return new Entrada(encontrados.isEmpty() ? Resultado.NO_ENCONTRADO : Resultado.VARIOS, null);
            }
            Socio socio = encontrados.getFirst();
            if (!socio.pagado(hoy)) {
                return new Entrada(Resultado.NO_PAGADO, socio);
            }
            if (entroCerca(c, socio, repetidaDesde, ahora)) {
                return new Entrada(Resultado.REPETIDA, socio);
            }
            insertar(c, idNegocio, socio.id(), null, null, hoy, ahora, m);
            return new Entrada(Resultado.REGISTRADA, socio);
        });
    }

    /** El número de socio tiene prioridad. Del teléfono se comparan 10 dígitos, para aceptarlo con o sin lada de país. */
    private static List<Socio> identificar(Connection c, String idNegocio, String digitos) throws SQLException {
        List<Socio> porNumero = buscar(c, idNegocio, "CAST(numero AS TEXT) = ?", digitos.replaceFirst("^0+(?=.)", ""));
        if (!porNumero.isEmpty() || digitos.length() < 10) {
            return porNumero;
        }
        return buscar(c, idNegocio, "substr(telefono_busqueda, -10) = ?", digitos.substring(digitos.length() - 10));
    }

    private static List<Socio> buscar(Connection c, String idNegocio, String condicion, String valor)
            throws SQLException {
        try (var s = c.prepareStatement("SELECT " + SocioRepositorioSqlite.COLUMNAS
                + " FROM socios WHERE id_negocio = ? AND activo = 1 AND " + condicion + " LIMIT 2")) {
            s.setString(1, idNegocio);
            s.setString(2, valor);
            try (var r = s.executeQuery()) {
                List<Socio> socios = new ArrayList<>();
                while (r.next()) {
                    socios.add(SocioRepositorioSqlite.leer(r));
                }
                return socios;
            }
        }
    }

    /**
     * Busca otra visita cercana, antes o después: dos ventanas a la vez pueden guardar en distinto orden.
     * Las muy posteriores se ignoran, porque quedan así si el reloj del equipo estuvo adelantado.
     */
    private static boolean entroCerca(Connection c, Socio socio, Instant desde, Instant ahora) throws SQLException {
        Instant hasta = ahora.plus(Duration.between(desde, ahora));
        // El texto acota por segundos completos; la comparación exacta se hace con las fechas.
        try (var s = c.prepareStatement(
                "SELECT registrada_utc FROM visitas WHERE id_socio = ? AND registrada_utc BETWEEN ? AND ?")) {
            s.setString(1, socio.id());
            s.setString(2, desde.truncatedTo(ChronoUnit.SECONDS).toString().replace("Z", ""));
            s.setString(3, hasta.plusSeconds(1).truncatedTo(ChronoUnit.SECONDS).toString());
            try (var r = s.executeQuery()) {
                while (r.next()) {
                    Instant visita = Instant.parse(r.getString(1));
                    if (visita.isAfter(desde) && visita.isBefore(hasta)) {
                        return true;
                    }
                }
                return false;
            }
        }
    }

    private static void insertar(Connection c, String idNegocio, String idSocio, String nombre, String idPago,
                                 LocalDate hoy, Instant ahora, Movimiento m) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO visitas (id_visita, id_negocio, id_socio, nombre, id_pago, id_usuario, dia, registrada_utc)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            s.setString(1, UUID.randomUUID().toString());
            s.setString(2, idNegocio);
            s.setString(3, idSocio);
            s.setString(4, nombre);
            s.setString(5, idPago);
            s.setString(6, m.idUsuario());
            s.setString(7, hoy.toString());
            s.setString(8, ahora.toString());
            s.executeUpdate();
        }
    }

    @Override
    public Optional<Cobro> cobrarSuelta(String idNegocio, String nombre, Dinero precio, FormaPago forma,
                                        LocalDate hoy, Instant ahora, Movimiento m) {
        String idPago = UUID.randomUUID().toString();
        return base.enTransaccion(c -> {
            if (!precio(c, idNegocio).equals(Optional.of(precio))) {
                return Optional.<Cobro>empty();
            }
            CobroRepositorioSqlite.insertarPago(c, idNegocio, idPago, "Visita suelta", precio, forma, ahora, m);
            insertar(c, idNegocio, null, nombre, idPago, hoy, ahora, m);
            return Optional.of(CobroRepositorioSqlite.terminar(c, idNegocio, idPago, m));
        });
    }

    @Override
    public Optional<Dinero> precioSuelta(String idNegocio) {
        try (var c = base.conectar()) {
            return precio(c, idNegocio);
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    private static Optional<Dinero> precio(Connection c, String idNegocio) throws SQLException {
        try (var s = c.prepareStatement("SELECT precio_visita_centavos FROM negocios "
                + "WHERE id_negocio = ? AND precio_visita_centavos IS NOT NULL")) {
            s.setString(1, idNegocio);
            try (var r = s.executeQuery()) {
                return r.next() ? Optional.of(new Dinero(r.getLong(1))) : Optional.empty();
            }
        }
    }

    @Override
    public void cambiarPrecioSuelta(String idNegocio, Dinero precio, Movimiento m) {
        base.enTransaccion(c -> {
            try (var s = c.prepareStatement("UPDATE negocios SET precio_visita_centavos = ? WHERE id_negocio = ?")) {
                s.setLong(1, precio.centavos());
                s.setString(2, idNegocio);
                s.executeUpdate();
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, idNegocio, m);
            return null;
        });
    }

    @Override
    public List<Visita> delDia(String idNegocio, LocalDate dia) {
        String sql = "SELECT v.registrada_utc, COALESCE(s.nombre, v.nombre), v.id_socio IS NULL, u.nombre "
                + "FROM visitas v JOIN usuarios u ON u.id_usuario = v.id_usuario "
                + "LEFT JOIN socios s ON s.id_socio = v.id_socio" + VALIDAS + "AND v.dia = ? ORDER BY v.rowid DESC";
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            s.setString(1, idNegocio);
            s.setString(2, dia.toString());
            try (var r = s.executeQuery()) {
                List<Visita> visitas = new ArrayList<>();
                while (r.next()) {
                    visitas.add(new Visita(Instant.parse(r.getString(1)), r.getString(2), r.getBoolean(3),
                            r.getString(4)));
                }
                return visitas;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Map<LocalDate, Integer> porDia(String idNegocio, LocalDate desde, LocalDate hasta) {
        try (var c = base.conectar(); var s = c.prepareStatement("SELECT v.dia, COUNT(*) FROM visitas v" + VALIDAS
                + "AND v.dia BETWEEN ? AND ? GROUP BY v.dia")) {
            s.setString(1, idNegocio);
            s.setString(2, desde.toString());
            s.setString(3, hasta.toString());
            try (var r = s.executeQuery()) {
                Map<LocalDate, Integer> dias = new HashMap<>();
                while (r.next()) {
                    dias.put(LocalDate.parse(r.getString(1)), r.getInt(2));
                }
                return dias;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }
}
