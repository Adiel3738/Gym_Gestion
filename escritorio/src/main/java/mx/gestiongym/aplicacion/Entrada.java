package mx.gestiongym.aplicacion;

import java.time.Instant;
import mx.gestiongym.dominio.Socio;

/**
 * Respuesta a quien quiere entrar. El socio es null si no se pudo identificar a uno solo, y la hora de su visita de
 * hoy es null si no tiene.
 */
public record Entrada(Resultado resultado, Socio socio, Instant hora) {

    public enum Resultado { REGISTRADA, REPETIDA, NO_PAGADO, NO_ENCONTRADO, VARIOS }
}
