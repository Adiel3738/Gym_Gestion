package mx.gestiongym.aplicacion;

import java.time.Instant;

/** Entrada registrada, de un socio o suelta. */
public record Visita(String id, Instant fecha, String nombre, boolean suelta, String registro) {
}
