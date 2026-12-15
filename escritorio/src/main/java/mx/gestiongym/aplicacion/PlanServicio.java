package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Plan;
import mx.gestiongym.dominio.ValidacionException;

/** Planes y precios. Un cambio solo afecta los cobros nuevos. */
public class PlanServicio {

    private final PlanRepositorio planes;
    private final Sesion sesion;

    public PlanServicio(PlanRepositorio planes, Sesion sesion) {
        this.planes = planes;
        this.sesion = sesion;
    }

    public List<Plan> listar() {
        sesion.exigir(Permiso.GESTIONAR_PLANES);
        return planes.listar(sesion.idNegocio(), true);
    }

    public void crear(DatosPlan datos) {
        if (!planes.crear(sesion.idNegocio(), datos,
                movimiento("Plan creado", datos.nombre() + ": " + datos.precio() + ", " + datos.duracion()))) {
            throw new ValidacionException("Ya existe un plan con ese nombre. Usa otro o reactiva el anterior.");
        }
    }

    public void editar(Plan leido, DatosPlan datos) {
        String cambios = new Cambios().agregar("nombre", leido.nombre(), datos.nombre())
                .agregar("precio", leido.precio(), datos.precio())
                .agregar("duración", leido.duracion(), datos.duracion()).texto();
        Movimiento movimiento = movimiento("Plan editado", leido.nombre() + ": " + cambios);
        if (!cambios.isEmpty()) {
            guardar(leido, datos, leido.activo(), movimiento);
        }
    }

    public void cambiarEstado(Plan leido, boolean activo) {
        guardar(leido, leido.datos(), activo, movimiento(activo ? "Plan reactivado" : "Plan desactivado", leido.nombre()));
    }

    private Movimiento movimiento(String accion, String detalle) {
        return new Movimiento(sesion.exigir(Permiso.GESTIONAR_PLANES).id(), Permiso.GESTIONAR_PLANES, accion, detalle);
    }

    private void guardar(Plan leido, DatosPlan datos, boolean activo, Movimiento movimiento) {
        if (!planes.actualizar(sesion.idNegocio(), leido, datos, activo, movimiento)) {
            throw new ValidacionException("No se guardó nada. Ya hay otro plan con ese nombre, "
                    + "o este cambió mientras lo editabas.");
        }
    }
}
