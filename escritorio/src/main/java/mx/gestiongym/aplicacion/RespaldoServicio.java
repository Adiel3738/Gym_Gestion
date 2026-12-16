package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.util.List;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;

/** Consulta, configuración y recuperación de los respaldos. Nada de aquí espera a la red. */
public class RespaldoServicio {

    private final RespaldoRepositorio datos;
    private final Respaldos respaldos;
    private final Sesion sesion;
    private final AccesoServicio acceso;

    public RespaldoServicio(RespaldoRepositorio datos, Respaldos respaldos, Sesion sesion, AccesoServicio acceso) {
        this.datos = datos;
        this.respaldos = respaldos;
        this.sesion = sesion;
        this.acceso = acceso;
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

    /** Guarda dónde dejar la otra copia y la hace enseguida; con null deja de hacerse. */
    public void usarCarpeta(Path carpeta) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        datos.guardarCarpeta(sesion.idNegocio(), carpeta, new Movimiento(actor.id(), Permiso.GESTIONAR_RESPALDOS,
                carpeta == null ? "Copia en otra carpeta desactivada" : "Copia en otra carpeta configurada",
                carpeta == null ? "" : carpeta.toString()));
        respaldos.copiarPronto();
    }

    public List<CopiaLocal> copias() {
        sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        return datos.copias();
    }

    public ContenidoRespaldo revisar(Path respaldo) {
        sesion.exigir(Permiso.GESTIONAR_RESPALDOS);
        return datos.revisar(respaldo);
    }

    /** Al terminar hay que volver a entrar: las cuentas también son las del respaldo. */
    public void restaurar(Path respaldo, String contrasena) {
        Usuario actor = acceso.confirmarContrasena(sesion.exigir(Permiso.GESTIONAR_RESPALDOS), contrasena);
        respaldos.restaurar(respaldo, new Movimiento(actor.id(), null, "Respaldo restaurado",
                "Archivo " + respaldo.getFileName()));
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
