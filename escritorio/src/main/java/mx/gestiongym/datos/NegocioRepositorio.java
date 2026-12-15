package mx.gestiongym.datos;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import mx.gestiongym.modelo.Negocio;

public class NegocioRepositorio {

    private final BaseDatos base;

    public NegocioRepositorio(BaseDatos base) {
        this.base = base;
    }

    public Optional<Negocio> buscar() throws SQLException {
        try (var c = base.conectar();
             var s = c.prepareStatement("SELECT id_negocio, nombre FROM negocios ORDER BY creado_utc LIMIT 1");
             var r = s.executeQuery()) {
            return r.next() ? Optional.of(new Negocio(r.getString(1), r.getString(2))) : Optional.empty();
        }
    }

    public Negocio crear(String nombre) throws SQLException {
        Negocio negocio = new Negocio(UUID.randomUUID().toString(), nombre);
        try (var c = base.conectar();
             var s = c.prepareStatement("INSERT INTO negocios (id_negocio, nombre, creado_utc) VALUES (?, ?, ?)")) {
            s.setString(1, negocio.id());
            s.setString(2, negocio.nombre());
            s.setString(3, Instant.now().toString());
            s.executeUpdate();
        }
        return negocio;
    }
}
