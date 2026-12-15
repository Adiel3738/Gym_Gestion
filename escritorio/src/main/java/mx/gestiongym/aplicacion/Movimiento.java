package mx.gestiongym.aplicacion;

/** Quién hizo qué. Se guarda en la bitácora dentro de la misma transacción que el cambio. */
public record Movimiento(String idUsuario, String accion, String detalle) {
}
