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
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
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
        var reportes = new ReportesController(servicios.sesionDe().apply(negocio, admin).reportes(), hoy::get);
        escena = enVentana(() -> new Scene(Vistas.cargar("reportes", reportes)));

        hoy.set(LocalDate.of(2026, 12, 15));
        assertEquals(hoy.get(), enVentana(() -> { reportes.actualizar(); return fecha("#hasta").getValue(); }));
        esperar(() -> !nodo("#periodo").isDisabled());

        var elegida = LocalDate.of(2026, 12, 10);
        assertEquals(elegida, enVentana(() -> {
            fecha("#hasta").setValue(elegida);
            reportes.actualizar();
            return fecha("#hasta").getValue();
        }));
        esperar(() -> !nodo("#periodo").isDisabled()); // Deja terminar la consulta antes de borrar la base.
    }

    @Test
    void restaurarPideLaContrasenaYRegresaAlAcceso() throws Exception {
        var anteriores = Composicion.abrir(carpeta);
        var negocio = anteriores.negocios().crear("Gym");
        var admin = anteriores.accesoDe().apply(negocio)
                .crearAdministrador("Laura", "laura", "gimnasio-2026", "gimnasio-2026").autenticado();
        anteriores.respaldos().cerrar(); // Deja la copia del día, todavía sin socios.
        anteriores.sesionDe().apply(negocio, admin).socios()
                .registrar(new mx.gestiongym.dominio.DatosSocio("Ana", null, null, null));

        Navegador navegador = enVentana(Navegador::new);
        escena = navegador.escena();
        enVentana(() -> { navegador.iniciar(() -> Composicion.abrir(carpeta)); return null; });
        esperar(() -> nodo("#olvido") != null);
        escribir("#acceso", "laura");
        escribir("#contrasena", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#sociosActivos") != null && texto("#sociosActivos").equals("1"));
        pulsar("#irConfiguracion");
        pulsar("#eliminarSocios");
        esperar(() -> nodo("#claveEliminar") != null);
        assertEquals("Eliminar 1 socio", enVentana(() -> ((Button) nodo("#guardarHoja")).getText()));
        escribir("#claveEliminar", "equivocada-2026");
        pulsar("#guardarHoja");
        esperar(() -> !texto("#errorHoja").isEmpty() && !nodo("#guardarHoja").isDisabled());
        escribir("#claveEliminar", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#guardarHoja") == null && texto("#avisoEliminacion").startsWith("Se eliminó 1 socio."));
        pulsar("#eliminarSocios");
        esperar(() -> texto("#avisoEliminacion").equals("No hay socios por eliminar."));
        pulsar("#irInicio");
        esperar(() -> texto("#sociosActivos").equals("0"));
        pulsar("#irConfiguracion");
        pulsar("#restaurar");
        esperar(() -> nodo("#copiaRespaldo") != null);
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("Elige una copia"));
        enVentana(() -> {
            ((javafx.scene.control.ComboBox<?>) nodo("#copiaRespaldo")).getSelectionModel().select(1); // La 0 es la de antes de eliminar.
            return null;
        });
        esperar(() -> texto("#contenidoRespaldo").startsWith("Gym · 0 socios"));
        escribir("#claveRestaurar", "equivocada-2026");
        pulsar("#guardarHoja");
        esperar(() -> !texto("#errorHoja").isEmpty() && !nodo("#guardarHoja").isDisabled());
        escribir("#claveRestaurar", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#olvido") != null);
        escribir("#acceso", "laura");
        escribir("#contrasena", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#sociosActivos") != null && texto("#sociosActivos").equals("0"));

        // Termina la sesión y las consultas pendientes antes de borrar la base.
        enVentana(() -> { ((MenuButton) nodo("#menuUsuario")).getItems().getLast().fire(); return null; });
        esperar(() -> nodo("#olvido") != null);
        var pendientes = new CompletableFuture<Void>();
        enVentana(() -> { Tareas.ejecutar(() -> null, listo -> pendientes.complete(null), error -> { }); return null; });
        pendientes.get(10, TimeUnit.SECONDS);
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

        pulsar("#irReportes");
        esperar(() -> nodo("#totalAltas") != null && texto("#totalAltas").equals("1"));
        assertEquals("Activos hoy: 1 · Inactivos: 0", enVentana(() -> texto("#estadoAltas")));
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

        pulsar("#irConfiguracion");
        pulsar("#editarGimnasio");
        esperar(() -> nodo("#nombrePerfil") != null);
        escribir("#nombrePerfil", "Gym Central");
        escribir("#clavePerfil", "equivocada");
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("contraseña no es correcta"));
        assertEquals("Gym Prueba", enVentana(() -> texto("#nombreGimnasio")));
        escribir("#clavePerfil", "gimnasio-2026");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#nombrePerfil") == null && texto("#gimnasio").equals("Gym Central"));
        assertEquals("Gym Central", enVentana(() -> texto("#nombreGimnasio")));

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
        esperar(() -> nodo("#campoSocio") != null && texto("#resultadoEntrada").contains("Quién"));
        escribir("#campoSocio", "5512345678");
        pulsar("#registrarEntrada");
        esperar(() -> texto("#resultadoEntrada").contains("María Gómez Ruiz") && texto("#conteoVisitas").startsWith("1 "));

        // Con parte del nombre aparece en la lista; Enter la propone y el segundo Enter avisa que ya entró.
        escribir("#campoSocio", "gomez");
        esperar(() -> nodo("#panelCandidatos").isVisible()
                && ((TableView<?>) nodo("#tablaCandidatos")).getItems().size() == 1);
        pulsar("#registrarEntrada");
        esperar(() -> texto("#resultadoEntrada").contains("¿Es esta persona?"));
        pulsar("#registrarEntrada");
        esperar(() -> texto("#resultadoEntrada").startsWith("Ya visitó hoy · María") && nodo("#panelVisitas").isVisible()
                && texto("#conteoVisitas").startsWith("1 "));

        // Una entrada equivocada se anula con motivo y el socio puede volver a registrarse.
        assertFalse(enVentana(() -> nodo("#buscador").isVisible()), "Visitas tiene su propio buscador");
        assertTrue(enVentana(() -> nodo("#anularVisita").isDisabled()));
        enVentana(() -> { ((TableView<?>) nodo("#tablaVisitas")).getSelectionModel().select(0); return null; });
        pulsar("#anularVisita");
        pulsar("#guardarHoja");
        esperar(() -> texto("#errorHoja").contains("motivo"));
        escribir("#motivoVisita", "Era otra persona");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#guardarHoja") == null && texto("#conteoVisitas").startsWith("0 "));
        escribir("#campoSocio", "1");
        pulsar("#registrarEntrada");
        esperar(() -> texto("#conteoVisitas").startsWith("1 "));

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
        pulsar("#irReportes");
        esperar(() -> texto("#totalIngresos").equals("$500.50") && texto("#totalVisitas").equals("2"));
        enVentana(() -> { nodo("#verHoy").requestFocus(); return null; });
        pulsar("#verHoy");
        esperar(() -> !nodo("#periodo").isDisabled() && texto("#totalCobros").equals("2 cobros"));
        assertEquals("verHoy", enVentana(() -> escena.getFocusOwner().getId()));
        assertTrue(enVentana(() -> ((MenuButton) nodo("#campana")).getItems().getFirst().isDisable()
                && !nodo("#punto").isVisible()), "la mensualidad recién pagada no genera avisos");

        // Importar: primero se revisa; lo repetido y lo que tiene errores no entra.
        pulsar("#irSocios");
        pulsar("#importar");
        escribir("#lista", "Luis Pérez 5587654321\nMaría Gómez Ruiz\nEva 31/02/2027");
        pulsar("#continuarImportar");
        esperar(() -> nodo("#pasoRevision").isVisible());
        assertTrue(enVentana(() -> texto("#resumen")).startsWith("Se importarán 1 de 3"));
        pulsar("#continuarImportar");
        esperar(() -> nodo("#lista") == null && tabla().getItems().size() == 2);

        // El empleado no ve las opciones del administrador.
        enVentana(() -> { ((MenuButton) nodo("#menuUsuario")).getItems().getLast().fire(); return null; });
        esperar(() -> nodo("#olvido") != null);
        assertEquals("Gym Central", enVentana(() -> texto("#nombreGimnasio")), "el acceso usa el nombre nuevo");
        escribir("#acceso", "pedro");
        escribir("#contrasena", "recepcion-77");
        pulsar("#guardarHoja");
        esperar(() -> nodo("#irSocios") != null);
        esperar(() -> texto("#visitasHoy").equals("2"));
        assertEquals("—", enVentana(() -> texto("#ingresosHoy")));
        pulsar("#irConfiguracion");
        assertEquals("Gym Central", enVentana(() -> texto("#gimnasio")));
        assertFalse(enVentana(() -> nodo("#editarGimnasio").isVisible() || nodo("#eliminacion").isVisible()));
        pulsar("#irVisitas");
        assertFalse(enVentana(() -> nodo("#cambiarPrecio").isVisible() || nodo("#anularVisita").isVisible()));
        assertFalse(enVentana(() -> nodo("#irEmpleados").isVisible() || nodo("#irBitacora").isVisible()
                || nodo("#irMembresias").isVisible() || nodo("#irPagos").isVisible()
                || nodo("#irReportes").isVisible()));
        pulsar("#irSocios");
        esperar(() -> tabla() != null && tabla().getItems().size() == 2);
        assertFalse(enVentana(() -> nodo("#estado").isVisible() || nodo("#importar").isVisible()));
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
