package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Usuario;

/** Constancia de que alguien comprobó su identidad. Solo {@link AccesoServicio} puede crearla. */
public final class Autenticado {

    private final Usuario usuario;

    Autenticado(Usuario usuario) {
        this.usuario = usuario;
    }

    public Usuario usuario() {
        return usuario;
    }
}
