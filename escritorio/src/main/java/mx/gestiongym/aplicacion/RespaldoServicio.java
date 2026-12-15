package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;

/** Consulta y configuración de los respaldos. Nada de aquí espera a la red. */
public class RespaldoServicio {

    private final RespaldoRepositorio datos;
    private final Respaldos respaldos;
    private final Sesion sesion;

    public RespaldoServicio(RespaldoRepositorio datos, Respaldos respaldos, Sesion sesion) {
        this.datos = datos;
        this.respaldos = respaldos;
        this.sesion = sesion;
    }

    public EstadoRespaldo estado() {
        sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        return respaldos.estado(sesion.idNegocio());
    }

    public boolean requiereAtencion() {
        return estado().requiereAtencion(respaldos.ahora());
    }

    /** Guarda a dónde subir y lo intenta enseguida; el resultado aparece en el estado. */
    public void conectar(String direccion, String clave) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        ConexionWeb conexion = new ConexionWeb(direccion, clave);
        datos.guardarConexion(sesion.idNegocio(), conexion, new Movimiento(actor.id(), Permiso.GESTIONAR_RESPALDOS,
                "Respaldo web configurado", conexion.direccion()));
        respaldos.subirPronto();
    }

    public void copiarAhora() {
        sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        respaldos.copiarPronto();
    }

    public void subirAhora() {
        sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        respaldos.subirPronto();
    }
}
