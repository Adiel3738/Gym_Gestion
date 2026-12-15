package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Periodo;
import mx.gestiongym.dominio.Plan;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.CobroRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.PlanRepositorioSqlite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

class MembresiasTest {

    private static final String CLAVE = "gimnasio-2026";

    @TempDir Path carpeta;
    private Servicios servicios;
    private Negocio negocio;
    private Servicios.DeSesion admin;
    private Servicios.DeSesion empleado;
    private Socio ana;

    @BeforeEach
    void preparar() throws Exception {
        servicios = Composicion.abrir(carpeta);
        negocio = servicios.negocios().crear("Gym");
        var acceso = servicios.accesoDe().apply(negocio);
        admin = servicios.sesionDe().apply(negocio,
                acceso.crearAdministrador("Laura", "laura", CLAVE, CLAVE).autenticado());
        admin.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        empleado = servicios.sesionDe().apply(negocio, acceso.entrar("pedro", CLAVE));
        admin.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        ana = admin.socios().registrar(new DatosSocio("Ana", null, null, null));
    }

    /** Servicio de cobro que cree estar en otro día. */
    private CobroServicio enFecha(String dia) {
        var zona = ZoneId.systemDefault();
        BaseDatos base = assertDoesNotThrow(() -> new BaseDatos(carpeta));
        return new CobroServicio(new CobroRepositorioSqlite(base), new PlanRepositorioSqlite(base), empleado.sesion(),
                Clock.fixed(LocalDate.parse(dia).atTime(12, 0).atZone(zona).toInstant(), zona));
    }

    private Periodo cobrar(String dia) {
        var servicio = enFecha(dia);
        Cotizacion c = servicio.cotizar(ana).getFirst();
        servicio.cobrar(c, FormaPago.EFECTIVO);
        return c.periodo();
    }

    private static void comprobar(Periodo periodo, String inicio, String vence) {
        assertEquals(LocalDate.parse(inicio), periodo.inicio());
        assertEquals(LocalDate.parse(vence), periodo.vence());
    }

    private static String rechaza(Executable accion) {
        return assertThrows(ValidacionException.class, accion).getMessage();
    }

    private Plan plan() {
        return admin.planes().listar().getFirst();
    }

    private Socio leerAna() {
        return admin.socios().buscar("ana", true).getFirst();
    }

    @Test
    void venceElMismoDiaYConservaLosDiasRestantes() {
        comprobar(cobrar("2026-01-15"), "2026-01-15", "2026-02-15");
        comprobar(cobrar("2026-02-10"), "2026-02-15", "2026-03-15"); // Antes de vencer.
        comprobar(cobrar("2026-03-15"), "2026-03-15", "2026-04-15"); // El mismo día.
        comprobar(cobrar("2026-04-16"), "2026-04-16", "2026-05-16"); // Un día tarde.
    }

    @Test
    void elFinDeMesRecuperaSuDiaOriginal() {
        comprobar(cobrar("2027-01-31"), "2027-01-31", "2027-02-28");
        comprobar(cobrar("2027-02-28"), "2027-02-28", "2027-03-31");
        comprobar(cobrar("2027-03-31"), "2027-03-31", "2027-04-30");
        comprobar(Periodo.siguiente(null, LocalDate.parse("2028-02-29"), Duracion.UN_ANO), "2028-02-29", "2029-02-28");
        comprobar(Periodo.siguiente(null, LocalDate.parse("2026-11-30"), Duracion.TRES_MESES), "2026-11-30", "2027-02-28");
    }

    @Test
    void semanaYQuincenaVencenPorDiasYSeCombinanConElMes() {
        Periodo semana = Periodo.siguiente(null, LocalDate.parse("2026-12-28"), Duracion.UNA_SEMANA);
        comprobar(semana, "2026-12-28", "2027-01-04");
        Periodo quincena = Periodo.siguiente(semana, LocalDate.parse("2027-01-02"), Duracion.UNA_QUINCENA);
        comprobar(quincena, "2027-01-04", "2027-01-19");
        comprobar(Periodo.siguiente(quincena, LocalDate.parse("2027-01-19"), Duracion.UN_MES), "2027-01-19", "2027-02-19");
        comprobar(Periodo.siguiente(quincena, LocalDate.parse("2027-01-20"), Duracion.UNA_SEMANA), "2027-01-20", "2027-01-27");
    }

    @Test
    void cadaDuracionSeGuardaYSeMuestraDeMenorAMayor() {
        for (Duracion d : Duracion.values()) {
            if (d != Duracion.UN_MES) {
                admin.planes().crear(new DatosPlan("Plan " + d, Dinero.leer("100"), d));
            }
        }
        assertEquals(List.of(Duracion.values()), admin.planes().listar().stream().map(Plan::duracion).toList());
        admin.planes().editar(plan(), new DatosPlan("Semanal", Dinero.leer("150"), Duracion.UNA_QUINCENA));
        assertEquals(Duracion.UNA_QUINCENA, plan().duracion());
    }

    @Test
    void puedeEntrarElDiaQueVenceYNoElSiguiente() {
        assertFalse(leerAna().pagado(LocalDate.parse("2026-01-15")));
        cobrar("2026-01-15");
        assertTrue(leerAna().pagado(LocalDate.parse("2026-02-15")));
        assertFalse(leerAna().pagado(LocalDate.parse("2026-02-16")));
    }

    @Test
    void elDineroNoPierdeCentavosNiConfundeLaComa() {
        assertEquals(45050, Dinero.leer(" 450.5 ").centavos());
        assertEquals(120000, Dinero.leer("$1,200.00").centavos());
        assertEquals("$1,200.05", new Dinero(120005).toString());
        for (String malo : List.of("", "450,50", "-5", "1e3", "12.345", "1,20", "gratis")) {
            rechaza(() -> Dinero.leer(malo));
        }
        rechaza(() -> new DatosPlan("Gratis", Dinero.leer("0"), Duracion.UN_MES));
    }

    @Test
    void elPagoGuardaPlanTotalFormaYQuienCobro() {
        var servicio = empleado.cobros();
        Cobro cobro = servicio.cobrar(servicio.cotizar(ana).getFirst(), FormaPago.TRANSFERENCIA);
        assertEquals(1, cobro.folio());
        assertEquals("Pedro", cobro.cobro());
        assertEquals(List.of(cobro), admin.cobros().recientes());
        assertEquals(new Dinero(45000), cobro.total());
        assertEquals(FormaPago.TRANSFERENCIA, cobro.forma());
        Evento evento = admin.bitacora().recientes().getFirst();
        assertEquals("Membresía cobrada", evento.accion());
        assertTrue(evento.detalle().startsWith("Folio 1, Ana (núm. 1), Mensual, $450.00 en transferencia"));
        assertEquals(2, servicio.cobrar(servicio.cotizar(ana).getFirst(), FormaPago.EFECTIVO).folio());
    }

    @Test
    void exigePlanYFormaDePago() {
        var c = empleado.cobros().cotizar(ana).getFirst();
        assertTrue(rechaza(() -> empleado.cobros().cobrar(c, null)).contains("forma de pago"));
        assertTrue(rechaza(() -> empleado.cobros().cobrar(null, FormaPago.EFECTIVO)).contains("plan"));
        assertTrue(admin.cobros().recientes().isEmpty());
    }

    @Test
    void noCobraDosVecesNiConDatosAnteriores() {
        var servicio = empleado.cobros();
        Cotizacion primera = servicio.cotizar(ana).getFirst();
        servicio.cobrar(primera, FormaPago.EFECTIVO);
        rechaza(() -> servicio.cobrar(primera, FormaPago.EFECTIVO)); // Dos personas cobrando a la vez.

        Cotizacion precioViejo = servicio.cotizar(ana).getFirst();
        admin.planes().editar(plan(), new DatosPlan("Mensual", Dinero.leer("500"), Duracion.UN_MES));
        rechaza(() -> servicio.cobrar(precioViejo, FormaPago.EFECTIVO));

        Cotizacion deBaja = servicio.cotizar(ana).getFirst();
        admin.socios().cambiarEstado(leerAna(), false);
        rechaza(() -> servicio.cobrar(deBaja, FormaPago.EFECTIVO));

        assertEquals(1, admin.cobros().recientes().size());
        assertEquals(new Dinero(45000), admin.cobros().recientes().getFirst().total(), "lo pagado conserva su precio");
    }

    @Test
    void unaHojaAbiertaHastaElDiaSiguienteNoCobraFechasViejas() {
        Cotizacion ayer = enFecha("2026-01-15").cotizar(ana).getFirst();
        rechaza(() -> enFecha("2026-01-16").cobrar(ayer, FormaPago.EFECTIVO));
    }

    @Test
    void soloSeCancelaElUltimoPagoConMotivoYUnaVez() {
        cobrar("2026-01-15");
        cobrar("2026-01-20");
        List<Cobro> cobros = admin.cobros().recientes();
        Cobro ultimo = cobros.getFirst();
        Cobro anterior = cobros.getLast();
        rechaza(() -> admin.cobros().cancelar(ultimo, "  "));
        rechaza(() -> admin.cobros().cancelar(anterior, "error"));
        admin.cobros().cancelar(ultimo, "Se cobró dos veces");
        assertEquals(LocalDate.parse("2026-02-15"), leerAna().pagadoHasta());
        rechaza(() -> admin.cobros().cancelar(ultimo, "otra vez"));
        admin.cobros().cancelar(anterior, "error");
        assertNull(leerAna().pagadoHasta());
        assertEquals("Se cobró dos veces", admin.cobros().recientes().getFirst().motivoCancelacion());
        comprobar(cobrar("2026-01-21"), "2026-01-21", "2026-02-21");
        assertEquals(3, admin.cobros().recientes().getFirst().folio(), "un folio cancelado no se reutiliza");
    }

    @Test
    void elEmpleadoCobraPeroNoCambiaPreciosNiCancela() {
        cobrar("2026-01-15");
        Cobro cobro = admin.cobros().recientes().getFirst();
        Plan plan = plan();
        assertThrows(AccesoDenegadoException.class, () -> empleado.cobros().cancelar(cobro, "x"));
        assertThrows(AccesoDenegadoException.class, () -> empleado.cobros().recientes());
        assertThrows(AccesoDenegadoException.class, () -> empleado.planes().listar());
        assertThrows(AccesoDenegadoException.class, () -> empleado.planes().crear(plan.datos()));
        assertThrows(AccesoDenegadoException.class, () -> empleado.planes().editar(plan, plan.datos()));
        assertThrows(AccesoDenegadoException.class, () -> empleado.planes().cambiarEstado(plan, false));
    }

    @Test
    void losPlanesNoSeRepitenYUnoInactivoNoSeOfrece() {
        rechaza(() -> admin.planes().crear(new DatosPlan(" mensual ", Dinero.leer("1"), Duracion.UN_MES)));
        Plan leido = plan();
        admin.planes().cambiarEstado(leido, false);
        assertTrue(empleado.cobros().cotizar(ana).isEmpty());
        rechaza(() -> admin.planes().editar(leido, new DatosPlan("Otro", Dinero.leer("1"), Duracion.UN_MES)));
        admin.planes().cambiarEstado(plan(), true);
        assertEquals(1, empleado.cobros().cotizar(ana).size());
    }

    @Test
    void avisaQuienEstaPorVencerSinContarRenovados() {
        Socio beto = admin.socios().registrar(new DatosSocio("Beto", null, null, null));
        cobrar(LocalDate.now().minusMonths(1).plusDays(3).toString());
        empleado.cobros().cobrar(empleado.cobros().cotizar(beto).getFirst(), FormaPago.EFECTIVO);
        assertEquals(List.of("Ana"), empleado.socios().resumen().porVencer().stream().map(Socio::nombre).toList());
        empleado.cobros().cobrar(empleado.cobros().cotizar(ana).getFirst(), FormaPago.EFECTIVO);
        assertTrue(empleado.socios().resumen().porVencer().isEmpty());
    }

    @Test
    void laBaseNoDejaAlterarPagosYSiFallaNoGuardaNada() throws Exception {
        cobrar("2026-01-15");
        try (var c = new BaseDatos(carpeta).conectar(); var q = c.createStatement()) {
            for (String sql : List.of("DELETE FROM pagos", "UPDATE pagos SET total_centavos = 1",
                    "UPDATE pagos SET forma = 'TRANSFERENCIA'", "DELETE FROM membresias",
                    "UPDATE membresias SET vence = '2030-01-01'")) {
                assertThrows(SQLException.class, () -> q.executeUpdate(sql), sql);
            }
            q.executeUpdate("CREATE TRIGGER falla BEFORE INSERT ON membresias BEGIN SELECT RAISE(ABORT, 'falla'); END");
        }
        assertThrows(DatosException.class, () -> cobrar("2026-01-20"));
        assertEquals(1, admin.cobros().recientes().size());
    }
}
