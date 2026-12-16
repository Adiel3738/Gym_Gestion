package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.time.LocalDate;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EliminarSociosTest {

    private static final String CLAVE = "gimnasio-2026";
    private static final LocalDate HOY = LocalDate.now();

    @TempDir Path carpeta;
    private Servicios servicios;
    private Servicios.DeSesion admin;
    private Servicios.DeSesion empleado;

    @BeforeEach
    void preparar() throws Exception {
        servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        var acceso = servicios.accesoDe().apply(negocio);
        admin = servicios.sesionDe().apply(negocio,
                acceso.crearAdministrador("Laura", "laura", CLAVE, CLAVE).autenticado());
        admin.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        empleado = servicios.sesionDe().apply(negocio, acceso.entrar("pedro", CLAVE));
        admin.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        Socio ana = admin.socios().registrar(new DatosSocio("Ana", "5512345678", "ana@example.com", "Alergia"));
        Socio luis = admin.socios().registrar(new DatosSocio("Luis", null, null, null));
        admin.socios().cambiarEstado(luis, false);
        admin.cobros().cobrar(admin.cobros().cotizar(ana).getFirst(), FormaPago.EFECTIVO);
        assertEquals(Resultado.REGISTRADA, admin.visitas().registrar("1").resultado());
    }

    private String leer(String sql) throws Exception {
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + carpeta.resolve("gimnasio.db"));
             var s = c.createStatement(); var r = s.executeQuery(sql)) {
            return r.getString(1);
        }
    }

    private List<Path> copiasAntesDeEliminar() throws Exception {
        try (var archivos = Files.walk(carpeta)) {
            return archivos.filter(a -> a.getFileName().toString().contains("antes-de-eliminar")).toList();
        }
    }

    @Test
    void desaparecenDeTodoMenosDeLosCobros() throws Exception {
        assertEquals(2, admin.socios().contarPorEliminar(), "también cuenta al que está de baja");
        var antes = admin.reportes().consultar(HOY, HOY);
        admin.socios().eliminarTodos(2, CLAVE);

        assertEquals(List.of(), admin.socios().buscar("", true));
        assertEquals(0, admin.socios().contarPorEliminar());
        var resumen = admin.socios().resumen();
        assertEquals(0, resumen.activos());
        assertTrue(resumen.recientes().isEmpty() && resumen.porVencer().isEmpty());
        assertEquals(0, admin.socios().reporteAltas(HOY, HOY).total());
        assertEquals(List.of(), admin.visitas().deHoy());
        assertEquals(List.of(), admin.visitas().buscar("ana"));
        for (String dato : List.of("1", "5512345678", "Ana")) {
            assertEquals(Resultado.NO_ENCONTRADO, admin.visitas().registrar(dato).resultado(), dato);
        }
        var despues = admin.reportes().consultar(HOY, HOY);
        assertEquals(antes.ingresos(), despues.ingresos());

        var cobro = admin.cobros().recientes().getFirst();
        assertEquals("Ana", cobro.socio());
        admin.cobros().cancelar(cobro, "Se cobró por error");
        assertEquals(Dinero.leer("450").centavos(), antes.ingresos().centavos());
        assertEquals(0, admin.reportes().consultar(HOY, HOY).ingresos().centavos(), "un cobro aún se puede cancelar");
        assertEquals("0", leer("SELECT COUNT(*) FROM socios WHERE telefono IS NOT NULL OR correo IS NOT NULL "
                + "OR observaciones IS NOT NULL OR telefono_busqueda <> ''"), "solo queda el nombre");
        assertEquals("2 socios", leer("SELECT detalle FROM auditoria WHERE accion = 'Todos los socios eliminados'"));
        assertEquals("2", leer("SELECT COUNT(DISTINCT id_registro) FROM cola_web WHERE tabla = 'socios' "
                + "AND json_extract(datos, '$.eliminado_utc') IS NOT NULL"), "la web también se entera");
    }

    @Test
    void losNumerosQuedanLibresYSePuedeRepetirLaOperacion() throws Exception {
        admin.socios().eliminarTodos(2, CLAVE);
        assertEquals(1, admin.socios().registrar(new DatosSocio("Eva", null, null, null)).numero());
        var vista = admin.importacion().revisar("Nombre\tNúmero\tTeléfono\nAna\t2\t5512345678");
        assertEquals(1, vista.porImportar().size(), "Ana ya no cuenta como repetida");
        admin.importacion().importar(vista);
        assertEquals(List.of(2, 1), admin.socios().buscar("", true).stream().map(Socio::numero).toList());
        admin.socios().eliminarTodos(2, CLAVE);
        assertEquals("4", leer("SELECT COUNT(DISTINCT numero) FROM socios"));
        assertEquals(1, admin.socios().registrar(new DatosSocio("Eva", null, null, null)).numero());
    }

    @Test
    void soloElAdministradorConSuContrasenaYSiNadaCambio() throws Exception {
        assertThrows(AccesoDenegadoException.class, () -> empleado.socios().contarPorEliminar());
        assertThrows(AccesoDenegadoException.class, () -> empleado.socios().eliminarTodos(2, CLAVE));
        assertThrows(ValidacionException.class, () -> admin.socios().eliminarTodos(2, "equivocada-2026"));
        assertTrue(copiasAntesDeEliminar().isEmpty());
        assertThrows(ValidacionException.class, () -> admin.socios().eliminarTodos(1, CLAVE));
        assertEquals(2, admin.socios().buscar("", true).size());
    }

    @Test
    void sinCopiaPreviaNoSeEliminaANadie() throws Exception {
        Path respaldos = carpeta.resolve("respaldos");
        if (Files.exists(respaldos)) {
            try (var archivos = Files.list(respaldos)) {
                for (Path a : archivos.toList()) {
                    Files.delete(a);
                }
            }
            Files.delete(respaldos);
        }
        Files.writeString(respaldos, "ocupa el lugar de la carpeta");
        assertThrows(DatosException.class, () -> admin.socios().eliminarTodos(2, CLAVE));
        assertEquals(2, admin.socios().buscar("", true).size());
    }

    @Test
    void laCopiaPreviaLosRecuperaCompletos() throws Exception {
        admin.socios().eliminarTodos(2, CLAVE);
        Path copia = copiasAntesDeEliminar().getFirst();
        assertEquals(2, admin.respaldos().revisar(copia).socios());
        admin.respaldos().restaurar(copia, CLAVE);
        var ana = admin.socios().buscar("ana", true).getFirst();
        assertEquals(1, ana.numero());
        assertEquals("5512345678", ana.telefono());
        assertTrue(ana.pagado(HOY));
        assertEquals(1, admin.visitas().deHoy().size());
        servicios.respaldos().cerrar();
    }

    @Test
    void variosMilesTardanPoco() throws Exception {
        var lista = new StringBuilder("Nombre\n");
        for (int i = 0; i < 4900; i++) {
            lista.append("Socio ").append((char) ('a' + i % 26)).append((char) ('a' + i / 26 % 26))
                    .append((char) ('a' + i / 676)).append('\n');
        }
        admin.importacion().importar(admin.importacion().revisar(lista.toString()));
        Instant inicio = Instant.now();
        admin.socios().eliminarTodos(4902, CLAVE);
        long ms = java.time.Duration.between(inicio, Instant.now()).toMillis();
        System.out.println("ELIMINAR 4902: " + ms + " ms");
        assertTrue(ms < 10_000, ms + " ms");
        assertEquals(0, admin.socios().contarPorEliminar());
    }
}
