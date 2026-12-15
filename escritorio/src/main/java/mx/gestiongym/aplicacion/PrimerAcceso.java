package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Usuario;

/** El código se entrega una sola vez; en la base solo queda su hash. */
public record PrimerAcceso(Usuario usuario, String codigoRecuperacion) {
}
