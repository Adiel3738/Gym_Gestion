package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;

public interface VisitaRepositorio {

    /** Socios activos que coinciden por nombre, número o teléfono; primero el del número exacto. */
    List<Candidato> buscar(String idNegocio, String texto, LocalDate hoy, int limite);

    /**
     * Identifica a un solo socio activo por su número, teléfono completo o nombre completo, revisa que esté pagado y
     * guarda la visita. Si ya tiene una ese día, no guarda otra.
     */
    Entrada registrar(String idNegocio, String texto, LocalDate hoy, Instant ahora, Movimiento movimiento);

    /** Igual que la anterior, con el socio que se eligió de la lista. */
    Entrada registrar(String idNegocio, Socio socio, LocalDate hoy, Instant ahora, Movimiento movimiento);

    /** Deja de contar la visita de un socio sin borrarla. Falso si ya estaba anulada. */
    boolean anular(String idNegocio, Visita visita, String motivo, Instant ahora, Movimiento movimiento);

    /** Guarda el pago y la visita juntos. Queda vacío, sin guardar nada, si el precio ya no es el mostrado. */
    Optional<Cobro> cobrarSuelta(String idNegocio, String nombre, Dinero precio, FormaPago forma, LocalDate hoy,
                                 Instant ahora, Movimiento movimiento);

    Optional<Dinero> precioSuelta(String idNegocio);

    void cambiarPrecioSuelta(String idNegocio, Dinero precio, Movimiento movimiento);

    /** Visitas de un día, primero la más reciente. No incluye las anuladas ni las sueltas con cobro cancelado. */
    List<Visita> delDia(String idNegocio, LocalDate dia);

    /** Visitas por día entre dos fechas, ambas incluidas. Los días sin visitas no aparecen. */
    Map<LocalDate, Integer> porDia(String idNegocio, LocalDate desde, LocalDate hasta);
}
