package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import mx.gestiongym.Composicion;
import mx.gestiongym.aplicacion.Entrada.Resultado;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Dos ventanas abiertas a la vez no duplican cobros, entradas, folios ni números de socio. */
class SimultaneidadTest {

    private static final int VECES = 12;

    @TempDir Path carpeta;
    private Servicios.DeSesion una;
    private Servicios.DeSesion otra;
    private Socio ana;

    @BeforeEach
    void preparar() throws Exception {
        var servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        var cuenta = servicios.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", "gimnasio-2026", "gimnasio-2026").autenticado();
        una = servicios.sesionDe().apply(negocio, cuenta);
        otra = Composicion.abrir(carpeta).sesionDe().apply(negocio, cuenta);
        una.planes().crear(new DatosPlan("Mensual", Dinero.leer("450"), Duracion.UN_MES));
        una.visitas().cambiarPrecioSuelta(Dinero.leer("50"));
        ana = una.socios().registrar(new DatosSocio("Ana", null, null, null));
    }

    /** Ejecuta todo al mismo tiempo. Solo acepta rechazos explicados a la persona, nunca errores de datos. */
    private static <T> List<T> aLaVez(List<Callable<T>> acciones) throws Exception {
        var salida = new CyclicBarrier(acciones.size());
        try (var hilos = Executors.newFixedThreadPool(acciones.size())) {
            List<Future<T>> futuros = acciones.stream().map(a -> hilos.submit(() -> {
                salida.await();
                return a.call();
            })).toList();
            List<T> logrados = new ArrayList<>();
            for (Future<T> futuro : futuros) {
                try {
                    logrados.add(futuro.get());
                } catch (ExecutionException e) {
                    assertInstanceOf(ValidacionException.class, e.getCause());
                }
            }
            return logrados;
        }
    }

    private <T> List<T> repetir(java.util.function.Function<Servicios.DeSesion, T> accion) throws Exception {
        return aLaVez(IntStream.range(0, VECES)
                .<Callable<T>>mapToObj(i -> () -> accion.apply(i % 2 == 0 ? una : otra)).toList());
    }

    @Test
    void elMismoCobroSoloSeRegistraUnaVez() throws Exception {
        Cotizacion c = una.cobros().cotizar(ana).getFirst();
        assertEquals(1, repetir(s -> s.cobros().cobrar(c, FormaPago.EFECTIVO)).size());
        assertEquals(1, una.cobros().recientes().size());
    }

    @Test
    void laMismaEntradaSoloCuentaUnaVez() throws Exception {
        una.cobros().cobrar(una.cobros().cotizar(ana).getFirst(), FormaPago.EFECTIVO);
        var resultados = repetir(s -> s.visitas().registrar("1").resultado());
        assertEquals(VECES, resultados.size());
        assertEquals(1, resultados.stream().filter(Resultado.REGISTRADA::equals).count());
        assertEquals(1, una.visitas().deHoy().size());
    }

    @Test
    void foliosYNumerosDeSocioNoSeRepiten() throws Exception {
        var cobros = repetir(s -> s.visitas().cobrarSuelta("", Dinero.leer("50"), FormaPago.EFECTIVO));
        assertEquals(IntStream.rangeClosed(1, VECES).boxed().toList(), cobros.stream().map(Cobro::folio).sorted().toList());
        var socios = repetir(s -> s.socios().registrar(new DatosSocio("Beto", null, null, null)));
        assertEquals(IntStream.rangeClosed(2, VECES + 1).boxed().toList(),
                socios.stream().map(Socio::numero).sorted().toList());
        assertEquals(Dinero.leer("600"), una.cobros().ingresos().hoy());
    }

    @Test
    void cancelarALaVezSoloFuncionaUnaVez() throws Exception {
        Cobro cobro = una.cobros().cobrar(una.cobros().cotizar(ana).getFirst(), FormaPago.EFECTIVO);
        assertEquals(1, repetir(s -> {
            s.cobros().cancelar(cobro, "error");
            return true;
        }).size());
    }
}
