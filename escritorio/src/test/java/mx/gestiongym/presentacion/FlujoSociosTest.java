package mx.gestiongym.presentacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Recorre las pantallas reales: configurar, registrar, corregir un error, editar y buscar. */
class FlujoSociosTest {

    @TempDir Path carpeta;
    private Scene escena;

    @Test
    void flujoCompleto() throws Exception {
        Platform.startup(() -> { });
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
        escribir("#contrasena", "gimnasio");
        assertFalse(enVentana(() -> nodo("#contrasenaLegible").isVisible()), "empieza oculta");
        alternar("#contrasenaVer");
        assertTrue(enVentana(() -> nodo("#contrasenaLegible").isVisible() && !nodo("#contrasena").isVisible()));
        escribir("#contrasenaLegible", "gimnasio-2026"); // Lo escrito a la vista es lo que se guarda.
        alternar("#contrasenaVer");
        assertTrue(enVentana(() -> nodo("#contrasena").isVisible() && !nodo("#contrasenaLegible").isVisible()));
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

        // Crear un plan y cobrar la membresía; la forma de pago no viene elegida.
        pulsar("#irMembresias");
        esperar(() -> nodo("#nuevoPlan") != null);
        pulsar("#nuevoPlan");
        escribir("#nombrePlan", "Mensual");
        escribir("#precioPlan", "450,50");
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("precio"));
        escribir("#precioPlan", "450.50");
        pulsar("#guardarHoja");
        esperar(() -> ((TableView<?>) nodo("#tablaPlanes")).getItems().size() == 1);
        pulsar("#irSocios");
        esperar(() -> tabla() != null && tabla().getItems().size() == 1);
        assertFalse(enVentana(() -> tabla().getItems().getFirst().pagado(java.time.LocalDate.now())));

        // Sin pagar no entra; desde Visitas se abre su cobro.
        pulsar("#irInicio");
        pulsar("#registrarEntrada");
        esperar(() -> nodo("#campoSocio") != null);
        assertFalse(enVentana(() -> nodo("#cobrarSocio").isVisible()));
        escribir("#campoSocio", "1");
        pulsar("#registrarEntrada");
        esperar(() -> texto("#resultadoEntrada").contains("No pagado"));
        pulsar("#cobrarSocio");
        esperar(() -> nodo("#resumenCobro") != null && texto("#resumenCobro").contains("$450.50"));
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("forma de pago"));
        enVentana(() -> { ((javafx.scene.control.ComboBox<?>) nodo("#formaCobro")).getSelectionModel().select(0); return null; });
        pulsar("#guardarHoja");
        esperar(() -> nodo("#guardarHoja") == null
                && tabla().getItems().getFirst().pagado(java.time.LocalDate.now()));
        pulsar("#irVisitas");
        esperar(() -> nodo("#campoSocio") != null && texto("#resultadoEntrada").contains("Hola"));
        escribir("#campoSocio", "5512345678");
        pulsar("#registrarEntrada");
        esperar(() -> texto("#resultadoEntrada").contains("María Gómez Ruiz") && texto("#conteoVisitas").startsWith("1 "));

        // La visita suelta no se puede cobrar hasta que tenga precio.
        assertTrue(enVentana(() -> nodo("#cobrarVisita").isDisabled()));
        pulsar("#cambiarPrecio");
        escribir("#precioSuelta", "50");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#guardarHoja") == null && !nodo("#cobrarVisita").isDisabled());
        pulsar("#cobrarVisita");
        enVentana(() -> { ((javafx.scene.control.ComboBox<?>) nodo("#formaVisita")).getSelectionModel().select(0); return null; });
        pulsar("#guardarHoja");
        esperar(() -> nodo("#guardarHoja") == null && texto("#conteoVisitas").startsWith("2 "));
        pulsar("#irPagos");
        esperar(() -> nodo("#tablaPagos") != null && ((TableView<?>) nodo("#tablaPagos")).getItems().size() == 2);
        enVentana(() -> { ((TableView<?>) nodo("#tablaPagos")).getSelectionModel().select(0); return null; });
        assertEquals("Cobró Laura Díaz", enVentana(() -> texto("#detallePago")));
        pulsar("#irInicio");
        esperar(() -> texto("#visitasHoy").equals("2") && texto("#ingresosHoy").equals("$500.50"));

        // El empleado no ve las opciones del administrador.
        enVentana(() -> { ((MenuButton) nodo("#menuUsuario")).getItems().getLast().fire(); return null; });
        esperar(() -> nodo("#olvido") != null);
        escribir("#acceso", "pedro");
        escribir("#contrasena", "recepcion-77");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#irSocios") != null);
        esperar(() -> texto("#visitasHoy").equals("2"));
        assertEquals("—", enVentana(() -> texto("#ingresosHoy")));
        pulsar("#irVisitas");
        assertFalse(enVentana(() -> nodo("#cambiarPrecio").isVisible()));
        assertFalse(enVentana(() -> nodo("#irEmpleados").isVisible() || nodo("#irBitacora").isVisible()
                || nodo("#irMembresias").isVisible() || nodo("#irPagos").isVisible()));
        pulsar("#irSocios");
        esperar(() -> tabla() != null && tabla().getItems().size() == 1);
        assertFalse(enVentana(() -> nodo("#estado").isVisible()));
        assertTrue(enVentana(() -> nodo("#cobrar").isVisible()));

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

        // Una administradora sin código lo recibe al entrar. Al quitarle el rol, la bitácora se cierra sola.
        cuentas.crear(new DatosUsuario("Sara", "sara", Rol.ADMINISTRADOR), "gimnasio-2027", "gimnasio-2027");
        escribir("#acceso", "sara");
        escribir("#contrasena", "gimnasio-2027");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#codigo") != null);
        pulsar("#guardarHoja");
        esperar(() -> nodo("#irBitacora") != null);
        pulsar("#irBitacora");
        esperar(() -> nodo("#tablaEventos") != null && !((TableView<?>) nodo("#tablaEventos")).getItems().isEmpty());
        cuentas.editar(cuentas.listar().stream().filter(u -> u.acceso().equals("sara")).findFirst()
                .orElseThrow(), "Sara", Rol.EMPLEADO);
        esperar(() -> nodo("#olvido") != null);
        assertNull(enVentana(() -> nodo("#tablaEventos")));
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

    private void alternar(String id) throws Exception {
        enVentana(() -> { ((javafx.scene.control.ToggleButton) nodo(id)).fire(); return null; });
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
