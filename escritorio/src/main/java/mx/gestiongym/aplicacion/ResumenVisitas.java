package mx.gestiongym.aplicacion;

import java.util.List;

/** Visitas de hoy, de ayer y de cada día de la semana en curso, de lunes a domingo. */
public record ResumenVisitas(int hoy, int ayer, List<Integer> semana) {
}
