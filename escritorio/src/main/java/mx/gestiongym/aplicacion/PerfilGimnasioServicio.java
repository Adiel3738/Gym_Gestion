package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;

public class PerfilGimnasioServicio {

    private final NegocioRepositorio negocios;
    private final Sesion sesion;
    private final AccesoServicio acceso;

    public PerfilGimnasioServicio(NegocioRepositorio negocios, Sesion sesion, AccesoServicio acceso) {
        this.negocios = negocios;
        this.sesion = sesion;
        this.acceso = acceso;
    }

    public Negocio actual() {
        sesion.exigir(Permiso.EDITAR_GIMNASIO);
        return negocios.perfil(sesion.idNegocio());
    }

    public Negocio actualizar(int version, String nombre, String telefono, String direccion, String logo,
                              String contrasena) {
        var administrador = sesion.exigir(Permiso.EDITAR_GIMNASIO);
        var perfil = new Negocio(sesion.idNegocio(), nombre, telefono, direccion, logo, version);
        return negocios.actualizarPerfil(perfil, acceso.confirmarContrasena(administrador, contrasena));
    }
}
