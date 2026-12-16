package mx.gestiongym.aplicacion;

import java.time.Duration;
import java.time.Instant;

/**
 * Los momentos son null si nunca ha ocurrido; los errores, si el último intento salió bien; la dirección y la copia
 * externa, si no se han configurado.
 */
public record EstadoRespaldo(Instant copiaLocal, String errorLocal, CopiaExterna externa, String errorExterno,
                             String direccion, long porSubir, Instant ultimaSubida, String errorWeb) {

    /** Estar un rato sin internet o sin la USB es normal y se resuelve solo; un día completo ya no. */
    public boolean requiereAtencion(Instant ahora) {
        return errorLocal != null || errorWeb != null && atrasada(ultimaSubida, ahora)
                || errorExterno != null && atrasada(externa.ultima(), ahora);
    }

    private static boolean atrasada(Instant ultima, Instant ahora) {
        return ultima == null || ultima.isBefore(ahora.minus(Duration.ofDays(1)));
    }
}
