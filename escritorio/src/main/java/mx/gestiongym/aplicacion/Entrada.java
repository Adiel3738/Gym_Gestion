package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Socio;

/** Respuesta a quien quiere entrar. El socio es null si no se pudo identificar a uno solo. */
public record Entrada(Resultado resultado, Socio socio) {

    public enum Resultado { REGISTRADA, REPETIDA, NO_PAGADO, NO_ENCONTRADO, VARIOS }
}
