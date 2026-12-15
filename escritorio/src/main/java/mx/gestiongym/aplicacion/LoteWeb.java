package mx.gestiongym.aplicacion;

/** Eventos consecutivos, en JSON, hasta una secuencia de la cola. */
public record LoteWeb(String idNegocio, long hasta, String json) {
}
