package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import mx.gestiongym.Composicion;
import mx.gestiongym.aplicacion.Entrada.Resultado;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.CobroRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.PlanRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.VisitaRepositorioSqlite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisitasTest {

    private static final String CLAVE = "gimnasio-2026";
    private static final Dinero PRECIO = Dinero.leer("50");

    @TempDir Path carpeta;
    private Servicios.DeSesion admin;
    private Servicios.DeSesion empleado;
    private BaseDatos base;
    private Socio ana;

    @BeforeEach
    void preparar() throws Exception {
        var servicios = Composicion.abrir(carpeta);
        base = new BaseDatos(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        var acceso = servicios.accesoDe().apply(negocio);
        admin = servicios.sesionDe().apply(negocio,
                acceso.crearAdministrador("Laura", "laura", CLAVE, CLAVE).autenticado());
        admin.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        empleado = servicios.sesionDe().apply(negocio, acceso.entrar("pedro", CLAVE));
        admin.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        ana = admin.socios().registrar(new DatosSocio("Ana", "+52 55 1234 5678", null, null));
    }

    private static Clock reloj(String momento) {
        ZoneId zona = ZoneId.systemDefault();
        return Clock.fixed(LocalDateTime.parse(momento).atZone(zona).toInstant(), zona);
    }

    private VisitaServicio visitas(String momento) {
        return new VisitaServicio(new VisitaRepositorioSqlite(base), empleado.sesion(), reloj(momento));
    }

    private void pagar(Socio socio, String dia) {
        var cobros = new CobroServicio(new CobroRepositorioSqlite(base), new PlanRepositorioSqlite(base),
                empleado.sesion(), reloj(dia + "T08:00"));
        cobros.cobrar(cobros.cotizar(socio).getFirst(), FormaPago.EFECTIVO);
    }

    private Resultado entrar(String momento, String dato) {
        return visitas(momento).registrar(dato).resultado();
    }

    @Test
    void entraConSuNumeroOConSuTelefonoConOSinLada() {
        pagar(ana, "2026-01-05");
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-05T09:00", " 001 "));
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-06T09:00", "55 1234-5678"));
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-07T09:00", "525512345678"));
        Visita visita = visitas("2026-01-07T10:00").deHoy().getFirst();
        assertEquals("Ana", visita.nombre());
        assertEquals("Pedro", visita.registro());
        assertFalse(visita.suelta());
    }

    @Test
    void unDatoIncompletoOAmbiguoNoRegistraNiRevelaANadie() {
        admin.socios().registrar(new DatosSocio("Beto", "5512345678", null, null));
        assertEquals(new Entrada(Resultado.VARIOS, null), visitas("2026-01-05T09:00").registrar("5512345678"));
        assertEquals(new Entrada(Resultado.NO_ENCONTRADO, null), visitas("2026-01-05T09:00").registrar("12345678"));
        assertEquals(Resultado.NO_ENCONTRADO, entrar("2026-01-05T09:00", "99"));
        for (String malo : new String[] {null, " ", "Ana", "1a", "--"}) {
            assertThrows(ValidacionException.class, () -> entrar("2026-01-05T09:00", malo));
        }
        assertTrue(visitas("2026-01-05T09:00").deHoy().isEmpty());
    }

    @Test
    void sinPagarNoEntraYElDiaQueVenceTodaviaSi() {
        assertEquals(Resultado.NO_PAGADO, entrar("2026-01-05T07:00", "1"));
        pagar(ana, "2026-01-05");
        assertEquals(Resultado.REGISTRADA, entrar("2026-02-05T22:00", "1"));
        assertEquals(Resultado.NO_PAGADO, entrar("2026-02-06T06:00", "1"));
        assertTrue(visitas("2026-02-06T07:00").deHoy().isEmpty());
        admin.socios().cambiarEstado(admin.socios().buscar("ana", true).getFirst(), false);
        assertEquals(Resultado.NO_ENCONTRADO, entrar("2026-02-05T23:00", "1"), "dado de baja");
    }

    @Test
    void dosRegistrosSeguidosCuentanUnaVezPeroPuedeVolverAEntrar() {
        pagar(ana, "2026-01-05");
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-05T09:00", "1"));
        assertEquals(Resultado.REPETIDA, entrar("2026-01-05T09:09", "1"));
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-05T09:10", "1"));
        assertEquals(2, visitas("2026-01-05T10:00").deHoy().size());
    }

    @Test
    void unaVisitaConLaHoraAdelantadaNoBloqueaLasSiguientes() {
        pagar(ana, "2026-01-05");
        entrar("2026-01-20T09:00", "1"); // El reloj de Windows estaba mal y después se corrigió.
        assertEquals(Resultado.REGISTRADA, entrar("2026-01-06T09:00", "1"));
        assertEquals(Resultado.REPETIDA, entrar("2026-01-06T09:05", "1"));
    }

    @Test
    void laVisitaSueltaSeCobraYApareceEnPagosConSuFolio() {
        assertTrue(empleado.visitas().precioSuelta().isEmpty());
        assertThrows(ValidacionException.class,
                () -> empleado.visitas().cobrarSuelta("Luis", PRECIO, FormaPago.EFECTIVO), "sin precio definido");
        admin.visitas().cambiarPrecioSuelta(PRECIO);
        assertThrows(ValidacionException.class, () -> empleado.visitas().cobrarSuelta("Luis", PRECIO, null));
        pagar(ana, LocalDate.now().toString());
        Cobro cobro = empleado.visitas().cobrarSuelta(" ", PRECIO, FormaPago.TRANSFERENCIA);
        assertEquals(2, cobro.folio());
        assertEquals("Visitante", cobro.socio());
        assertEquals("Visita suelta", cobro.concepto());
        assertNull(cobro.vence());
        assertEquals(List.of(cobro), admin.cobros().recientes().subList(0, 1));
        assertTrue(admin.bitacora().recientes().getFirst().detalle().startsWith("Folio 2, Visitante, $50.00"));
        assertTrue(empleado.visitas().deHoy().getFirst().suelta());

        admin.visitas().cambiarPrecioSuelta(Dinero.leer("60"));
        assertThrows(ValidacionException.class,
                () -> empleado.visitas().cobrarSuelta("Luis", PRECIO, FormaPago.EFECTIVO), "precio anterior");
        assertEquals(1, empleado.visitas().deHoy().size());
    }

    @Test
    void alCancelarUnaVisitaSueltaDejaDeContarEnVisitasEIngresos() {
        admin.visitas().cambiarPrecioSuelta(PRECIO);
        Cobro cobro = empleado.visitas().cobrarSuelta("Luis", PRECIO, FormaPago.EFECTIVO);
        empleado.visitas().cobrarSuelta("Eva", PRECIO, FormaPago.EFECTIVO);
        assertEquals(Dinero.leer("100"), admin.cobros().ingresos().hoy());
        assertEquals(2, empleado.visitas().resumen().hoy());
        admin.cobros().cancelar(cobro, "Se equivocó");
        assertEquals(Dinero.leer("50"), admin.cobros().ingresos().hoy());
        assertEquals(new Dinero(0), admin.cobros().ingresos().ayer());
        assertEquals(1, empleado.visitas().resumen().hoy());
        assertEquals(List.of("Eva"), empleado.visitas().deHoy().stream().map(Visita::nombre).toList());
    }

    @Test
    void laSemanaEmpiezaElLunesYElLunesRecuerdaElDomingo() {
        pagar(ana, "2026-01-01");
        entrar("2026-01-04T23:59", "1"); // Domingo.
        entrar("2026-01-05T00:20", "1"); // Lunes.
        entrar("2026-01-05T18:00", "1");
        entrar("2026-01-11T09:00", "1"); // Domingo siguiente.
        assertEquals(new ResumenVisitas(2, 1, List.of(2, 0, 0, 0, 0, 0, 1)), visitas("2026-01-05T20:00").resumen());
        assertEquals(new ResumenVisitas(1, 0, List.of(2, 0, 0, 0, 0, 0, 1)), visitas("2026-01-11T20:00").resumen());
    }

    @Test
    void elEmpleadoRegistraYCobraPeroNoCambiaElPrecioNiVeIngresos() {
        assertThrows(AccesoDenegadoException.class, () -> empleado.visitas().cambiarPrecioSuelta(PRECIO));
        assertThrows(AccesoDenegadoException.class, () -> empleado.cobros().ingresos());
        assertThrows(ValidacionException.class, () -> admin.visitas().cambiarPrecioSuelta(new Dinero(0)));
    }

    @Test
    void elReporteSumaSoloElPeriodoSinLoCancelado() throws Exception {
        pagar(ana, "2026-01-05");
        // La fecha del cobro es la real; aquí se simula para probar los límites del periodo.
        try (var c = base.conectar(); var q = c.createStatement()) {
            q.executeUpdate("DROP TRIGGER pagos_sin_cambios");
            q.executeUpdate("UPDATE pagos SET cobrado_utc = '" + reloj("2026-01-05T00:00").instant() + "'");
        }
        entrar("2026-01-05T09:00", "1");
        entrar("2026-01-06T19:59", "1");
        entrar("2026-01-07T09:00", "1"); // Fuera del periodo.
        var dia5 = LocalDate.parse("2026-01-05");
        Reporte enero = admin.reportes().consultar(dia5, dia5.plusDays(1));
        assertEquals(Dinero.leer("450"), enero.ingresos());
        assertEquals(1, enero.cobros());
        assertEquals(List.of(new Reporte.Parte("Mensual", 45000)), enero.porConcepto());
        assertEquals(List.of(new Reporte.Parte("Efectivo", 45000)), enero.porForma());
        assertEquals(List.of(new Reporte.Parte("Pedro", 45000)), enero.porEmpleado());
        assertEquals(List.of(new Reporte.Parte("Ana", 2)), enero.masConstantes());
        assertEquals(2, enero.visitasSocios());
        assertEquals(1, enero.porHora().get(9));
        assertEquals(1, enero.porHora().get(19));
        assertEquals(new Dinero(0), admin.reportes().consultar(dia5.minusDays(3), dia5.minusDays(1)).ingresos());

        admin.visitas().cambiarPrecioSuelta(PRECIO);
        Cobro cobro = empleado.visitas().cobrarSuelta("Luis", PRECIO, FormaPago.TRANSFERENCIA);
        LocalDate hoy = LocalDate.now();
        assertEquals(1, admin.reportes().consultar(hoy, hoy).visitasSueltas());
        admin.cobros().cancelar(cobro, "error");
        Reporte sinNada = admin.reportes().consultar(hoy, hoy);
        assertEquals(new Dinero(0), sinNada.ingresos());
        assertEquals(0, sinNada.cobros() + sinNada.visitasSueltas());
        assertTrue(sinNada.porForma().isEmpty());

        assertThrows(ValidacionException.class, () -> admin.reportes().consultar(hoy, hoy.minusDays(1)));
        assertThrows(AccesoDenegadoException.class, () -> empleado.reportes().consultar(hoy, hoy));
    }

    @Test
    void laBaseNoDejaAlterarVisitasYSiFallaNoCobra() throws Exception {
        pagar(ana, "2026-01-05");
        entrar("2026-01-05T09:00", "1");
        admin.visitas().cambiarPrecioSuelta(PRECIO);
        try (var c = base.conectar(); var q = c.createStatement()) {
            for (String sql : List.of("DELETE FROM visitas", "UPDATE visitas SET dia = '2030-01-01'")) {
                assertThrows(SQLException.class, () -> q.executeUpdate(sql), sql);
            }
            q.executeUpdate("CREATE TRIGGER falla BEFORE INSERT ON visitas BEGIN SELECT RAISE(ABORT, 'falla'); END");
        }
        assertThrows(DatosException.class, () -> empleado.visitas().cobrarSuelta("Luis", PRECIO, FormaPago.EFECTIVO));
        assertEquals(1, admin.cobros().recientes().size());
    }
}
