package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;

public interface SocioRepositorio {

    /** Registra al socio y le asigna el siguiente número de su gimnasio. */
    Socio crear(String idNegocio, DatosSocio datos, Movimiento movimiento);

    /** Devuelve false si el socio no existe en ese gimnasio o cambió desde que se leyó. */
    boolean actualizar(String idNegocio, Socio leido, DatosSocio datos, Movimiento movimiento);

    /** Devuelve false si el socio no existe en ese gimnasio o cambió desde que se leyó. */
    boolean cambiarEstado(String idNegocio, Socio leido, boolean activo, Movimiento movimiento);

    /** Busca por nombre, número exacto o parte del teléfono. */
    List<Socio> buscar(String idNegocio, String texto, boolean incluirInactivos, int limite);

    ReporteAltas reporteAltas(String idNegocio, Instant desde, Instant hastaExclusivo);

    /**
     * Cuenta a los activos y las altas desde una fecha; devuelve los registros más recientes y a los socios
     * cuya última membresía vence entre hoy y el límite.
     */
    ResumenSocios resumen(String idNegocio, Instant altasDesde, int limiteRecientes, LocalDate hoy, LocalDate limite);
}
