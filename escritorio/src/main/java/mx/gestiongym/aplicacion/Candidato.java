package mx.gestiongym.aplicacion;

import java.time.Instant;
import mx.gestiongym.dominio.Socio;

/** Socio que coincide con la búsqueda en recepción. entroHoy es null si todavía no tiene visita ese día. */
public record Candidato(Socio socio, Instant entroHoy) {
}
