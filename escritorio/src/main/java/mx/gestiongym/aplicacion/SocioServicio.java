package mx.gestiongym.aplicacion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

public class SocioServicio {

    public static final int LIMITE = 200;
    public static final int DIAS_POR_VENCER = 7;

    private final SocioRepositorio socios;
    private final Sesion sesion;

    public SocioServicio(SocioRepositorio socios, Sesion sesion) {
        this.socios = socios;
        this.sesion = sesion;
    }

    public List<Socio> buscar(String texto, boolean incluirInactivos) {
        sesion.exigir(Permiso.ATENDER_SOCIOS);
        return socios.buscar(sesion.idNegocio(), texto == null ? "" : texto, incluirInactivos, LIMITE);
    }

    /** Resumen con la semana en curso, que empieza el lunes. */
    public ResumenSocios resumen() {
        sesion.exigir(Permiso.ATENDER_SOCIOS);
        LocalDate hoy = LocalDate.now();
        var lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return socios.resumen(sesion.idNegocio(), lunes.atStartOfDay(ZoneId.systemDefault()).toInstant(), 3,
                hoy, hoy.plusDays(DIAS_POR_VENCER));
    }

    public ReporteAltas reporteAltas(LocalDate desde, LocalDate hasta) {
        sesion.exigir(Permiso.VER_REPORTES);
        if (desde == null || hasta == null || hasta.isBefore(desde) || hasta.equals(LocalDate.MAX)) {
            throw new ValidacionException("Selecciona un periodo válido; la fecha final debe ser igual o posterior a la inicial.");
        }
        ZoneId zona = ZoneId.systemDefault();
        return socios.reporteAltas(sesion.idNegocio(), desde.atStartOfDay(zona).toInstant(),
                hasta.plusDays(1).atStartOfDay(zona).toInstant());
    }

    public Socio registrar(DatosSocio datos) {
        Usuario actor = sesion.exigir(Permiso.ATENDER_SOCIOS);
        return socios.crear(sesion.idNegocio(), datos,
                new Movimiento(actor.id(), Permiso.ATENDER_SOCIOS, "Socio registrado", datos.nombre()));
    }

    public void editar(Socio leido, DatosSocio datos) {
        Usuario actor = sesion.exigir(Permiso.ATENDER_SOCIOS);
        String detalle = new Cambios().agregar("nombre", leido.nombre(), datos.nombre())
                .agregar("teléfono", leido.telefono(), datos.telefono())
                .agregar("correo", leido.correo(), datos.correo())
                .agregar("observaciones", leido.observaciones(), datos.observaciones()).texto();
        if (!detalle.isEmpty()) {
            comprobar(socios.actualizar(sesion.idNegocio(), leido, datos,
                    new Movimiento(actor.id(), Permiso.ATENDER_SOCIOS, "Socio editado", describir(leido) + ": " + detalle)));
        }
    }

    public void cambiarEstado(Socio leido, boolean activo) {
        Usuario actor = sesion.exigir(Permiso.CAMBIAR_ESTADO_SOCIOS);
        comprobar(socios.cambiarEstado(sesion.idNegocio(), leido, activo,
                new Movimiento(actor.id(), Permiso.CAMBIAR_ESTADO_SOCIOS,
                        activo ? "Socio reactivado" : "Socio dado de baja", describir(leido))));
    }

    private static String describir(Socio socio) {
        return socio.nombre() + " (núm. " + socio.numero() + ")";
    }

    private static void comprobar(boolean guardado) {
        if (!guardado) {
            throw new ValidacionException("Alguien más cambió a este socio y no se guardó nada. "
                    + "Cierra esta ventana, revisa los datos actuales y vuelve a intentarlo.");
        }
    }
}
