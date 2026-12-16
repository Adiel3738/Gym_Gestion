package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.time.Instant;

/** Archivo de respaldo que hay en este equipo. */
public record CopiaLocal(Path archivo, Instant fecha) {
}
