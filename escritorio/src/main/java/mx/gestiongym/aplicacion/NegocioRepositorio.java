package mx.gestiongym.aplicacion;

import java.util.Optional;
import mx.gestiongym.dominio.Negocio;

public interface NegocioRepositorio {

    Optional<Negocio> buscar();

    void guardar(Negocio negocio);
}
