package mx.gestiongym.aplicacion;

import java.util.List;

public interface BitacoraRepositorio {

    /** Del más reciente al más antiguo. */
    List<Evento> recientes(String idNegocio, int limite);
}
