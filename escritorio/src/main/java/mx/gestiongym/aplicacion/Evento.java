package mx.gestiongym.aplicacion;

import java.time.Instant;

/** Renglón de la bitácora, listo para mostrarse. */
public record Evento(Instant fecha, String usuario, String accion, String detalle) {
}
