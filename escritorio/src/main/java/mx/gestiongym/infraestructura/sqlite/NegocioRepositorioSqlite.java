package mx.gestiongym.infraestructura.sqlite;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.aplicacion.NegocioRepositorio;
import mx.gestiongym.dominio.Negocio;

public class NegocioRepositorioSqlite implements NegocioRepositorio {

    private final BaseDatos base;

    public NegocioRepositorioSqlite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Optional<Negocio> buscar() {
        try (var c = base.conectar();
             var s = c.prepareStatement("SELECT id_negocio, nombre FROM negocios ORDER BY creado_utc LIMIT 1");
             var r = s.executeQuery()) {
            return r.next() ? Optional.of(new Negocio(r.getString(1), r.getString(2))) : Optional.empty();
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }

    @Override
    public void guardar(Negocio negocio) {
        try (var c = base.conectar();
             var s = c.prepareStatement("INSERT INTO negocios (id_negocio, nombre, creado_utc) VALUES (?, ?, ?)")) {
            s.setString(1, negocio.id());
            s.setString(2, negocio.nombre());
            s.setString(3, Instant.now().toString());
            s.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }
}
