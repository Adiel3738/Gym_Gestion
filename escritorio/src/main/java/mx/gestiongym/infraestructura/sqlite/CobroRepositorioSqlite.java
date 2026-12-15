package mx.gestiongym.infraestructura.sqlite;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import mx.gestiongym.aplicacion.Cobro;
import mx.gestiongym.aplicacion.CobroRepositorio;
import mx.gestiongym.aplicacion.Cotizacion;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.UltimaMembresia;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Periodo;

public class CobroRepositorioSqlite implements CobroRepositorio {

    private static final String COBROS = """
            SELECT p.id_pago, p.folio, p.cobrado_utc, COALESCE(s.nombre, v.nombre), p.concepto, m.vence, p.total_centavos, p.forma,
                   u.nombre, p.motivo_cancelacion
            FROM pagos p LEFT JOIN membresias m ON m.id_pago = p.id_pago
                         LEFT JOIN socios s ON s.id_socio = m.id_socio
                         LEFT JOIN visitas v ON v.id_pago = p.id_pago
                         JOIN usuarios u ON u.id_usuario = p.id_usuario
            """;

    private final BaseDatos base;

    public CobroRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Optional<UltimaMembresia> ultimaMembresia(String idNegocio, String idSocio) {
        try (var c = base.conectar()) {
            return ultima(c, idNegocio, idSocio);
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    private static Optional<UltimaMembresia> ultima(Connection c, String idNegocio, String idSocio)
            throws SQLException {
        try (var s = c.prepareStatement("""
                SELECT m.id_membresia, m.inicio, m.vence, m.dia_corte
                FROM membresias m JOIN pagos p ON p.id_pago = m.id_pago
                WHERE m.id_negocio = ? AND m.id_socio = ? AND p.cancelado_utc IS NULL
                UNION ALL
                SELECT 'importada', vigente_hasta, vigente_hasta, CAST(substr(vigente_hasta, 9) AS INTEGER)
                FROM socios WHERE id_negocio = ? AND id_socio = ? AND vigente_hasta IS NOT NULL
                ORDER BY 3 DESC LIMIT 1
                """)) {
            s.setString(1, idNegocio);
            s.setString(2, idSocio);
            s.setString(3, idNegocio);
            s.setString(4, idSocio);
            try (var r = s.executeQuery()) {
                return r.next() ? Optional.of(new UltimaMembresia(r.getString(1), new Periodo(
                        LocalDate.parse(r.getString(2)), LocalDate.parse(r.getString(3)), r.getInt(4))))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Cobro> cobrar(String idNegocio, Cotizacion q, FormaPago forma, Movimiento m) {
        String idPago = UUID.randomUUID().toString();
        return base.enTransaccion(c -> {
            if (!Objects.equals(ultima(c, idNegocio, q.socio().id()).orElse(null), q.anterior())
                    || !sigueIgual(c, idNegocio, q)) {
                return Optional.<Cobro>empty();
            }
            insertarPago(c, idNegocio, idPago, q.plan().nombre(), q.plan().precio(), forma, Instant.now(), m);
            try (var s = c.prepareStatement("""
                    INSERT INTO membresias (id_membresia, id_negocio, id_socio, id_plan, id_pago, inicio, vence,
                                            dia_corte)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                s.setString(1, UUID.randomUUID().toString());
                s.setString(2, idNegocio);
                s.setString(3, q.socio().id());
                s.setString(4, q.plan().id());
                s.setString(5, idPago);
                s.setString(6, q.periodo().inicio().toString());
                s.setString(7, q.periodo().vence().toString());
                s.setInt(8, q.periodo().diaCorte());
                s.executeUpdate();
            }
            return Optional.of(terminar(c, idNegocio, idPago, m));
        });
    }

    /** Asigna el siguiente folio del gimnasio. */
    static void insertarPago(Connection c, String idNegocio, String idPago, String concepto, Dinero total,
                             FormaPago forma, Instant ahora, Movimiento m) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO pagos (id_pago, id_negocio, folio, concepto, total_centavos, forma, id_usuario,
                                   cobrado_utc)
                SELECT ?, ?, COALESCE(MAX(folio), 0) + 1, ?, ?, ?, ?, ? FROM pagos WHERE id_negocio = ?
                """)) {
            s.setString(1, idPago);
            s.setString(2, idNegocio);
            s.setString(3, concepto);
            s.setLong(4, total.centavos());
            s.setString(5, forma.name());
            s.setString(6, m.idUsuario());
            s.setString(7, ahora.toString());
            s.setString(8, idNegocio);
            s.executeUpdate();
        }
    }

    /** Anota el cobro en la bitácora con su folio y lo devuelve completo. */
    static Cobro terminar(Connection c, String idNegocio, String idPago, Movimiento m) throws SQLException {
        try (var s = c.prepareStatement(COBROS + "WHERE p.id_pago = ?")) {
            s.setString(1, idPago);
            try (var r = s.executeQuery()) {
                r.next();
                Cobro cobro = leer(r);
                BitacoraRepositorioSqlite.anotar(c, idNegocio, idPago, new Movimiento(m.idUsuario(), m.permiso(),
                        m.accion(), "Folio " + cobro.folio() + ", " + m.detalle()));
                return cobro;
            }
        }
    }

    /** El socio sigue activo, y el plan sigue activo y con el mismo precio. */
    private static boolean sigueIgual(Connection c, String idNegocio, Cotizacion q) throws SQLException {
        try (var s = c.prepareStatement("""
                SELECT 1 FROM socios s JOIN planes p ON p.id_negocio = s.id_negocio
                WHERE s.id_negocio = ? AND s.id_socio = ? AND s.activo = 1
                  AND p.id_plan = ? AND p.activo = 1 AND p.version = ?
                """)) {
            s.setString(1, idNegocio);
            s.setString(2, q.socio().id());
            s.setString(3, q.plan().id());
            s.setInt(4, q.plan().version());
            try (var r = s.executeQuery()) {
                return r.next();
            }
        }
    }

    @Override
    public boolean cancelar(String idNegocio, Cobro cobro, String motivo, Movimiento m) {
        return base.enTransaccion(c -> {
            // Cancelar uno intermedio dejaría un hueco en la vigencia, así que solo se permite el último.
            try (var s = c.prepareStatement("""
                    UPDATE pagos SET cancelado_utc = ?, cancelado_por = ?, motivo_cancelacion = ?
                    WHERE id_pago = ? AND id_negocio = ? AND cancelado_utc IS NULL
                      AND NOT EXISTS (SELECT 1 FROM membresias esta
                                      JOIN membresias otra ON otra.id_socio = esta.id_socio AND otra.vence > esta.vence
                                      JOIN pagos p ON p.id_pago = otra.id_pago AND p.cancelado_utc IS NULL
                                      WHERE esta.id_pago = pagos.id_pago)
                    """)) {
                s.setString(1, Instant.now().toString());
                s.setString(2, m.idUsuario());
                s.setString(3, motivo);
                s.setString(4, cobro.id());
                s.setString(5, idNegocio);
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, cobro.id(), m);
            return true;
        });
    }

    @Override
    public List<Cobro> recientes(String idNegocio, int limite) {
        try (var c = base.conectar();
             var s = c.prepareStatement(COBROS + "WHERE p.id_negocio = ? ORDER BY p.folio DESC LIMIT ?")) {
            s.setString(1, idNegocio);
            s.setInt(2, limite);
            try (var r = s.executeQuery()) {
                List<Cobro> cobros = new ArrayList<>();
                while (r.next()) {
                    cobros.add(leer(r));
                }
                return cobros;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public Dinero total(String idNegocio, Instant desde, Instant hasta) {
        try (var c = base.conectar(); var s = c.prepareStatement("""
                SELECT COALESCE(SUM(total_centavos), 0) FROM pagos
                WHERE id_negocio = ? AND cancelado_utc IS NULL AND cobrado_utc >= ? AND cobrado_utc < ?
                """)) {
            s.setString(1, idNegocio);
            // Sin la Z final, los límites también ordenan bien las fracciones de su primer segundo.
            s.setString(2, desde.toString().replace("Z", ""));
            s.setString(3, hasta.toString().replace("Z", ""));
            try (var r = s.executeQuery()) {
                r.next();
                return new Dinero(r.getLong(1));
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    private static Cobro leer(ResultSet r) throws SQLException {
        String vence = r.getString(6);
        return new Cobro(r.getString(1), r.getInt(2), Instant.parse(r.getString(3)), r.getString(4), r.getString(5),
                vence == null ? null : LocalDate.parse(vence), new Dinero(r.getLong(7)), FormaPago.valueOf(r.getString(8)),
                r.getString(9), r.getString(10));
    }
}
