package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;

/** Persona que está usando el programa. Sus permisos se consultan en cada operación. */
public class Sesion {

    private final UsuarioRepositorio usuarios;
    private final String idNegocio;
    private final String idUsuario;

    public Sesion(UsuarioRepositorio usuarios, String idNegocio, String idUsuario) {
        this.usuarios = usuarios;
        this.idNegocio = idNegocio;
        this.idUsuario = idUsuario;
    }

    public String idNegocio() {
        return idNegocio;
    }

    /** Falla si la cuenta ya no está activa o no tiene el permiso. */
    public Usuario exigir(Permiso permiso) {
        Usuario actual = usuarios.buscar(idNegocio, idUsuario).filter(Usuario::activo)
                .orElseThrow(() -> new AccesoDenegadoException("Tu cuenta ya no está activa. Consulta al administrador."));
        if (!actual.rol().puede(permiso)) {
            throw new AccesoDenegadoException("No tienes permiso para hacer esto. Consulta al administrador.");
        }
        return actual;
    }
}
