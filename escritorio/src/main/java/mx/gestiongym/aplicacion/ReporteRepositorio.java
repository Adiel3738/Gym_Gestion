package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import mx.gestiongym.aplicacion.Reporte.Parte;

public interface ReporteRepositorio {

    enum Agrupacion { CONCEPTO, FORMA, EMPLEADO }

    /** Centavos cobrados desde un momento y antes de otro, de mayor a menor. */
    List<Parte> ingresos(String idNegocio, Agrupacion agrupacion, Instant desde, Instant hasta);

    int cobros(String idNegocio, Instant desde, Instant hasta);

    /** Visitas de una hora concreta, de socios o sueltas. */
    record Hora(Instant inicio, boolean sueltas, int visitas) {
    }

    /** Visitas entre dos días, ambos incluidos, agrupadas por hora. */
    List<Hora> visitas(String idNegocio, LocalDate desde, LocalDate hasta);

    List<Parte> masConstantes(String idNegocio, LocalDate desde, LocalDate hasta, int limite);
}
