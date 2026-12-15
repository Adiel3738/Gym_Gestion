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
        return crear(nombre, "", "", null);
    }

    public Negocio crear(String nombre, String telefono, String direccion, String logo) {
        Negocio negocio = new Negocio(UUID.randomUUID().toString(), nombre, telefono, direccion, logo, 1);
        if (!negocios.configurarPrimero(negocio)) {
            throw new ValidacionException("El gimnasio ya está configurado.");
        }
        return negocio;
    }
}
