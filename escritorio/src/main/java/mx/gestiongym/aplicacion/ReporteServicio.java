package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.stream.IntStream;
import mx.gestiongym.aplicacion.ReporteRepositorio.Agrupacion;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Permiso;

/** Ingresos, asistencia y altas de un periodo, para el administrador. */
public class ReporteServicio {

    private static final int CONSTANTES = 5;

    private final SocioServicio socios;
    private final ReporteRepositorio reportes;
    private final Sesion sesion;
    private final ZoneId zona;

    public ReporteServicio(SocioServicio socios, ReporteRepositorio reportes, Sesion sesion, ZoneId zona) {
        this.socios = socios;
        this.reportes = reportes;
        this.sesion = sesion;
        this.zona = zona;
    }

    public Reporte consultar(LocalDate desde, LocalDate hasta) {
        sesion.exigir(Permiso.VER_REPORTES);
        ReporteAltas altas = socios.reporteAltas(desde, hasta); // También valida el periodo.
        String id = sesion.idNegocio();
        Instant inicio = desde.atStartOfDay(zona).toInstant();
        Instant fin = hasta.plusDays(1).atStartOfDay(zona).toInstant();
        var porConcepto = reportes.ingresos(id, Agrupacion.CONCEPTO, inicio, fin);
        int[] horas = new int[24];
        int deSocios = 0;
        int sueltas = 0;
        for (var hora : reportes.visitas(id, desde, hasta)) {
            horas[hora.inicio().atZone(zona).getHour()] += hora.visitas();
            if (hora.sueltas()) {
                sueltas += hora.visitas();
            } else {
                deSocios += hora.visitas();
            }
        }
        return new Reporte(altas, new Dinero(porConcepto.stream().mapToLong(Reporte.Parte::valor).sum()),
                reportes.cobros(id, inicio, fin), porConcepto, reportes.ingresos(id, Agrupacion.FORMA, inicio, fin),
                reportes.ingresos(id, Agrupacion.EMPLEADO, inicio, fin), deSocios, sueltas,
                reportes.masConstantes(id, desde, hasta, CONSTANTES), IntStream.of(horas).boxed().toList());
    }
}
