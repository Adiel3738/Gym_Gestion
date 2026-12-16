package mx.gestiongym.servidor;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

/** Usa un MySQL real y vacío, indicado con GYM_DB_URL, GYM_DB_USUARIO y GYM_DB_CLAVE. Sin él, no se ejecuta. */
@EnabledIfEnvironmentVariable(named = "GYM_DB_URL", matches = ".*prueba.*")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EventosTest {

    @Autowired private Claves claves;
    @Autowired private JdbcTemplate bd;
    @Value("${local.server.port}") private int puerto;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final String gym = UUID.randomUUID().toString();
    private String nombre;
    private String clave;

    @BeforeEach
    void preparar() {
        nombre = "Gym " + gym;
        clave = claves.crear(nombre, null);
    }

    private int enviar(String clave, String gym, String cuerpo) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + "/v1/negocios/" + gym
                        + "/eventos")).header("Authorization", "Bearer " + clave)
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    private static String id() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String lote(String... eventos) {
        return "{\"eventos\":[" + String.join(",", eventos) + "]}";
    }

    private static String plan(String evento, String registro, String nombre, int version) {
        return """
                {"id":"%s","tabla":"planes","registro":"%s","creado":"2026-12-15T18:00:00.123Z","datos":{"nombre":"%s",
                 "precio_centavos":45000,"duracion":"UN_MES","activo":1,"creado_utc":"2026-12-15T18:00:00.123456789Z",
                 "version":%d}}""".formatted(evento, registro, nombre, version);
    }

    private int contar(String tabla, String gym) {
        return bd.queryForObject("SELECT COUNT(*) FROM " + tabla + " WHERE id_negocio = ?", Integer.class, gym);
    }

    private String nombreDelPlan() {
        return bd.queryForObject("SELECT nombre FROM planes WHERE id_negocio = ?", String.class, gym);
    }

    @Test
    void repetirUnEnvioNoLoAplicaOtraVez() throws Exception {
        String registro = UUID.randomUUID().toString();
        String alta = plan(id(), registro, "Mensual", 1);
        assertEquals(204, enviar(clave, gym, lote(alta, alta)));
        assertEquals(204, enviar(clave, gym, lote(plan(id(), registro, "Mensual ñ 💪", 2))));
        assertEquals(204, enviar(clave, gym, lote(alta))); // Se perdió la respuesta y el equipo lo envía otra vez.
        assertEquals("Mensual ñ 💪", nombreDelPlan());
        assertEquals(2, contar("eventos", gym));
        assertEquals(1, contar("planes", gym));
    }

    @Test
    void enviosSimultaneosConDistintasClavesNoDuplicanElMismoLote() throws Exception {
        assertEquals(204, enviar(clave, gym, lote()));
        String otraClave = claves.crear(nombre + " segunda", gym);
        String lote = lote(plan(id(), UUID.randomUUID().toString(), "Mensual", 1));
        var codigos = IntStream.range(0, 8).parallel().map(i -> {
            try {
                return enviar(i % 2 == 0 ? clave : otraClave, gym, lote);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).toArray();
        for (int codigo : codigos) {
            assertEquals(204, codigo);
        }
        assertEquals(1, contar("eventos", gym));
    }

    @Test
    void soloUnaClaveNuevaPuedeVincularsePrimeroConElGimnasio() {
        String otraClave = claves.crear(nombre + " segunda", null);
        var codigos = java.util.stream.Stream.of(clave, otraClave).parallel().mapToInt(candidata -> {
            try {
                return enviar(candidata, gym, lote());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).sorted().toArray();
        assertArrayEquals(new int[] {204, 403}, codigos);
    }

    @Test
    void unaClaveSoloEscribeEnSuGimnasio() throws Exception {
        assertEquals(204, enviar(clave, gym, lote()));
        String lote = lote(plan(id(), UUID.randomUUID().toString(), "Ajeno", 1));
        String otro = UUID.randomUUID().toString();
        assertEquals(403, enviar(clave, otro, lote));
        assertEquals(403, enviar(claves.crear("Intruso " + gym, null), gym, lote));
        assertEquals(401, enviar("A".repeat(43), gym, lote));
        assertEquals(401, enviar("corta", gym, lote));
        assertTrue(claves.revocar(nombre));
        assertEquals(401, enviar(clave, gym, lote));
        assertEquals(0, contar("planes", gym) + contar("planes", otro));
        assertEquals(204, enviar(claves.crear("Reemplazo " + gym, gym), gym, lote()));
    }

    @Test
    void guardaHastaCuandoPagoUnSocioImportado() throws Exception {
        String socio = """
                {"id":"%s","tabla":"socios","registro":"%s","creado":"2026-12-15T18:00:00.123Z","datos":{"numero":7,
                 "nombre":"Ana","telefono":null,"correo":null,"observaciones":null,"activo":1,
                 "creado_utc":"2026-12-15T18:00:00.123456789Z","version":1,"importado":1,"vigente_hasta":%s}}""";
        String anterior = socio.formatted(id(), UUID.randomUUID(), "null")
                .replace(",\"importado\":1,\"vigente_hasta\":null", "");
        assertEquals(204, enviar(clave, gym, lote(socio.formatted(id(), UUID.randomUUID(), "\"2026-12-20\""),
                socio.formatted(id(), UUID.randomUUID(), "null"), anterior)));
        assertEquals(1, bd.queryForObject("SELECT COUNT(*) FROM socios WHERE id_negocio = ? AND importado = 1 "
                + "AND vigente_hasta = '2026-12-20'", Integer.class, gym));
        assertEquals(1, bd.queryForObject("SELECT COUNT(*) FROM socios WHERE id_negocio = ? AND importado = 0 "
                + "AND vigente_hasta IS NULL", Integer.class, gym));
        assertEquals(3, contar("socios", gym));
        assertEquals(0, bd.queryForObject("SELECT COUNT(eliminado_utc) FROM socios WHERE id_negocio = ?", Integer.class, gym));
        String registro = UUID.randomUUID().toString();
        assertEquals(204, enviar(clave, gym, lote(socio.formatted(id(), registro, "null"))));
        assertEquals(204, enviar(clave, gym, lote(socio.formatted(id(), registro,
                "null,\"eliminado_utc\":\"2026-12-16T20:00:00Z\""))));
        assertEquals(registro, bd.queryForObject("SELECT id FROM socios WHERE id_negocio = ? "
                + "AND eliminado_utc = '2026-12-16 20:00:00'", String.class, gym));
    }

    @Test
    void unaVisitaSePuedeAnularYSeAceptaLaDeUnProgramaAnterior() throws Exception {
        String visita = """
                {"id":"%s","tabla":"visitas","registro":"%s","creado":"2026-12-16T18:00:00.123Z","datos":{
                 "id_socio":"s1","nombre":null,"id_pago":null,"id_usuario":"u1","dia":"2026-12-16",
                 "registrada_utc":"2026-12-16T18:00:00Z"%s}}""";
        String registro = UUID.randomUUID().toString();
        assertEquals(204, enviar(clave, gym, lote(visita.formatted(id(), registro, ""))));
        assertEquals(204, enviar(clave, gym, lote(visita.formatted(id(), registro,
                ",\"anulada_utc\":\"2026-12-16T18:05:00Z\",\"anulada_por\":\"u1\",\"motivo_anulacion\":\"Era otra persona\""))));
        assertEquals("Era otra persona", bd.queryForObject("SELECT motivo_anulacion FROM visitas WHERE id_negocio = ? "
                + "AND anulada_utc = '2026-12-16 18:05:00'", String.class, gym));
        assertEquals(1, contar("visitas", gym));
    }

    @Test
    void unLoteConUnErrorNoGuardaNada() throws Exception {
        String bueno = plan(id(), UUID.randomUUID().toString(), "Mensual", 1);
        for (String malo : new String[] {bueno.replace("planes", "claves"), bueno.replace("45000", "\"gratis\""),
            bueno.replace("\"version\":1", "\"otra\":1"), bueno.replace("2026-12-15T18", "2026-99-99T18"),
            bueno.replace("\"Mensual\"", "null"), bueno.replace("Mensual", "M".repeat(300))}) {
            String distinto = malo.replaceFirst("[0-9a-f]{32}", id());
            assertEquals(422, enviar(clave, gym, lote(bueno, distinto)), distinto);
        }
        assertEquals(422, enviar(clave, gym, "{no es json"));
        assertEquals(422, enviar(clave, gym, ""));
        assertEquals(413, enviar(clave, gym, " ".repeat(4 * 1024 * 1024 + 1)));
        assertEquals(0, contar("eventos", gym) + contar("planes", gym));
    }
}
