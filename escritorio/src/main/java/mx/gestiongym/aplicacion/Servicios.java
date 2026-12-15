package mx.gestiongym.aplicacion;

import java.util.function.BiFunction;
import java.util.function.Function;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Usuario;

/** Lo que las pantallas pueden usar del sistema. */
public record Servicios(NegocioServicio negocios, Function<Negocio, AccesoServicio> accesoDe,
                        BiFunction<Negocio, Usuario, DeSesion> sesionDe) {

    /** Servicios disponibles después de iniciar sesión. */
    public record DeSesion(Usuario usuario, AccesoServicio acceso, SocioServicio socios,
                           UsuarioServicio usuarios, BitacoraServicio bitacora) {
    }
}
