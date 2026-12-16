package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteDataSource;

class RestauracionTest {

    private static final String CLAVE = "gimnasio-2026";

    @TempDir Path raiz;
    private Path carpeta;
    private Path usb;
    private Servicios servicios;
    private Servicios.DeSesion sesion;

    @BeforeEach
    void preparar() throws Exception {
        carpeta = raiz.resolve("datos");
        usb = Files.createDirectories(raiz.resolve("Mi unidad ñ"));
        servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym: Central");
        sesion = servicios.sesionDe().apply(negocio, servicios.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", CLAVE, CLAVE).autenticado());
        registrar("Ana");
    }

    @AfterEach
    void cerrar() {
        servicios.respaldos().cerrar();
    }

    private void registrar(String nombre) {
        sesion.socios().registrar(new DatosSocio(nombre, null, null, null));
    }

    private static List<String> nombres(Servicios.DeSesion s) {
        return s.socios().buscar("", true).stream().map(Socio::nombre).toList();
    }

    private Path copiar() throws Exception {
        servicios.respaldos().copiarSiHaceFalta(true);
        return Files.copy(carpeta.resolve("respaldos/gimnasio-diario-" + LocalDate.now() + ".db"),
                usb.resolve("copia.db"));
    }

    private static String leer(Path base, String sql) throws Exception {
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + base); var s = c.createStatement();
             var r = s.executeQuery(sql)) {
            return r.getString(1);
        }
    }

    private static long contar(Path base, String sql) throws Exception {
        return Long.parseLong(leer(base, sql));
    }

    @Test
    void vuelveAlRespaldoYGuardaAntesLoQueHabia() throws Exception {
        Path actual = carpeta.resolve("gimnasio.db");
        Path copia = copiar();
        byte[] original = Files.readAllBytes(copia);
        registrar("Beto");
        var contenido = sesion.respaldos().revisar(copia);
        assertEquals("Gym: Central", contenido.gimnasio());
        assertEquals(1, contenido.socios());
        assertNotNull(contenido.ultimoMovimiento());
        assertThrows(ValidacionException.class, () -> sesion.respaldos().restaurar(copia, "otra-clave-2026"));
        assertEquals(List.of("Ana", "Beto"), nombres(sesion), "revisar o equivocarse no cambia nada");

        long secuencia = contar(actual, "SELECT seq FROM sqlite_sequence WHERE name = 'cola_web'");
        sesion.respaldos().restaurar(copia, CLAVE);
        assertEquals(List.of("Ana"), nombres(sesion));
        assertArrayEquals(original, Files.readAllBytes(copia));
        assertEquals("Respaldo restaurado", sesion.bitacora().recientes().getFirst().accion());
        assertTrue(contar(actual, "SELECT MIN(secuencia) FROM cola_web") > secuencia,
                "una subida en camino no confirma lo restaurado");
        assertEquals(1, contar(actual, "SELECT COUNT(*) FROM cola_web WHERE tabla = 'socios'"));

        // Lo de antes sigue disponible, y después de restaurar se puede seguir trabajando.
        Path anterior = sesion.respaldos().copias().stream().map(CopiaLocal::archivo)
                .filter(a -> a.getFileName().toString().contains("antes-de-restaurar")).findFirst().orElseThrow();
        registrar("Carla");
        sesion.respaldos().restaurar(anterior, CLAVE);
        assertEquals(List.of("Ana", "Beto"), nombres(sesion));
        assertEquals("wal", leer(actual, "PRAGMA journal_mode"));
        assertEquals("ok", leer(actual, "PRAGMA integrity_check"));
        try (var archivos = Files.list(carpeta)) {
            assertTrue(archivos.noneMatch(a -> a.getFileName().toString().startsWith("restaurando-")));
        }
    }

    @Test
    void enUnaComputadoraNuevaEntraConLasMismasCuentas() throws Exception {
        sesion.respaldos().usarCarpeta(usb);
        Path copia = copiar();
        var nuevos = Composicion.abrir(raiz.resolve("otra"));
        try {
            nuevos.respaldos().restaurarInicial(copia);
            var negocio = nuevos.negocios().actual().orElseThrow();
            assertEquals("Gym: Central", negocio.nombre());
            var otra = nuevos.sesionDe().apply(negocio, nuevos.accesoDe().apply(negocio).entrar("laura", CLAVE));
            assertEquals(List.of("Ana"), nombres(otra));
            assertNull(otra.respaldos().estado().externa(), "esa carpeta era de la otra computadora");
            assertThrows(ValidacionException.class, () -> nuevos.respaldos().restaurarInicial(copia));
        } finally {
            nuevos.respaldos().cerrar();
        }
    }

    @Test
    void actualizaUnRespaldoAnteriorYRescataLaBaseDeOtroDisco() throws Exception {
        Path vieja = usb.resolve("vieja.db");
        var origen = new SQLiteDataSource();
        origen.setUrl("jdbc:sqlite:" + vieja);
        Flyway.configure().dataSource(origen).target("7").load().migrate();
        assertThrows(ValidacionException.class, () -> sesion.respaldos().revisar(vieja), "sin gimnasio");
        try (var c = origen.getConnection(); var s = c.createStatement()) {
            s.executeUpdate("INSERT INTO negocios (id_negocio, nombre, creado_utc) VALUES ('viejo-0001', 'Gym viejo', 'x')");
        }
        assertEquals("Gym viejo", sesion.respaldos().revisar(vieja).gimnasio());
        assertEquals(7, contar(vieja, "SELECT MAX(CAST(version AS INTEGER)) FROM flyway_schema_history"));

        // Con la base abierta, lo más reciente puede estar solo en el archivo -wal.
        try (var c = new BaseDatos(carpeta).conectar()) {
            c.createStatement().executeQuery("SELECT 1 FROM negocios").close();
            registrar("Beto");
            Path disco = Files.createDirectories(raiz.resolve("disco"));
            for (String nombre : List.of("gimnasio.db", "gimnasio.db-wal")) {
                Files.copy(carpeta.resolve(nombre), disco.resolve(nombre));
            }
            assertEquals(2, sesion.respaldos().revisar(disco.resolve("gimnasio.db")).socios());
        }
    }

    @Test
    void unArchivoQueNoSirveNoCambiaNada() throws Exception {
        Path copia = copiar();
        Path texto = Files.writeString(usb.resolve("notas.db"), "esto no es una base".repeat(500));
        Path vacio = Files.writeString(usb.resolve("vacio.db"), "");
        Path cortado = Files.write(usb.resolve("cortado.db"),
                Arrays.copyOf(Files.readAllBytes(copia), (int) Files.size(copia) / 2));
        Path futuro = Files.copy(copia, usb.resolve("futuro.db"));
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + futuro); var s = c.createStatement()) {
            s.executeUpdate("INSERT INTO flyway_schema_history SELECT installed_rank + 1, '999', 'futura', type, "
                    + "'V999__futura.sql', 1, installed_by, installed_on, 1, 1 FROM flyway_schema_history "
                    + "ORDER BY installed_rank DESC LIMIT 1");
        }
        for (Path malo : List.of(texto, vacio, cortado, futuro, usb.resolve("no-existe.db"),
                carpeta.resolve("gimnasio.db"))) {
            assertThrows(ValidacionException.class, () -> sesion.respaldos().restaurar(malo, CLAVE), malo.toString());
        }
        assertEquals(List.of("Ana"), nombres(sesion));
        assertTrue(sesion.respaldos().copias().stream()
                .noneMatch(c -> c.archivo().getFileName().toString().contains("restaurar")));
    }

    @Test
    void laOtraCarpetaRecibeLaCopiaYSeRecuperaAlVolverAConectarla() throws Exception {
        sesion.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        var negocio = servicios.negocios().actual().orElseThrow();
        var empleado = servicios.sesionDe().apply(negocio, servicios.accesoDe().apply(negocio).entrar("pedro", CLAVE));
        assertThrows(AccesoDenegadoException.class, () -> empleado.respaldos().usarCarpeta(usb));
        assertThrows(AccesoDenegadoException.class, () -> empleado.respaldos().copias());
        assertThrows(AccesoDenegadoException.class, () -> empleado.respaldos().restaurar(usb, CLAVE));
        assertThrows(ValidacionException.class, () -> sesion.respaldos().usarCarpeta(carpeta));
        assertThrows(ValidacionException.class, () -> sesion.respaldos().usarCarpeta(raiz.resolve("no-existe")));

        sesion.respaldos().usarCarpeta(usb);
        servicios.respaldos().copiarSiHaceFalta(true);
        var estado = sesion.respaldos().estado();
        assertNull(estado.errorExterno());
        assertEquals(usb, estado.externa().carpeta());
        assertNotNull(estado.externa().ultima());
        Path propia = usb.resolve("Respaldos Gym Central " + negocio.id().substring(0, 8));
        Path hoy = propia.resolve("gimnasio-diario-" + LocalDate.now() + ".db");
        assertEquals(1, contar(hoy, "SELECT COUNT(*) FROM socios"));

        Path guardada = raiz.resolve("usb desconectada");
        Files.move(usb, guardada);
        registrar("Beto");
        servicios.respaldos().copiarSiHaceFalta(true);
        estado = sesion.respaldos().estado();
        assertNotNull(estado.errorExterno());
        assertNull(estado.errorLocal(), "la copia de este equipo sigue funcionando");
        assertFalse(Files.exists(usb));
        assertFalse(estado.requiereAtencion(Instant.now()));
        assertTrue(estado.requiereAtencion(Instant.now().plus(Duration.ofDays(2))));

        Files.move(guardada, usb);
        for (int i = 1; i <= 9; i++) {
            Files.writeString(propia.resolve("gimnasio-diario-2020-01-0" + i + ".db"), "");
        }
        servicios.respaldos().copiarSiHaceFalta(false); // Basta la revisión de cada minuto.
        assertNull(sesion.respaldos().estado().errorExterno());
        assertEquals(2, contar(hoy, "SELECT COUNT(*) FROM socios"));
        try (var archivos = Files.list(propia)) {
            assertEquals(Respaldos.DIAS, archivos.count());
        }

        sesion.respaldos().usarCarpeta(null);
        assertNull(sesion.respaldos().estado().externa());
        assertTrue(Files.exists(hoy), "quitarla no borra las copias");
    }
}
