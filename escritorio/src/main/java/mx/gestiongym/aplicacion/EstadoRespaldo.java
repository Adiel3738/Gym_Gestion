package mx.gestiongym.aplicacion;

import java.time.Duration;
import java.time.Instant;

/** Los momentos son null si nunca ha ocurrido; los errores, si el último intento salió bien; la dirección, si falta. */
public record EstadoRespaldo(Instant copiaLocal, String errorLocal, String direccion, long porSubir,
                             Instant ultimaSubida, String errorWeb) {

    /** Una falla breve de internet es normal y se resuelve sola; un día completo sin subir ya no. */
    public boolean requiereAtencion(Instant ahora) {
        return errorLocal != null || errorWeb != null
                && (ultimaSubida == null || ultimaSubida.isBefore(ahora.minus(Duration.ofDays(1))));
    }
}
