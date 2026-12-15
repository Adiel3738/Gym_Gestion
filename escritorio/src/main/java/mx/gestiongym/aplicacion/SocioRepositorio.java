package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;

public interface SocioRepositorio {

    /** Registra al socio y le asigna el siguiente número de su gimnasio. */
    Socio crear(String idNegocio, DatosSocio datos);

    /** Devuelve false si el socio no existe en ese gimnasio. */
    boolean actualizar(String idNegocio, String idSocio, DatosSocio datos);

    /** Devuelve false si el socio no existe en ese gimnasio. */
    boolean cambiarEstado(String idNegocio, String idSocio, boolean activo);

    /** Busca por nombre, número exacto o parte del teléfono. */
    List<Socio> buscar(String idNegocio, String texto, boolean incluirInactivos, int limite);
}
