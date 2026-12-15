package mx.gestiongym.presentacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.Socio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Recorre las pantallas reales: configurar, registrar, corregir un error, editar y buscar. */
class FlujoSociosTest {

    @TempDir Path carpeta;
    private Scene escena;

    @org.junit.jupiter.api.BeforeAll
    static void iniciarVentanas() {
        Platform.startup(() -> { });
    }

    @Test
    void elReporteSigueLaFechaDeHoySalvoQueSeElijaOtra() throws Exception {
        var servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        var admin = servicios.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", "gimnasio-2026", "gimnasio-2026").autenticado();
        var hoy = new AtomicReference<>(LocalDate.of(2026, 12, 14));
        var reportes = new ReportesController(servicios.sesionDe().apply(negocio, admin).socios(), hoy::get);
        escena = enVentana(() -> new Scene(Vistas.cargar("reportes", reportes)));

        hoy.set(LocalDate.of(2026, 12, 15));
        assertEquals(hoy.get(), enVentana(() -> { reportes.actualizar(); return fecha("#hasta").getValue(); }));
        esperar(() -> !fecha("#hasta").isDisabled());

        var elegida = LocalDate.of(2026, 12, 10);
        assertEquals(elegida, enVentana(() -> {
            fecha("#hasta").setValue(elegida);
            reportes.actualizar();
            return fecha("#hasta").getValue();
        }));
        esperar(() -> !fecha("#hasta").isDisabled()); // Deja terminar la consulta antes de borrar la base.
    }

    private DatePicker fecha(String id) {
        return (DatePicker) nodo(id);
    }

    @Test
    void flujoCompleto() throws Exception {
        Navegador navegador = enVentana(Navegador::new);
        escena = navegador.escena();
        enVentana(() -> { navegador.iniciar(() -> Composicion.abrir(carpeta)); return null; });

        esperar(() -> nodo("#continuar") != null);
        pulsar("#continuar");
        esperar(() -> !texto("#error").isEmpty());
        escribir("#nombre", "Gym Prueba");
        pulsar("#continuar");
        esperar(() -> nodo("#repetida") != null);
        escribir("#nombreCuenta", "Laura Díaz");
        escribir("#acceso", "laura");
        escribir("#contrasena", "gimnasio-2026");
        escribir("#repetida", "otra-cosa-2026");
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("no coinciden"));
        escribir("#repetida", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#codigo") != null);
        pulsar("#guardarHoja");
        esperar(() -> nodo("#sociosActivos") != null && texto("#sociosActivos").equals("0"));
        assertTrue(enVentana(() -> texto("#resumen")).contains("Gym Prueba"));

        pulsar("#registrarSocio");
        assertTrue(enVentana(() -> nodo("#marco").isDisabled()), "el fondo no debe responder con una hoja abierta");
        escribir("#nombre", "María Gómez");
        escribir("#telefono", "123");
        pulsar("#guardar");
        esperar(() -> texto("#errorFormulario").contains("teléfono"));
        escribir("#telefono", "5512345678");
        pulsar("#guardar");
        esperar(() -> tabla() != null && tabla().getItems().size() == 1 && tabla().getSelectionModel().getSelectedItem() != null);
        assertNull(enVentana(() -> nodo("#guardar")), "la hoja debe cerrarse al guardar");

        pulsar("#editar");
        escribir("#nombre", "María Gómez Ruiz");
        pulsar("#guardar");
        esperar(() -> tabla().getItems().getFirst().nombre().equals("María Gómez Ruiz"));

        pulsar("#irInicio");
        esperar(() -> nodo("#sociosActivos") != null && texto("#sociosActivos").equals("1"));
        escribir("#busqueda", "nadie"); // Buscar desde Inicio lleva a Socios.
        esperar(() -> nodo("#tabla") != null);
        esperar(() -> tabla().getItems().isEmpty());
        escribir("#busqueda", "maria");
        esperar(() -> tabla().getItems().size() == 1);

        pulsar("#irReportes");
        esperar(() -> nodo("#totalAltas") != null && texto("#totalAltas").equals("1"));
        assertEquals("0", enVentana(() -> texto("#altasInactivas")));
        pulsar("#irConfiguracion");
        assertEquals("Gym Prueba", enVentana(() -> texto("#gimnasio")));
        pulsar("#cambiarClave");
        esperar(() -> nodo("#actual") != null);
        pulsar("#cancelarHoja");
        pulsar("#irEmpleados");
        esperar(() -> nodo("#nuevaCuenta") != null);
        pulsar("#nuevaCuenta");
        escribir("#nombreCuenta", "Pedro Ruiz");
        escribir("#acceso", "pedro");
        escribir("#contrasena", "recepcion-77");
        escribir("#repetida", "recepcion-77");
        pulsar("#guardarHoja");
        esperar(() -> ((TableView<?>) nodo("#tablaUsuarios")).getItems().size() == 2);
        pulsar("#irBitacora");
        esperar(() -> nodo("#tablaEventos") != null && ((TableView<?>) nodo("#tablaEventos")).getItems().size() == 4);

        // El empleado no ve las opciones del administrador.
        enVentana(() -> { ((MenuButton) nodo("#menuUsuario")).getItems().getLast().fire(); return null; });
        esperar(() -> nodo("#olvido") != null);
        escribir("#acceso", "pedro");
        escribir("#contrasena", "recepcion-77");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#irSocios") != null);
        assertFalse(enVentana(() -> nodo("#irEmpleados").isVisible() || nodo("#irBitacora").isVisible()));
        assertFalse(enVentana(() -> nodo("#irReportes").isVisible()));
        pulsar("#irSocios");
        esperar(() -> tabla() != null && tabla().getItems().size() == 1);
        assertFalse(enVentana(() -> nodo("#estado").isVisible()));

        // Si le quitan el acceso con la sesión abierta, se cierra y no queda nada cargado.
        var servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().actual().orElseThrow();
        var laura = servicios.accesoDe().apply(negocio).entrar("laura", "gimnasio-2026");
        var cuentas = servicios.sesionDe().apply(negocio, laura).usuarios();
        cuentas.cambiarEstado(cuentas.listar().stream().filter(u -> u.acceso().equals("pedro")).findFirst()
                .orElseThrow(), false);
        pulsar("#irSocios");
        esperar(() -> nodo("#olvido") != null);
        assertNull(enVentana(this::tabla));
    }

    private Node nodo(String id) {
        escena.getRoot().applyCss(); // Sin ventana visible, los paneles no crean su contenido solos.
        escena.getRoot().layout();
        return escena.lookup(id);
    }

    private String texto(String id) {
        return ((Label) nodo(id)).getText();
    }

    @SuppressWarnings("unchecked")
    private TableView<Socio> tabla() {
        return (TableView<Socio>) nodo("#tabla");
    }

    private void pulsar(String id) throws Exception {
        enVentana(() -> {
            Button boton = (Button) nodo(id);
            assertFalse(boton.isDisabled(), id + " está deshabilitado");
            boton.fire();
            return null;
        });
    }

    private void escribir(String id, String valor) throws Exception {
        enVentana(() -> { ((TextInputControl) nodo(id)).setText(valor); return null; });
    }

    private static <T> T enVentana(Callable<T> accion) throws Exception {
        var resultado = new CompletableFuture<T>();
        Platform.runLater(() -> {
            try {
                resultado.complete(accion.call());
            } catch (Throwable e) {
                resultado.completeExceptionally(e);
            }
        });
        return resultado.get(10, TimeUnit.SECONDS);
    }

    private static void esperar(Callable<Boolean> condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!enVentana(condicion)) {
            assertTrue(System.nanoTime() < limite, "La pantalla no llegó al estado esperado");
            Thread.sleep(30);
        }
    }
}
