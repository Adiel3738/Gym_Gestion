package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;

public interface SocioRepositorio {

    /** Registra al socio y le asigna el siguiente número de su gimnasio. */
    Socio crear(String idNegocio, DatosSocio datos, Movimiento movimiento);

    /**
     * Agrega a todos o a ninguno, con una copia de la base antes de empezar. Devuelve false, sin guardar nada,
     * si los socios ya no son los que se revisaron.
     */
    boolean importar(String idNegocio, List<SocioImportado> nuevos, List<Socio> revisados, Movimiento movimiento);

    /** Devuelve false si el socio no existe en ese gimnasio o cambió desde que se leyó. */
    boolean actualizar(String idNegocio, Socio leido, DatosSocio datos, Movimiento movimiento);

    /** Devuelve false si el socio no existe en ese gimnasio o cambió desde que se leyó. */
    boolean cambiarEstado(String idNegocio, Socio leido, boolean activo, Movimiento movimiento);

    /** Todos los del gimnasio, también los dados de baja. */
    int contar(String idNegocio);

    /**
     * Elimina a todos los socios, con una copia de la base antes de empezar. Sus pagos se conservan. Devuelve false, sin
     * cambiar nada, si ya no son tantos como se confirmó.
     */
    boolean eliminarTodos(String idNegocio, int confirmados, Instant ahora, Movimiento movimiento);

    /** Busca por nombre, número exacto o parte del teléfono. */
    List<Socio> buscar(String idNegocio, String texto, boolean incluirInactivos, int limite);

    /** Los importados ya eran socios, así que no cuentan como altas; tampoco en el resumen. */
    ReporteAltas reporteAltas(String idNegocio, Instant desde, Instant hastaExclusivo);

    /**
     * Cuenta a los activos y las altas desde una fecha; devuelve los registros más recientes y a los socios
     * cuya última membresía vence entre hoy y el límite.
     */
    ResumenSocios resumen(String idNegocio, Instant altasDesde, int limiteRecientes, LocalDate hoy, LocalDate limite);
}
