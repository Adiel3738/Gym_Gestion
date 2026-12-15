package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.Dinero;

/** Resumen de un periodo. Nada de lo cancelado se cuenta. Las listas van de mayor a menor. */
public record Reporte(ReporteAltas altas, Dinero ingresos, int cobros, List<Parte> porConcepto, List<Parte> porForma,
                      List<Parte> porEmpleado, int visitasSocios, int visitasSueltas, List<Parte> masConstantes,
                      List<Integer> porHora) {

    /** El valor son centavos en los ingresos y visitas en la asistencia. */
    public record Parte(String nombre, long valor) {
    }
}
