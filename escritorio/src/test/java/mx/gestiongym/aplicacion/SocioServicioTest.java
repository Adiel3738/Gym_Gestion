package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.NegocioRepositorioSqlite;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SocioServicioTest {

    @TempDir Path carpeta;
    private BaseDatos base;
    private SocioServicio servicio;

    @BeforeEach
    void preparar() throws Exception {
        base = new BaseDatos(carpeta);
        base.actualizar();
        servicio = para("Gym Uno");
    }

    private SocioServicio para(String nombre) throws Exception {
        Negocio negocio = new Negocio(UUID.randomUUID().toString(), nombre);
        new NegocioRepositorioSqlite(base).guardar(negocio);
        Servicios servicios = Composicion.abrir(carpeta);
        Autenticado admin = servicios.accesoDe().apply(negocio)
                .crearAdministrador("Admin", "admin", "clave-segura-1", "clave-segura-1").autenticado();
        return servicios.sesionDe().apply(negocio, admin).socios();
    }

    private static DatosSocio datos(String nombre, String telefono) {
        return new DatosSocio(nombre, telefono, null, null);
    }

    private List<String> nombres(String texto) throws Exception {
        return servicio.buscar(texto, false).stream().map(Socio::nombre).toList();
    }

    @Test
    void buscaPorNombreSinAcentosNumeroYTelefono() throws Exception {
        servicio.registrar(datos("José Núñez", "55 1034 5678"));
        servicio.registrar(datos("Ana López", "(33) 8765-4301"));
        servicio.registrar(datos("Sin Contacto", null));
        assertEquals(List.of("José Núñez"), nombres("jose nunez"));
        assertEquals(List.of("José Núñez"), nombres("NÚÑEZ"));
        assertEquals(List.of("Ana López"), nombres("2"));
        assertEquals(List.of("Ana López"), nombres("33 8765"));
        assertEquals(List.of(), nombres("%"));
        assertEquals(List.of(), nombres("_"));
        assertEquals(List.of("Ana López", "José Núñez", "Sin Contacto"), nombres(""));
    }

    @Test
    void editaYConservaElNumero() throws Exception {
        Socio s = servicio.registrar(datos("Juan", null));
        servicio.editar(s, new DatosSocio(" Juan Pérez ", "5512345678", "juan@ejemplo.com", "Nota"));
        Socio editado = servicio.buscar("perez", false).getFirst();
        assertEquals(s.numero(), editado.numero());
        assertEquals("Juan Pérez", editado.nombre());
        assertEquals("juan@ejemplo.com", editado.correo());
    }

    @Test
    void laBajaConservaAlSocioYPermiteReactivarlo() throws Exception {
        Socio s = servicio.registrar(datos("Juan", null));
        servicio.cambiarEstado(s, false);
        assertTrue(servicio.buscar("", false).isEmpty());
        assertFalse(servicio.buscar("", true).getFirst().activo());
        servicio.cambiarEstado(servicio.buscar("", true).getFirst(), true);
        assertEquals(1, servicio.buscar("", false).size());
        assertEquals(2, servicio.registrar(datos("Ana", null)).numero());
    }

    @Test
    void noSobrescribeUnCambioQueElUsuarioNoHaVisto() throws Exception {
        Socio leido = servicio.registrar(datos("Juan", "5511111111"));
        servicio.editar(leido, datos("Juan", "5522222222"));
        assertThrows(ValidacionException.class, () -> servicio.editar(leido, datos("Juan Pérez", "5511111111")));
        assertThrows(ValidacionException.class, () -> servicio.cambiarEstado(leido, false));
        Socio actual = servicio.buscar("", false).getFirst();
        assertEquals("5522222222", actual.telefono());
        servicio.editar(actual, datos("Juan Pérez", actual.telefono()));
        assertEquals("Juan Pérez", servicio.buscar("", false).getFirst().nombre());
    }

    @Test
    void resumeActivosAltasYRecientes() throws Exception {
        for (String n : List.of("Uno", "Dos", "Tres", "Cuatro")) {
            servicio.registrar(datos(n, null));
        }
        servicio.cambiarEstado(servicio.buscar("uno", false).getFirst(), false);
        try (var c = base.conectar(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE socios SET creado_utc = '2020-01-01T00:00:00Z' WHERE nombre = 'Dos'");
        }
        ResumenSocios r = servicio.resumen();
        assertEquals(3, r.activos());
        assertEquals(3, r.altasDeLaSemana());
        assertEquals(List.of("Cuatro", "Tres", "Uno"), r.recientes().stream().map(Socio::nombre).toList());
        assertEquals(0, para("Vacío").resumen().activos());
    }

    @Test
    void reporteRespetaPeriodoEstadoYNegocio() throws Exception {
        var dia = java.time.LocalDate.of(2025, 5, 10);
        var inicio = dia.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        var fin = dia.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        Socio primero = servicio.registrar(datos("Primero", null));
        Socio ultimo = servicio.registrar(datos("Último", null));
        Socio posterior = servicio.registrar(datos("Posterior", null));
        Socio ajeno = para("Otro gimnasio").registrar(datos("Ajeno", null));
        servicio.cambiarEstado(ultimo, false);
        try (var c = base.conectar(); var s = c.prepareStatement("UPDATE socios SET creado_utc = ? WHERE id_socio = ?")) {
            var fechas = java.util.Map.of(primero, inicio, ultimo, fin.minusNanos(1), posterior, fin, ajeno, inicio);
            for (var entrada : fechas.entrySet()) {
                s.setString(1, entrada.getValue().toString());
                s.setString(2, entrada.getKey().id());
                s.executeUpdate();
            }
        }
        assertEquals(new ReporteAltas(2, 1), servicio.reporteAltas(dia, dia));
        assertThrows(ValidacionException.class, () -> servicio.reporteAltas(dia, dia.minusDays(1)));
    }

    @Test
    void rechazaDatosInvalidos() {
        assertThrows(ValidacionException.class, () -> servicio.registrar(datos("  ", null)));
        assertThrows(ValidacionException.class, () -> servicio.registrar(datos("Juan", "123")));
        assertThrows(ValidacionException.class, () -> servicio.registrar(datos("Juan", "5512345678 ext")));
        assertThrows(ValidacionException.class,
                () -> servicio.registrar(new DatosSocio("Juan", null, "correo-malo", null)));
    }

    @Test
    void unGimnasioNoVeNiModificaSociosDeOtro() throws Exception {
        Socio s = servicio.registrar(datos("Juan", null));
        SocioServicio otro = para("Gym Dos");
        assertTrue(otro.buscar("", true).isEmpty());
        assertThrows(ValidacionException.class, () -> otro.editar(s, datos("Cambiado", null)));
        assertThrows(ValidacionException.class, () -> otro.cambiarEstado(s, false));
        assertEquals(1, otro.registrar(datos("Ana", null)).numero());
    }

    @Test
    void altasSimultaneasNoRepitenNumero() throws Exception {
        try (var hilos = Executors.newFixedThreadPool(8)) {
            List<Callable<Integer>> altas = IntStream.range(0, 40)
                    .<Callable<Integer>>mapToObj(i -> () -> servicio.registrar(datos("Socio " + i, null)).numero())
                    .toList();
            var numeros = new TreeSet<Integer>();
            for (var f : hilos.invokeAll(altas)) {
                numeros.add(f.get());
            }
            assertEquals(40, numeros.size());
            assertEquals(40, numeros.last());
        }
    }
}
