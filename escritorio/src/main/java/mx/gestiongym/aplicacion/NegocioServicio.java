package mx.gestiongym.aplicacion;

import java.util.Optional;
import java.util.UUID;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.ValidacionException;

public class NegocioServicio {

    private final NegocioRepositorio negocios;

    public NegocioServicio(NegocioRepositorio negocios) {
        this.negocios = negocios;
    }

    public Optional<Negocio> actual() {
        return negocios.buscar();
    }

    public Negocio crear(String nombre) {
        Negocio negocio = new Negocio(UUID.randomUUID().toString(), nombre);
        if (negocios.buscar().isPresent()) {
            throw new ValidacionException("El gimnasio ya está configurado.");
        }
        negocios.guardar(negocio);
        return negocio;
    }
}
