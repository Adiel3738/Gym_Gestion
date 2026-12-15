package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;

public interface VisitaRepositorio {

    /**
     * Identifica al socio activo por su número o teléfono completo, revisa que esté pagado y guarda la visita.
     * Si ya tiene una posterior a {@code repetidaDesde}, no guarda otra.
     */
    Entrada registrar(String idNegocio, String digitos, LocalDate hoy, Instant ahora, Instant repetidaDesde,
                      Movimiento movimiento);

    /** Guarda el pago y la visita juntos. Queda vacío, sin guardar nada, si el precio ya no es el mostrado. */
    Optional<Cobro> cobrarSuelta(String idNegocio, String nombre, Dinero precio, FormaPago forma, LocalDate hoy,
                                 Instant ahora, Movimiento movimiento);

    Optional<Dinero> precioSuelta(String idNegocio);

    void cambiarPrecioSuelta(String idNegocio, Dinero precio, Movimiento movimiento);

    /** Visitas de un día, primero la más reciente. No incluye las sueltas con cobro cancelado. */
    List<Visita> delDia(String idNegocio, LocalDate dia);

    /** Visitas por día entre dos fechas, ambas incluidas. Los días sin visitas no aparecen. */
    Map<LocalDate, Integer> porDia(String idNegocio, LocalDate desde, LocalDate hasta);
}
