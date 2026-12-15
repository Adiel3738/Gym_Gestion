package mx.gestiongym.aplicacion;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Entradas al gimnasio: las de socios, que deben estar pagados, y las visitas sueltas, que se cobran. */
public class VisitaServicio {

    /** Dos registros seguidos del mismo socio cuentan como uno; después puede salir y volver a entrar. */
    public static final Duration REPETIDA = Duration.ofMinutes(10);

    private final VisitaRepositorio visitas;
    private final Sesion sesion;
    private final Clock reloj;

    public VisitaServicio(VisitaRepositorio visitas, Sesion sesion, Clock reloj) {
        this.visitas = visitas;
        this.sesion = sesion;
        this.reloj = reloj;
    }

    public Entrada registrar(String numeroOTelefono) {
        Usuario actor = sesion.exigir(Permiso.ATENDER_SOCIOS);
        String texto = numeroOTelefono == null ? "" : numeroOTelefono.strip();
        String digitos = texto.replaceAll("\\D", "");
        if (digitos.isEmpty() || !texto.matches("[\\d\\s()+-]+")) {
            throw new ValidacionException("Escribe tu número de socio o tu teléfono completo.");
        }
        Instant ahora = reloj.instant();
        return visitas.registrar(sesion.idNegocio(), digitos, LocalDate.now(reloj), ahora, ahora.minus(REPETIDA),
                new Movimiento(actor.id(), Permiso.ATENDER_SOCIOS, "Visita registrada", ""));
    }

    public Cobro cobrarSuelta(String nombre, Dinero precio, FormaPago forma) {
        Usuario actor = sesion.exigir(Permiso.COBRAR);
        String limpio = nombre == null || nombre.isBlank() ? "Visitante" : nombre.strip();
        if (limpio.length() > 120) {
            throw new ValidacionException("El nombre no puede pasar de 120 caracteres.");
        }
        if (forma == null) {
            throw new ValidacionException("Elige la forma de pago.");
        }
        return visitas.cobrarSuelta(sesion.idNegocio(), limpio, precio, forma, LocalDate.now(reloj), reloj.instant(),
                new Movimiento(actor.id(), Permiso.COBRAR, "Visita suelta cobrada",
                        limpio + ", " + precio + " en " + forma.toString().toLowerCase()))
                .orElseThrow(() -> new ValidacionException("No se cobró nada: cambió el precio de la visita. "
                        + "Cierra esta ventana y vuelve a abrir el cobro."));
    }

    /** Queda vacío mientras el administrador no lo defina. */
    public Optional<Dinero> precioSuelta() {
        sesion.exigir(Permiso.COBRAR);
        return visitas.precioSuelta(sesion.idNegocio());
    }

    public void cambiarPrecioSuelta(Dinero precio) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_PLANES);
        if (precio.centavos() <= 0) {
            throw new ValidacionException("El precio debe ser mayor que cero.");
        }
        visitas.cambiarPrecioSuelta(sesion.idNegocio(), precio, new Movimiento(actor.id(), Permiso.GESTIONAR_PLANES,
                "Precio de visita suelta", "Nuevo precio: " + precio));
    }

    public List<Visita> deHoy() {
        sesion.exigir(Permiso.ATENDER_SOCIOS);
        return visitas.delDia(sesion.idNegocio(), LocalDate.now(reloj));
    }

    public ResumenVisitas resumen() {
        sesion.exigir(Permiso.ATENDER_SOCIOS);
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        // El lunes, «ayer» pertenece a la semana anterior.
        var porDia = visitas.porDia(sesion.idNegocio(), lunes.minusDays(1), lunes.plusDays(6));
        return new ResumenVisitas(porDia.getOrDefault(hoy, 0), porDia.getOrDefault(hoy.minusDays(1), 0),
                IntStream.range(0, 7).mapToObj(d -> porDia.getOrDefault(lunes.plusDays(d), 0)).toList());
    }
}
