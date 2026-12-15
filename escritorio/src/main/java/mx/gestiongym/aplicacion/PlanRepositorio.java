package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.Plan;

public interface PlanRepositorio {

    List<Plan> listar(String idNegocio, boolean incluirInactivos);

    /** Devuelve false si el nombre ya está ocupado. */
    boolean crear(String idNegocio, DatosPlan datos, Movimiento movimiento);

    /** Devuelve false si el plan cambió desde que se leyó o si el nombre ya está ocupado. */
    boolean actualizar(String idNegocio, Plan leido, DatosPlan datos, boolean activo, Movimiento movimiento);
}
