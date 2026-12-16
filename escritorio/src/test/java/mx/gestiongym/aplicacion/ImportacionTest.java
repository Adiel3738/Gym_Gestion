package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.Charset;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import mx.gestiongym.Composicion;
import mx.gestiongym.aplicacion.VistaPrevia.Estado;
import mx.gestiongym.aplicacion.VistaPrevia.Renglon;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImportacionTest {

    private static final String CLAVE = "gimnasio-2026";
    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);

    @TempDir Path carpeta;
    private Negocio negocio;
    private Servicios servicios;
    private Servicios.DeSesion admin;

    @BeforeEach
    void preparar() throws Exception {
        servicios = Composicion.abrir(carpeta);
        negocio = servicios.negocios().crear("Gym");
        admin = servicios.sesionDe().apply(negocio, servicios.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", CLAVE, CLAVE).autenticado());
    }

    private static ListaSocios.Leido uno(String renglon) {
        var leidos = ListaSocios.leer(renglon, HOY);
        assertEquals(1, leidos.size(), renglon);
        return leidos.getFirst();
    }

    private static void comprobar(String renglon, String nombre, String telefono, String vence) {
        var l = uno(renglon);
        assertNull(l.error, renglon);
        assertEquals(nombre, l.nombre, renglon);
        assertEquals(telefono, l.telefono, renglon);
        assertEquals(vence == null ? null : LocalDate.parse(vence), l.vence, renglon);
    }

    @Test
    void entiendeRenglonesComoLosDeWhatsApp() {
        comprobar("Ana López 55 1234 5678 vence 20/12/2026", "Ana López", "55 1234 5678", "2026-12-20");
        comprobar("1. Luis Pérez - 5587654321 - 15 de enero", "Luis Pérez", "5587654321", "2027-01-15");
        comprobar("✅ María de la Luz Núñez +52 1 55 1111 2222 (pagado hasta el 3/1/27)", "María de la Luz Núñez",
                "+52 1 55 1111 2222", "2027-01-03");
        comprobar("[14/12/26, 9:05:11 p.m.] Recepción: Juan Soto, 5533334444, 31-dic-2026", "Juan Soto", "5533334444",
                "2026-12-31");
        comprobar("14/12/2026, 9:05 p. m. - Recepción: Eva Mar 5533334445", "Eva Mar", "5533334445", null);
        comprobar("12) Óscar Díaz", "Óscar Díaz", null, null);
        comprobar("• *Rosa Abril* 28/11", "Rosa Abril", null, "2026-11-28");
        comprobar("José Martínez 5 de enero de 2027 55 9999 8888", "José Martínez", "55 9999 8888", "2027-01-05");
        comprobar("Julio César Mayo 20.12.2026", "Julio César Mayo", null, "2026-12-20");
        comprobar("Ana Ruiz\t5512345678\t2026-12-20", "Ana Ruiz", "5512345678", "2026-12-20");
    }

    @Test
    void avisaSiUnNombrePerdioSusAcentos() {
        for (String nombre : List.of("Ana L?pez", "Ana L\uFFFDpez", "Ana LÃ³pez", "Ana MuÃ±oz")) {
            for (String lista : List.of(nombre, "Nombre\n" + nombre)) {
                assertTrue(ListaSocios.leer(lista, HOY).getFirst().avisos.getFirst().contains("acento"), lista);
            }
        }
        for (String nombre : List.of("Ana López", "Begoña Núñez", "JOÃO SILVA", "Zoë Müller")) {
            assertTrue(uno(nombre).avisos.isEmpty(), nombre);
        }
    }

    @Test
    void loQueNoSeEntiendeSeAvisaYNoSePierde() {
        assertTrue(uno("Socios de diciembre:").error.contains("título"));
        assertTrue(uno("5512345678").error.contains("nombre"));
        assertTrue(uno("Ana 31/02/2027").error.contains("no existe"));
        assertTrue(uno("Ana 20/12/2099").error.contains("año"));
        assertTrue(uno("Ana 28/11").avisos.getFirst().contains("2026"));
        assertEquals(List.of("debe 200"), uno("Ana López, 5512345678, debe 200").notas);
        assertTrue(uno("Ana pagó el 1/12/2026").avisos.getFirst().contains("no el día en que pagó"));
        assertTrue(uno("Ana pagado hasta el 1/12/2026").avisos.isEmpty());
        var partidos = ListaSocios.leer("Ana López\n55 1234 5678\nvence 20/12/2026\n\nLuis Ruiz\nEva Mar", HOY);
        assertEquals(List.of("Ana López", "Luis Ruiz", "Eva Mar"), partidos.stream().map(l -> l.nombre).toList());
        assertEquals("55 1234 5678", partidos.getFirst().telefono);
        assertEquals(LocalDate.of(2026, 12, 20), partidos.getFirst().vence);
    }

    @Test
    void entiendeTablasConEncabezados() {
        var l = ListaSocios.leer("Lista del gym\n\nNo.\tNombre(s)\tNombre\tCelular\tVence\tPlan\tCorreo\n"
                + "7\tx\tAna López\t12345\t20/12/2026\tMensual\tana\n\t\tLuis\t\tvencido\t\t\n\t\tEva\t\tmañana\t\t", HOY);
        assertEquals(3, l.size());
        assertEquals(7, l.getFirst().numero);
        assertEquals(4, l.getFirst().linea);
        assertEquals(List.of("Teléfono: 12345", "Correo: ana", "Plan: Mensual", "Nombre(s): x"), l.getFirst().notas);
        assertNull(l.get(1).vence);
        assertNull(l.get(1).error);
        assertTrue(l.get(2).error.contains("mañana"));
    }

    @Test
    void leeUnExcelHechoConExcel() {
        var contenido = admin.importacion().leerArchivo(Path.of("src/test/resources/socios-excel.xlsx"));
        assertEquals("Clientes 2026", contenido.hoja());
        var vista = admin.importacion().revisar(contenido.texto());
        assertEquals(2, vista.porImportar().size(), vista.renglones().toString());
        Renglon ana = vista.renglones().getFirst();
        assertEquals("Ana López", ana.nombre());
        assertEquals("5512345678", ana.telefono());
        assertEquals(LocalDate.of(2026, 12, 20), ana.vigenteHasta());
        assertEquals(12, ana.socio().numero());
        assertEquals("Plan: Mensual", ana.socio().datos().observaciones());
        Renglon luis = vista.renglones().getLast();
        assertEquals(6, luis.linea(), "el mismo renglón que en Excel");
        assertEquals(LocalDate.of(2026, 12, 30), luis.vigenteHasta());
        assertEquals(13, luis.socio().numero());
    }

    @Test
    void leeCsvDeExcelYRechazaLoQueNoEsUnaLista() throws Exception {
        Path csv = carpeta.resolve("socios.csv");
        Files.write(csv, "Nombre;Teléfono;Observaciones\r\n\"Núñez; Ana\";5512345678;\"dijo \"\"hola\"\"\"\r\n"
                .getBytes(Charset.forName("windows-1252")));
        var socio = admin.importacion().revisar(admin.importacion().leerArchivo(csv).texto()).porImportar().getFirst();
        assertEquals("Núñez; Ana", socio.datos().nombre());
        assertEquals("dijo \"hola\"", socio.datos().observaciones());

        Path falso = Files.writeString(carpeta.resolve("viejo.xlsx"), "esto no es un Excel");
        assertThrows(ValidacionException.class, () -> admin.importacion().leerArchivo(falso));
        Path roto = Files.writeString(carpeta.resolve("roto.xlsx"), "PK\3\4 roto");
        assertThrows(ValidacionException.class, () -> admin.importacion().leerArchivo(roto));
        assertThrows(ValidacionException.class, () -> admin.importacion().leerArchivo(carpeta.resolve("no-existe.xlsx")));
        assertThrows(ValidacionException.class, () -> admin.importacion().revisar(" \n "));
        var vacia = admin.importacion().leerArchivo(Path.of("src/main/resources/plantilla-socios.xlsx"));
        assertThrows(ValidacionException.class, () -> admin.importacion().revisar(vacia.texto()));
    }

    @Test
    void elImportadoEntraYRenuevaSinContarComoIngresoNiComoAlta() {
        LocalDate hoy = LocalDate.now();
        LocalDate vence = hoy.plusDays(5);
        var formato = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        admin.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        assertEquals(2, admin.importacion().importar(admin.importacion().revisar(
                "Ana López 5512345678 " + formato.format(vence) + "\nLuis Ruiz 5587654321 " + formato.format(hoy.minusDays(1)))));

        Socio ana = admin.socios().buscar("ana", false).getFirst();
        assertEquals(vence, ana.pagadoHasta());
        assertTrue(ana.pagado(hoy));
        assertEquals(Entrada.Resultado.REGISTRADA, admin.visitas().registrar("5512345678").resultado());
        assertEquals(Entrada.Resultado.NO_PAGADO, admin.visitas().registrar("5587654321").resultado());
        assertEquals(0, admin.cobros().ingresos().hoy().centavos());
        assertEquals(0, admin.socios().reporteAltas(hoy, hoy).total());
        assertEquals(0, admin.socios().resumen().altasDeLaSemana());
        assertEquals(List.of("Ana López"), admin.socios().resumen().porVencer().stream().map(Socio::nombre).toList());

        var cotizacion = admin.cobros().cotizar(ana).getFirst();
        assertEquals(vence, cotizacion.periodo().inicio(), "no pierde los días que ya pagó");
        var cobro = admin.cobros().cobrar(cotizacion, FormaPago.EFECTIVO);
        assertEquals(cotizacion.periodo().vence(), admin.socios().buscar("ana", false).getFirst().pagadoHasta());
        admin.cobros().cancelar(cobro, "Error");
        assertEquals(vence, admin.socios().buscar("ana", false).getFirst().pagadoHasta(), "vuelve a lo importado");
    }

    @Test
    void separaRepetidosYRespetaLosNumeros() {
        admin.socios().registrar(new DatosSocio("Ana López", "5512345678", null, null));
        var r = admin.importacion().revisar("Número,Nombre,Teléfono\n1,Luis Ruiz,5500000001\n,ANA LOPEZ,+52 5512345678\n"
                + ",Ana López,5500000002\n,Hijo de Luis,5500000001\n50,Eva Mar,\n,eva  mar,5500000003\n50,Otro Más,").renglones();
        assertEquals(List.of(Estado.REVISAR, Estado.REPETIDO, Estado.LISTO, Estado.REVISAR, Estado.LISTO, Estado.REPETIDO,
                Estado.REVISAR), r.stream().map(Renglon::estado).toList());
        assertEquals(List.of(51, 52, 53, 50, 54),
                r.stream().filter(x -> x.socio() != null).map(x -> x.socio().numero()).toList());
        assertTrue(r.get(3).nota().contains("Luis Ruiz"));
    }

    @Test
    void guardaTodoONadaYDejaCopiaDeAntes() throws Exception {
        var vista = admin.importacion().revisar("Ana López\nLuis Ruiz");
        admin.socios().registrar(new DatosSocio("Eva", null, null, null)); // Otra ventana ocupó el número 1.
        assertThrows(ValidacionException.class, () -> admin.importacion().importar(vista));
        assertEquals(1, admin.socios().buscar("", true).size());

        var otra = admin.importacion().revisar("Ana López\nLuis Ruiz");
        assertEquals(2, admin.importacion().importar(otra));
        assertThrows(ValidacionException.class, () -> admin.importacion().importar(otra), "no se importa dos veces");
        assertEquals(3, admin.socios().buscar("", true).size());
        try (var copias = Files.list(carpeta.resolve("respaldos"))) {
            assertTrue(copias.anyMatch(c -> c.getFileName().toString().contains("antes-de-importar")));
        }
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + carpeta.resolve("gimnasio.db"));
             var q = c.createStatement().executeQuery("SELECT COUNT(*) FROM cola_web WHERE tabla = 'socios' "
                     + "AND json_extract(datos, '$.importado') = 1 AND json_type(datos, '$.vigente_hasta') = 'null'")) {
            q.next();
            assertEquals(2, q.getInt(1));
        }
    }

    @Test
    void soloElAdministradorImporta() {
        admin.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        var empleado = servicios.sesionDe().apply(negocio, servicios.accesoDe().apply(negocio).entrar("pedro", CLAVE));
        assertThrows(AccesoDenegadoException.class, () -> empleado.importacion().revisar("Ana"));
        var vista = admin.importacion().revisar("Ana");
        assertThrows(AccesoDenegadoException.class, () -> empleado.importacion().importar(vista));
    }

    @Test
    void importaCincoMilSinTardar() {
        String lista = IntStream.range(0, 5000).mapToObj(i -> "Socio Inventado " + (char) ('A' + i % 26) + " "
                + String.format("55%08d", i) + " 20/12/2026").collect(Collectors.joining("\n"));
        assertTimeout(java.time.Duration.ofSeconds(15),
                () -> assertEquals(5000, admin.importacion().importar(admin.importacion().revisar(lista))));
        assertThrows(ValidacionException.class, () -> admin.importacion().revisar(lista + "\nUno más"));
    }
}
