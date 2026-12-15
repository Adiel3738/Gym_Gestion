package mx.gestiongym.aplicacion;

/** El código se entrega una sola vez; en la base solo queda su hash. Es null si la cuenta ya tenía uno. */
public record PrimerAcceso(Autenticado autenticado, String codigoRecuperacion) {
}
