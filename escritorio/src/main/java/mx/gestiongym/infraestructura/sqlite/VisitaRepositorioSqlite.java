package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import mx.gestiongym.aplicacion.Candidato;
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
import mx.gestiongym.dominio.Texto;

public class VisitaRepositorioSqlite implements VisitaRepositorio {

    /** Dejan de contar las anuladas, las de socios eliminados y las sueltas cuyo cobro se canceló. */
    static final String VALIDAS = " LEFT JOIN pagos p ON p.id_pago = v.id_pago "
            + "WHERE v.id_negocio = ? AND p.cancelado_utc IS NULL AND v.anulada_utc IS NULL "
            + "AND NOT EXISTS (SELECT 1 FROM socios e WHERE e.id_socio = v.id_socio AND e.eliminado_utc IS NOT NULL) ";

    private final BaseDatos base;

    public VisitaRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public List<Candidato> buscar(String idNegocio, String texto, LocalDate hoy, int limite) {
        String condicion;
        List<String> valores = new ArrayList<>();
        String digitos = digitos(texto);
        if (!digitos.isEmpty()) {
            condicion = "(numero_texto = ? OR (length(?) >= 3 AND instr(telefono_busqueda, ?) > 0))";
            String telefono = ultimosDiez(digitos);
            valores.addAll(List.of(sinCeros(digitos), telefono, telefono));
        } else {
            // Cada palabra puede ir en cualquier orden: «López Ana» también encuentra a Ana María López.
            String[] palabras = Texto.normalizar(texto).split(" ");
            condicion = String.join(" AND ", Collections.nCopies(palabras.length, "instr(nombre_busqueda, ?) > 0"));
            valores.addAll(List.of(palabras));
        }
        String sql = "SELECT * FROM (SELECT " + SocioRepositorioSqlite.COLUMNAS + """
                , nombre_busqueda, telefono_busqueda, CAST(numero AS TEXT) AS numero_texto,
                (SELECT MIN(v.registrada_utc) FROM visitas v WHERE v.id_negocio = socios.id_negocio
                 AND v.dia = ? AND v.id_socio = socios.id_socio AND v.anulada_utc IS NULL) AS entro_hoy
                FROM socios WHERE id_negocio = ? AND activo = 1) WHERE\s""" + condicion
                + " ORDER BY numero_texto = ? DESC, instr(nombre_busqueda, ?) = 1 DESC, nombre_busqueda, numero LIMIT ?";
        valores.addFirst(idNegocio);
        valores.addFirst(hoy.toString());
        valores.add(sinCeros(digitos));
        valores.add(Texto.normalizar(texto));
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.size(); i++) {
                s.setString(i + 1, valores.get(i));
            }
            s.setInt(valores.size() + 1, limite);
            try (var r = s.executeQuery()) {
                List<Candidato> candidatos = new ArrayList<>();
                while (r.next()) {
                    String entro = r.getString("entro_hoy");
                    candidatos.add(new Candidato(SocioRepositorioSqlite.leer(r),
                            entro == null ? null : Instant.parse(entro)));
                }
                return candidatos;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Entrada registrar(String idNegocio, String texto, LocalDate hoy, Instant ahora, Movimiento m) {
        return registrar(idNegocio, c -> identificar(c, idNegocio, texto), hoy, ahora, m);
    }

    @Override
    public Entrada registrar(String idNegocio, Socio socio, LocalDate hoy, Instant ahora, Movimiento m) {
        // Se vuelve a leer: pudo cambiar desde que se mostró en la lista.
        return registrar(idNegocio, c -> identificar(c, idNegocio, "id_socio = ?", socio.id()), hoy, ahora, m);
    }

    private Entrada registrar(String idNegocio, BaseDatos.Operacion<List<Socio>> busqueda, LocalDate hoy,
                              Instant ahora, Movimiento m) {
        return base.enTransaccion(c -> {
            // Las visitas ya guardan quién y cuándo; repetirlas en la bitácora taparía los demás cambios.
            BitacoraRepositorioSqlite.exigirPermiso(c, idNegocio, m);
            List<Socio> encontrados = busqueda.ejecutar(c);
            if (encontrados.size() != 1) {
                return new Entrada(encontrados.isEmpty() ? Resultado.NO_ENCONTRADO : Resultado.VARIOS, null, null);
            }
            Socio socio = encontrados.getFirst();
            // Se revisa en la misma transacción que guarda: dos ventanas a la vez tampoco la repiten.
            Instant anterior = visitaDelDia(c, idNegocio, socio, hoy);
            if (!socio.pagado(hoy)) {
                return new Entrada(Resultado.NO_PAGADO, socio, anterior);
            }
            if (anterior != null) {
                return new Entrada(Resultado.REPETIDA, socio, anterior);
            }
            insertar(c, idNegocio, socio.id(), null, null, hoy, ahora, m);
            return new Entrada(Resultado.REGISTRADA, socio, ahora);
        });
    }

    /** El número de socio tiene prioridad. Del teléfono se comparan 10 dígitos, para aceptarlo con o sin lada de país. */
    private static List<Socio> identificar(Connection c, String idNegocio, String texto) throws SQLException {
        String digitos = digitos(texto);
        if (digitos.isEmpty()) {
            return identificar(c, idNegocio, "nombre_busqueda = ?", Texto.normalizar(texto));
        }
        List<Socio> porNumero = identificar(c, idNegocio, "CAST(numero AS TEXT) = ?", sinCeros(digitos));
        if (!porNumero.isEmpty() || digitos.length() < 10) {
            return porNumero;
        }
        return identificar(c, idNegocio, "substr(telefono_busqueda, -10) = ?", ultimosDiez(digitos));
    }

    private static List<Socio> identificar(Connection c, String idNegocio, String condicion, String valor)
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

    /** Los dígitos de un número o teléfono; vacío si el texto es un nombre. */
    private static String digitos(String texto) {
        return texto.matches("[\\d\\s()+-]+") ? Texto.soloDigitos(texto) : "";
    }

    private static String sinCeros(String digitos) {
        return digitos.replaceFirst("^0+(?=.)", "");
    }

    private static String ultimosDiez(String digitos) {
        return digitos.substring(Math.max(0, digitos.length() - 10));
    }

    private static Instant visitaDelDia(Connection c, String idNegocio, Socio socio, LocalDate dia)
            throws SQLException {
        try (var s = c.prepareStatement(
                "SELECT MIN(registrada_utc) FROM visitas "
                + "WHERE id_negocio = ? AND dia = ? AND id_socio = ? AND anulada_utc IS NULL")) {
            s.setString(1, idNegocio);
            s.setString(2, dia.toString());
            s.setString(3, socio.id());
            try (var r = s.executeQuery()) {
                String hora = r.next() ? r.getString(1) : null;
                return hora == null ? null : Instant.parse(hora);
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
    public boolean anular(String idNegocio, Visita visita, String motivo, Instant ahora, Movimiento m) {
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("UPDATE visitas SET anulada_utc = ?, anulada_por = ?, motivo_anulacion = ? "
                    + "WHERE id_visita = ? AND id_negocio = ? AND anulada_utc IS NULL")) {
                s.setString(1, ahora.toString());
                s.setString(2, m.idUsuario());
                s.setString(3, motivo);
                s.setString(4, visita.id());
                s.setString(5, idNegocio);
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, visita.id(), m);
            return true;
        });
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
        String sql = "SELECT v.id_visita, v.registrada_utc, COALESCE(s.nombre, v.nombre), v.id_socio IS NULL, u.nombre "
                + "FROM visitas v JOIN usuarios u ON u.id_usuario = v.id_usuario "
                + "LEFT JOIN socios s ON s.id_socio = v.id_socio" + VALIDAS + "AND v.dia = ? ORDER BY v.rowid DESC";
        try (var c = base.conectar(); var s = c.prepareStatement(sql)) {
            s.setString(1, idNegocio);
            s.setString(2, dia.toString());
            try (var r = s.executeQuery()) {
                List<Visita> visitas = new ArrayList<>();
                while (r.next()) {
                    visitas.add(new Visita(r.getString(1), Instant.parse(r.getString(2)), r.getString(3), r.getBoolean(4),
                            r.getString(5)));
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
