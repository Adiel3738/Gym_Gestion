package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.ValidacionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RespaldosTest {

    private static final String CLAVE = "k".repeat(43);

    @TempDir Path carpeta;
    private final List<String> recibidos = new CopyOnWriteArrayList<>();
    private volatile int respuesta = 204;
    private HttpServer web;
    private Servicios servicios;
    private Servicios.DeSesion sesion;

    @BeforeEach
    void preparar() throws Exception {
        web = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        web.createContext("/", e -> {
            recibidos.add(new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            e.sendResponseHeaders(respuesta, -1);
            e.close();
        });
        web.start();
        servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        sesion = servicios.sesionDe().apply(negocio, servicios.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", "gimnasio-2026", "gimnasio-2026").autenticado());
    }

    @AfterEach
    void cerrar() {
        servicios.respaldos().cerrar();
        web.stop(0);
    }

    private String direccion() {
        return "http://127.0.0.1:" + web.getAddress().getPort();
    }

    /** conectar() pide una subida en segundo plano; esta espera a que el turno quede libre y hace otra. */
    private EstadoRespaldo subir() {
        servicios.respaldos().subir();
        return sesion.respaldos().estado();
    }

    @Test
    void cadaRegistroSeSubeYLasContrasenasNo() {
        sesion.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        var ana = sesion.socios().registrar(new DatosSocio("Ana \"Ñ\"", null, null, null));
        sesion.cobros().cobrar(sesion.cobros().cotizar(ana).getFirst(), FormaPago.EFECTIVO);
        sesion.visitas().registrar("1");
        assertTrue(sesion.respaldos().estado().porSubir() > 0);
        sesion.respaldos().conectar(direccion() + "/", CLAVE);
        var estado = subir();
        assertEquals(0, estado.porSubir());
        assertNull(estado.errorWeb());
        assertNotNull(estado.ultimaSubida());
        String todo = String.join("", recibidos);
        for (String tabla : List.of("negocios", "usuarios", "socios", "planes", "pagos", "membresias", "visitas",
                "auditoria")) {
            assertTrue(todo.contains("\"tabla\":\"" + tabla + "\""), tabla);
        }
        assertFalse(todo.contains("argon2"));
        assertFalse(todo.contains("clave_hash"));
        assertFalse(todo.contains(CLAVE));
    }

    @Test
    void siElServidorFallaNadaSePierdeYSeEnviaLoMismoDespues() {
        respuesta = 500;
        sesion.respaldos().conectar(direccion(), CLAVE);
        var caido = subir();
        assertTrue(caido.porSubir() > 0);
        assertNotNull(caido.errorWeb());
        assertTrue(caido.requiereAtencion(Instant.now()));
        respuesta = 200; // Un portal de wifi responde 200 sin ser nuestro servidor.
        assertEquals(caido.porSubir(), subir().porSubir());
        respuesta = 204;
        assertEquals(0, subir().porSubir());
        assertEquals(recibidos.getFirst(), recibidos.getLast().contains("\"eventos\":[]")
                ? recibidos.get(recibidos.size() - 2) : recibidos.getLast());
    }

    @Test
    void unLoteGrandeSeParteYConservaElOrden() {
        for (int i = 0; i < Respaldos.LOTE; i++) {
            sesion.socios().registrar(new DatosSocio("Socio " + i, null, null, null));
        }
        sesion.respaldos().conectar(direccion(), CLAVE);
        assertEquals(0, subir().porSubir());
        String todo = String.join("", recibidos);
        assertTrue(recibidos.size() >= 3);
        assertTrue(todo.indexOf("\"Socio 1\"") < todo.indexOf("\"Socio 499\""));
    }

    @Test
    void elPerfilSeSubeYVariosLogosNoPasanElMaximo() {
        for (int version = 1; version <= 12; version++) {
            sesion.perfilGimnasio().actualizar(version, "Gym", "", "Calle " + version,
                    Character.toString('A' + version).repeat(390_000), "gimnasio-2026");
        }
        sesion.respaldos().conectar(direccion(), CLAVE);
        assertEquals(0, subir().porSubir());
        assertTrue(recibidos.stream().allMatch(lote -> lote.getBytes(StandardCharsets.UTF_8).length < 4 * 1024 * 1024));
        String todo = String.join("", recibidos);
        assertTrue(todo.contains("\"direccion\":\"Calle 12\""));
        assertTrue(todo.contains("\"nombre_usuario\":\"Laura\""));
    }

    @Test
    void cambiarDeServidorVuelveAEnviarTodo() {
        sesion.respaldos().conectar(direccion(), CLAVE);
        assertEquals(0, subir().porSubir());
        recibidos.clear();
        sesion.respaldos().conectar("http://localhost:" + web.getAddress().getPort(), CLAVE);
        assertEquals(0, subir().porSubir());
        assertTrue(String.join("", recibidos).contains("\"tabla\":\"negocios\""));
    }

    @Test
    void cambiarDeServidorMientrasSeSubeNoConfirmaLaCopiaNuevaEnElAnterior() throws Exception {
        var empezado = new CountDownLatch(1);
        var responder = new CountDownLatch(1);
        var anteriores = new CopyOnWriteArrayList<String>();
        web.createContext("/anterior/", e -> {
            try {
                anteriores.add(new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                empezado.countDown();
                e.sendResponseHeaders(responder.await(10, TimeUnit.SECONDS) ? 204 : 500, -1);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } finally {
                e.close();
            }
        });
        sesion.respaldos().conectar(direccion() + "/anterior", CLAVE);
        try {
            assertTrue(empezado.await(10, TimeUnit.SECONDS));
            sesion.respaldos().conectar(direccion(), CLAVE);
        } finally {
            responder.countDown();
        }
        assertEquals(0, subir().porSubir());
        assertEquals(1, anteriores.size());
        assertTrue(String.join("", recibidos).contains("\"tabla\":\"negocios\""));
    }

    @Test
    void laDireccionDebeSerSegura() {
        for (String mala : new String[] {"", "https://", "http://api.gym.com", "ftp://api.gym.com", "https://a b",
            "https://usuario@api.gym.com", "http://localhost.malo.com", "https://api.gym.com/#fragmento"}) {
            assertThrows(ValidacionException.class, () -> new ConexionWeb(mala, CLAVE), mala);
        }
        assertThrows(ValidacionException.class, () -> new ConexionWeb("https://api.gym.com", "corta"));
        assertEquals("https://api.gym.com", new ConexionWeb(" https://api.gym.com/ ", CLAVE).direccion());
    }

    @Test
    void laCopiaLocalSeRenuevaSoloSiHayCambiosYConservaSiete() throws Exception {
        Path copias = Files.createDirectories(carpeta.resolve("respaldos"));
        for (int i = 1; i <= 9; i++) {
            Files.writeString(copias.resolve("gimnasio-diario-2020-01-0" + i + ".db"), "");
        }
        Path ajena = Files.writeString(copias.resolve("gimnasio-antes-de-actualizar-v7.db"), "");
        sesion.socios().registrar(new DatosSocio("Ana", null, null, null));
        servicios.respaldos().copiarSiHaceFalta(true);
        Path hoy = copias.resolve("gimnasio-diario-" + LocalDate.now() + ".db");
        assertEquals(1, socios(hoy));
        assertTrue(Files.exists(ajena));
        try (var archivos = Files.list(copias)) {
            assertEquals(Respaldos.DIAS + 1, archivos.count());
        }
        assertTrue(sesion.respaldos().estado().copiaLocal().isAfter(Instant.now().minus(Duration.ofMinutes(1))));

        var antes = Files.getLastModifiedTime(hoy);
        servicios.respaldos().copiarSiHaceFalta(true);
        assertEquals(antes, Files.getLastModifiedTime(hoy));
        sesion.socios().registrar(new DatosSocio("Beto", null, null, null));
        servicios.respaldos().copiarSiHaceFalta(true);
        assertEquals(2, socios(hoy));
    }

    private static int socios(Path copia) throws Exception {
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + copia); var s = c.createStatement();
             var r = s.executeQuery("SELECT COUNT(*) FROM socios")) {
            return r.getInt(1);
        }
    }
}
