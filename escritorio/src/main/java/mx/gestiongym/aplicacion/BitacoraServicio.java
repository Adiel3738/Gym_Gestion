package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.Permiso;

public class BitacoraServicio {

    public static final int LIMITE = 300;

    private final BitacoraRepositorio bitacora;
    private final Sesion sesion;

    public BitacoraServicio(BitacoraRepositorio bitacora, Sesion sesion) {
        this.bitacora = bitacora;
        this.sesion = sesion;
    }

    public List<Evento> recientes() {
        sesion.exigir(Permiso.VER_BITACORA);
        return bitacora.recientes(sesion.idNegocio(), LIMITE);
    }
}
