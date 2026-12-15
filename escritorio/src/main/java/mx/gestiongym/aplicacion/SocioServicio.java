package mx.gestiongym.aplicacion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;

public class SocioServicio {

    public static final int LIMITE = 200;

    private final SocioRepositorio socios;
    private final String idNegocio;

    public SocioServicio(SocioRepositorio socios, String idNegocio) {
        this.socios = socios;
        this.idNegocio = idNegocio;
    }

    public List<Socio> buscar(String texto, boolean incluirInactivos) {
        return socios.buscar(idNegocio, texto == null ? "" : texto, incluirInactivos, LIMITE);
    }

    /** Resumen con la semana en curso, que empieza el lunes. */
    public ResumenSocios resumen() {
        var lunes = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return socios.resumen(idNegocio, lunes.atStartOfDay(ZoneId.systemDefault()).toInstant(), 3);
    }

    public Socio registrar(DatosSocio datos) {
        return socios.crear(idNegocio, datos);
    }

    public void editar(Socio leido, DatosSocio datos) {
        comprobar(socios.actualizar(idNegocio, leido, datos));
    }

    public void cambiarEstado(Socio leido, boolean activo) {
        comprobar(socios.cambiarEstado(idNegocio, leido, activo));
    }

    private static void comprobar(boolean guardado) {
        if (!guardado) {
            throw new ValidacionException("Alguien más cambió a este socio y no se guardó nada. "
                    + "Cierra esta ventana, revisa los datos actuales y vuelve a intentarlo.");
        }
    }
}
