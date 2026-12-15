package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;

/** Persona que está usando el programa. Sus permisos se consultan en cada operación. */
public class Sesion {

    private final UsuarioRepositorio usuarios;
    private final String idNegocio;
    private final Autenticado autenticado;

    public Sesion(UsuarioRepositorio usuarios, String idNegocio, Autenticado autenticado) {
        this.usuarios = usuarios;
        this.idNegocio = idNegocio;
        this.autenticado = autenticado;
    }

    public String idNegocio() {
        return idNegocio;
    }

    public Autenticado autenticado() {
        return autenticado;
    }

    /** Falla si la cuenta ya no está activa o si cambió de rol desde que entró. */
    public void comprobarVigencia() {
        if (actual().rol() != autenticado.usuario().rol()) {
            throw new AccesoDenegadoException("Tus permisos cambiaron. Vuelve a iniciar sesión.");
        }
    }

    /** Falla si la cuenta ya no está activa o no tiene el permiso. */
    public Usuario exigir(Permiso permiso) {
        Usuario actual = actual();
        if (!actual.rol().puede(permiso)) {
            throw new AccesoDenegadoException("No tienes permiso para hacer esto. Consulta al administrador.");
        }
        return actual;
    }

    private Usuario actual() {
        return usuarios.buscar(idNegocio, autenticado.usuario().id()).filter(Usuario::activo)
                .orElseThrow(() -> new AccesoDenegadoException("Tu cuenta ya no está activa. Consulta al administrador."));
    }
}
