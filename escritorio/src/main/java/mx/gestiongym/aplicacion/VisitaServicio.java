package mx.gestiongym.aplicacion;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Entradas al gimnasio: las de socios, que deben estar pagados, y las visitas sueltas, que se cobran. */
public class VisitaServicio {

    /** Máximo de socios que muestra la búsqueda. */
    public static final int LIMITE = 20;
    private static final DateTimeFormatter MOMENTO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final VisitaRepositorio visitas;
    private final Sesion sesion;
    private final Clock reloj;

    public VisitaServicio(VisitaRepositorio visitas, Sesion sesion, Clock reloj) {
        this.visitas = visitas;
        this.sesion = sesion;
        this.reloj = reloj;
    }

    /** Sin texto no hay resultados: aquí no se muestra la lista completa de socios. */
    public List<Candidato> buscar(String texto) {
        sesion.exigir(Permiso.ATENDER_SOCIOS);
        String limpio = texto == null ? "" : texto.strip();
        return limpio.isEmpty() ? List.of() : visitas.buscar(sesion.idNegocio(), limpio, LocalDate.now(reloj), LIMITE);
    }

    /** Registra solo si el número, el teléfono o el nombre completo corresponde a un único socio. */
    public Entrada registrar(String texto) {
        Movimiento movimiento = entrada();
        if (texto == null || texto.isBlank()) {
            throw new ValidacionException("Escribe el nombre, el número de socio o el teléfono.");
        }
        return visitas.registrar(sesion.idNegocio(), texto.strip(), LocalDate.now(reloj), reloj.instant(), movimiento);
    }

    public Entrada registrar(Socio socio) {
        Movimiento movimiento = entrada();
        return visitas.registrar(sesion.idNegocio(), socio, LocalDate.now(reloj), reloj.instant(), movimiento);
    }

    /** Para una entrada registrada a la persona equivocada. El socio puede volver a registrarse ese mismo día. */
    public void anular(Visita visita, String motivo) {
        Usuario actor = sesion.exigir(Permiso.ANULAR_VISITAS);
        if (visita.suelta()) {
            throw new ValidacionException("Una visita suelta se cancela en Pagos, junto con su cobro.");
        }
        String limpio = motivo == null ? "" : motivo.strip();
        if (limpio.isEmpty() || limpio.length() > 200) {
            throw new ValidacionException("Escribe el motivo de la anulación (máximo 200 caracteres).");
        }
        String detalle = visita.nombre() + ", entrada del " + MOMENTO.withZone(reloj.getZone()).format(visita.fecha())
                + ". Motivo: " + limpio;
        if (!visitas.anular(sesion.idNegocio(), visita, limpio, reloj.instant(),
                new Movimiento(actor.id(), Permiso.ANULAR_VISITAS, "Visita anulada", detalle))) {
            throw new ValidacionException("Esa visita ya estaba anulada.");
        }
    }

    private Movimiento entrada() {
        Usuario actor = sesion.exigir(Permiso.ATENDER_SOCIOS);
        return new Movimiento(actor.id(), Permiso.ATENDER_SOCIOS, "Visita registrada", "");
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
