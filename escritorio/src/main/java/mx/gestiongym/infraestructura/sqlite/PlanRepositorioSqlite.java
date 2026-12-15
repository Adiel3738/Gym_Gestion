package mx.gestiongym.infraestructura.sqlite;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.Movimiento;
import mx.gestiongym.aplicacion.PlanRepositorio;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.Plan;

public class PlanRepositorioSqlite implements PlanRepositorio {

    private final BaseDatos base;

    public PlanRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public List<Plan> listar(String idNegocio, boolean incluirInactivos) {
        try (var c = base.conectar(); var s = c.prepareStatement("""
                SELECT id_plan, nombre, precio_centavos, duracion, activo, version FROM planes
                WHERE id_negocio = ? AND (activo = 1 OR ?) ORDER BY nombre
                """)) {
            s.setString(1, idNegocio);
            s.setBoolean(2, incluirInactivos);
            try (var r = s.executeQuery()) {
                List<Plan> planes = new ArrayList<>();
                while (r.next()) {
                    planes.add(new Plan(r.getString(1), new DatosPlan(r.getString(2), new Dinero(r.getLong(3)),
                            Duracion.valueOf(r.getString(4))), r.getInt(5) == 1, r.getInt(6)));
                }
                planes.sort(Comparator.comparing(Plan::activo).reversed().thenComparing(Plan::duracion));
                return planes;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public boolean crear(String idNegocio, DatosPlan d, Movimiento movimiento) {
        String id = UUID.randomUUID().toString();
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("""
                    INSERT INTO planes (id_plan, id_negocio, nombre, precio_centavos, duracion, creado_utc)
                    SELECT ?, ?, ?, ?, ?, ?
                    WHERE NOT EXISTS (SELECT 1 FROM planes WHERE id_negocio = ? AND nombre = ?)
                    """)) {
                s.setString(1, id);
                s.setString(2, idNegocio);
                s.setString(3, d.nombre());
                s.setLong(4, d.precio().centavos());
                s.setString(5, d.duracion().name());
                s.setString(6, Instant.now().toString());
                s.setString(7, idNegocio);
                s.setString(8, d.nombre());
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, id, movimiento);
            return true;
        });
    }

    @Override
    public boolean actualizar(String idNegocio, Plan leido, DatosPlan d, boolean activo, Movimiento movimiento) {
        return base.enTransaccion(c -> {
            try (var s = c.prepareStatement("""
                    UPDATE planes SET nombre = ?, precio_centavos = ?, duracion = ?, activo = ?, version = version + 1
                    WHERE id_plan = ? AND id_negocio = ? AND version = ?
                      AND NOT EXISTS (SELECT 1 FROM planes o
                                      WHERE o.id_negocio = ? AND o.nombre = ? AND o.id_plan <> ?)
                    """)) {
                s.setString(1, d.nombre());
                s.setLong(2, d.precio().centavos());
                s.setString(3, d.duracion().name());
                s.setInt(4, activo ? 1 : 0);
                s.setString(5, leido.id());
                s.setString(6, idNegocio);
                s.setInt(7, leido.version());
                s.setString(8, idNegocio);
                s.setString(9, d.nombre());
                s.setString(10, leido.id());
                if (s.executeUpdate() == 0) {
                    return false;
                }
            }
            BitacoraRepositorioSqlite.anotar(c, idNegocio, leido.id(), movimiento);
            return true;
        });
    }
}
