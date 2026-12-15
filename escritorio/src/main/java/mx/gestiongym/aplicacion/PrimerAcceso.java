package mx.gestiongym.aplicacion;

/** El código se entrega una sola vez; en la base solo queda su hash. */
public record PrimerAcceso(Autenticado autenticado, String codigoRecuperacion) {
}
