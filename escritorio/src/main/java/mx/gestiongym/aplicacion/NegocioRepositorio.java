package mx.gestiongym.aplicacion;

import java.util.Optional;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Usuario;

public interface NegocioRepositorio {

    Optional<Negocio> buscar();

    void guardar(Negocio negocio);

    boolean configurarPrimero(Negocio negocio);

    Negocio perfil(String idNegocio);

    Negocio actualizarPerfil(Negocio perfil, Usuario administrador);
}
