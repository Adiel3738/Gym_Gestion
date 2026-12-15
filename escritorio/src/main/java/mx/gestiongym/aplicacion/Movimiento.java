package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Permiso;

/**
 * Quién hizo qué. Se guarda en la bitácora dentro de la misma transacción que el cambio, y ahí se vuelve
 * a comprobar el permiso. Es null cuando alguien administra su propio acceso.
 */
public record Movimiento(String idUsuario, Permiso permiso, String accion, String detalle) {
}
