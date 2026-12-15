package mx.gestiongym.servicio;

import java.sql.SQLException;
import java.util.Optional;
import mx.gestiongym.datos.NegocioRepositorio;
import mx.gestiongym.modelo.Negocio;

public class NegocioServicio {

    private final NegocioRepositorio negocios;

    public NegocioServicio(NegocioRepositorio negocios) {
        this.negocios = negocios;
    }

    public Optional<Negocio> actual() throws SQLException {
        return negocios.buscar();
    }

    public Negocio crear(String nombre) throws SQLException {
        String limpio = nombre == null ? "" : nombre.strip();
        if (limpio.isEmpty() || limpio.length() > 100) {
            throw new ValidacionException("Escribe el nombre del gimnasio (máximo 100 caracteres).");
        }
        if (negocios.buscar().isPresent()) {
            throw new ValidacionException("El gimnasio ya está configurado.");
        }
        return negocios.crear(limpio);
    }
}
