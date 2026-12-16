package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.time.Instant;

/** Carpeta donde se deja otra copia, como una USB o la de Google Drive. ultima es null si todavía no hay ninguna. */
public record CopiaExterna(Path carpeta, Instant ultima) {
}
