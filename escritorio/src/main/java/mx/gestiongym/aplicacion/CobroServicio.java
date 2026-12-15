package mx.gestiongym.aplicacion;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Periodo;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Cobro de membresías y consulta de todos los cobros. Siempre se paga completo; un error se cancela, no se edita. */
public class CobroServicio {

    public static final int LIMITE = 300;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CobroRepositorio cobros;
    private final PlanRepositorio planes;
    private final Sesion sesion;
    private final Clock reloj;

    public CobroServicio(CobroRepositorio cobros, PlanRepositorio planes, Sesion sesion, Clock reloj) {
        this.cobros = cobros;
        this.planes = planes;
        this.sesion = sesion;
        this.reloj = reloj;
    }

    /** Una opción por cada plan activo, con las fechas que tendría la membresía. */
    public List<Cotizacion> cotizar(Socio socio) {
        sesion.exigir(Permiso.COBRAR);
        UltimaMembresia anterior = cobros.ultimaMembresia(sesion.idNegocio(), socio.id()).orElse(null);
        LocalDate hoy = LocalDate.now(reloj);
        return planes.listar(sesion.idNegocio(), false).stream().map(plan -> new Cotizacion(socio, plan, anterior,
                Periodo.siguiente(anterior == null ? null : anterior.periodo(), hoy, plan.duracion()))).toList();
    }

    public Cobro cobrar(Cotizacion c, FormaPago forma) {
        Usuario actor = sesion.exigir(Permiso.COBRAR);
        if (c == null || forma == null) {
            throw new ValidacionException(c == null ? "Elige un plan." : "Elige la forma de pago.");
        }
        // La hoja pudo quedarse abierta hasta el día siguiente; no se guardan fechas distintas a las mostradas.
        Periodo vigente = Periodo.siguiente(c.anterior() == null ? null : c.anterior().periodo(),
                LocalDate.now(reloj), c.plan().duracion());
        if (!vigente.equals(c.periodo())) {
            throw cambio();
        }
        String detalle = c.socio().nombre() + " (núm. " + c.socio().numero() + "), " + c.plan().nombre() + ", "
                + c.plan().precio() + " en " + forma.toString().toLowerCase() + ", vence el "
                + FECHA.format(c.periodo().vence());
        return cobros.cobrar(sesion.idNegocio(), c, forma,
                new Movimiento(actor.id(), Permiso.COBRAR, "Membresía cobrada", detalle)).orElseThrow(CobroServicio::cambio);
    }

    public List<Cobro> recientes() {
        sesion.exigir(Permiso.GESTIONAR_PAGOS);
        return cobros.recientes(sesion.idNegocio(), LIMITE);
    }

    public Ingresos ingresos() {
        sesion.exigir(Permiso.GESTIONAR_PAGOS);
        LocalDate hoy = LocalDate.now(reloj);
        return new Ingresos(totalDelDia(hoy), totalDelDia(hoy.minusDays(1)));
    }

    private Dinero totalDelDia(LocalDate dia) {
        return cobros.total(sesion.idNegocio(), dia.atStartOfDay(reloj.getZone()).toInstant(),
                dia.plusDays(1).atStartOfDay(reloj.getZone()).toInstant());
    }

    public void cancelar(Cobro cobro, String motivo) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_PAGOS);
        String limpio = motivo == null ? "" : motivo.strip();
        if (limpio.isEmpty() || limpio.length() > 200) {
            throw new ValidacionException("Escribe el motivo de la cancelación (máximo 200 caracteres).");
        }
        if (!cobros.cancelar(sesion.idNegocio(), cobro, limpio, new Movimiento(actor.id(), Permiso.GESTIONAR_PAGOS,
                "Cobro cancelado", "Folio " + cobro.folio() + ", " + cobro.socio() + ", " + cobro.total()
                        + ". Motivo: " + limpio))) {
            throw new ValidacionException("No se canceló. Ya estaba cancelado, o el socio tiene un pago posterior "
                    + "y ese debe cancelarse primero.");
        }
    }

    private static ValidacionException cambio() {
        return new ValidacionException("No se cobró nada: cambió el socio, el plan o la fecha. "
                + "Cierra esta ventana y vuelve a abrir el cobro.");
    }
}
