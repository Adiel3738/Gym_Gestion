package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;

public interface CobroRepositorio {

    /** La que vence más tarde entre las que no se cancelaron y la que ya tenía pagada al importarlo. */
    Optional<UltimaMembresia> ultimaMembresia(String idNegocio, String idSocio);

    /**
     * Guarda el pago y la membresía juntos. Queda vacío, sin guardar nada, si el socio, el plan o su última
     * membresía cambiaron desde la cotización.
     */
    Optional<Cobro> cobrar(String idNegocio, Cotizacion cotizacion, FormaPago forma, Movimiento movimiento);

    /** Devuelve false si ya estaba cancelado o si el socio tiene un pago posterior. */
    boolean cancelar(String idNegocio, Cobro cobro, String motivo, Movimiento movimiento);

    List<Cobro> recientes(String idNegocio, int limite);

    /** Suma lo cobrado desde un momento y antes de otro, sin contar lo cancelado. */
    Dinero total(String idNegocio, Instant desde, Instant hasta);
}
