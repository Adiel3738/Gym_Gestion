package mx.gestiongym.presentacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;

/** Marco de la aplicación: menú, buscador, modo oscuro y hojas superpuestas. */
public class PrincipalController {

    private static final int AVISOS = 8;
    private static final PseudoClass ACTIVA = PseudoClass.getPseudoClass("activa");

    private final Servicios.DeSesion sesion;
    private final Runnable alSalir;
    private final Runnable alRestaurar;
    private final InicioController inicio;
    private Negocio negocio;
    private final ReportesController reportes;
    private Parent vistaReportes;
    private Parent vistaConfiguracion;
    private final SociosController socios;
    private final EmpleadosController empleados;
    private final BitacoraController bitacora;
    private Parent vistaInicio;
    private final PlanesController planes;
    private final PagosController pagos;
    private Parent vistaPlanes;
    private Parent vistaPagos;
    private final VisitasController visitas;
    private Parent vistaVisitas;
    private Parent vistaSocios;
    private Parent vistaEmpleados;
    private Parent vistaBitacora;

    @FXML private BorderPane marco;
    @FXML private StackPane contenido;
    @FXML private StackPane capa;
    @FXML private Label seccion;
    @FXML private Firma firma;
    @FXML private HBox buscador;
    @FXML private TextField busqueda;
    @FXML private Button irInicio;
    @FXML private Button irSocios;
    @FXML private Button irMembresias;
    @FXML private Button irPagos;
    @FXML private Button irVisitas;
    @FXML private Button irEmpleados;
    @FXML private Button irBitacora;
    @FXML private Button irReportes;
    @FXML private Button irConfiguracion;
    @FXML private MenuButton campana;
    @FXML private Region punto;
    @FXML private MenuButton menuUsuario;
    @FXML private MenuItem opcionCodigo;
    @FXML private ToggleButton modoOscuro;

    PrincipalController(Negocio negocio, Servicios.DeSesion sesion, Runnable alSalir, Runnable alRestaurar) {
        this.sesion = sesion;
        this.negocio = negocio;
        reportes = new ReportesController(sesion.reportes(), LocalDate::now);
        this.alSalir = alSalir;
        this.alRestaurar = alRestaurar;
        inicio = new InicioController(this, sesion);
        socios = new SociosController(this, sesion.socios(), sesion.cobros(), puede(Permiso.CAMBIAR_ESTADO_SOCIOS),
                puede(Permiso.IMPORTAR_SOCIOS));
        planes = new PlanesController(this, sesion.planes());
        pagos = new PagosController(this, sesion.cobros());
        visitas = new VisitasController(this, sesion.visitas(), puede(Permiso.GESTIONAR_PLANES),
                puede(Permiso.ANULAR_VISITAS));
        empleados = new EmpleadosController(this, sesion);
        bitacora = new BitacoraController(sesion.bitacora());
    }

    @FXML
    private void initialize() {
        actualizarGimnasio(negocio);
        vistaInicio = Vistas.cargar("inicio", inicio);
        vistaSocios = Vistas.cargar("socios", socios);
        vistaPlanes = Vistas.cargar("membresias", planes);
        vistaPagos = Vistas.cargar("pagos", pagos);
        vistaVisitas = Vistas.cargar("visitas", visitas);
        permitir(irMembresias, Permiso.GESTIONAR_PLANES);
        permitir(irPagos, Permiso.GESTIONAR_PAGOS);
        vistaEmpleados = Vistas.cargar("empleados", empleados);
        vistaBitacora = Vistas.cargar("bitacora", bitacora);
        vistaReportes = Vistas.cargar("reportes", reportes);
        vistaConfiguracion = Vistas.cargar("configuracion", new ConfiguracionController(
                this, sesion.usuario(), modoOscuro.selectedProperty(), "Versión " + leerVersion(), sesion.respaldos(),
                sesion.perfilGimnasio(), sesion.socios()));
        permitir(irReportes, Permiso.VER_REPORTES);
        permitir(irEmpleados, Permiso.GESTIONAR_USUARIOS);
        permitir(irBitacora, Permiso.VER_BITACORA);
        opcionCodigo.setVisible(puede(Permiso.GESTIONAR_USUARIOS));
        menuUsuario.setText(sesion.usuario().nombre());
        menuUsuario.setGraphic(Vistas.avatar(sesion.usuario().nombre()));
        busqueda.textProperty().addListener((o, antes, ahora) -> {
            if (!ahora.isBlank()) {
                mostrar(vistaSocios, irSocios, "Socios");
            }
            socios.filtrar(ahora);
        });
        cerrarHoja();
        mostrarInicio();
    }

    Negocio negocio() {
        return negocio;
    }

    void actualizarGimnasio(Negocio cambios) {
        negocio = cambios;
        firma.mostrar(negocio);
        Firma.enVentana(firma.getScene(), negocio);
    }

    /** Lo que requiere que la vista ya esté dentro de la ventana. */
    void conectar(Scene escena) {
        modoOscuro.setSelected(Apariencia.oscuro());
        modoOscuro.selectedProperty().addListener((o, antes, oscuro) -> {
            Apariencia.guardar(oscuro);
            Apariencia.aplicar(escena, oscuro);
        });
        escena.getAccelerators().put(KeyCombination.valueOf("Shortcut+K"), () -> {
            if (capa.isVisible()) {
                return;
            }
            if (!buscador.isVisible()) {
                visitas.enfocar();
            } else {
                busqueda.requestFocus();
                busqueda.selectAll();
            }
        });
    }

    @FXML
    void mostrarInicio() {
        busqueda.clear();
        inicio.actualizar();
        mostrar(vistaInicio, irInicio, "Inicio");
    }

    @FXML
    void mostrarSocios() {
        socios.actualizar();
        mostrar(vistaSocios, irSocios, "Socios");
    }

    void elegirSocioParaCobrar() {
        mostrarSocios();
        socios.pedirSocioParaCobrar();
    }

    /** Llega desde Visitas cuando un socio sin pagar quiere entrar. */
    void cobrarA(Socio socio) {
        busqueda.clear();
        mostrarSocios();
        socios.cobrarA(socio);
    }

    @FXML
    void mostrarVisitas() {
        mostrar(vistaVisitas, irVisitas, "Visitas");
        visitas.abrir();
    }

    @FXML
    private void mostrarMembresias() {
        planes.actualizar("");
        mostrar(vistaPlanes, irMembresias, "Membresías");
    }

    @FXML
    private void mostrarPagos() {
        pagos.actualizar("");
        mostrar(vistaPagos, irPagos, "Pagos");
    }

    @FXML
    private void mostrarEmpleados() {
        empleados.actualizar("");
        mostrar(vistaEmpleados, irEmpleados, "Empleados");
    }

    @FXML
    private void mostrarBitacora() {
        bitacora.actualizar();
        mostrar(vistaBitacora, irBitacora, "Bitácora");
    }

    @FXML
    private void mostrarReportes() {
        mostrar(vistaReportes, irReportes, "Reportes");
        reportes.actualizar();
    }

    @FXML
    private void mostrarConfiguracion() {
        mostrar(vistaConfiguracion, irConfiguracion, "Configuración");
    }

    /** Los datos ya son otros, también las cuentas: hay que empezar desde el acceso. */
    void restaurado() {
        alRestaurar.run();
    }

    @FXML
    private void cerrarSesion() {
        alSalir.run();
    }

    @FXML
    void cambiarContrasena() {
        Hoja hoja = new Hoja("Cambiar contraseña", null);
        var actual = hoja.secreto("actual", "Contraseña actual");
        var nueva = hoja.secreto("contrasena", "Contraseña nueva");
        var repetida = hoja.secreto("repetida", "Repite la contraseña nueva");
        hoja.acciones("Cambiar", () -> {
            String a = actual.getText();
            String n = nueva.getText();
            String r = repetida.getText();
            return () -> {
                sesion.acceso().cambiarPropia(sesion.autenticado(), a, n, r);
                return null;
            };
        }, listo -> cerrarHoja(), "Cancelar", this::cerrarHoja);
        abrirHoja(hoja);
    }

    @FXML
    void generarCodigo() {
        Hoja hoja = new Hoja("Código de recuperación",
                "Confirma tu contraseña para recibir un código nuevo. El anterior dejará de funcionar.");
        var contrasena = hoja.secreto("contrasena", "Contraseña");
        hoja.acciones("Generar código", () -> {
            String c = contrasena.getText();
            return () -> sesion.acceso().generarCodigo(sesion.autenticado(), c);
        }, datos -> abrirHoja(PantallasAcceso.hojaCodigo(datos, listo -> cerrarHoja())), "Cancelar", this::cerrarHoja);
        abrirHoja(hoja);
    }

    private boolean puede(Permiso permiso) {
        return sesion.usuario().rol().puede(permiso);
    }

    private void permitir(Button opcion, Permiso permiso) {
        opcion.setVisible(puede(permiso));
        opcion.setManaged(puede(permiso));
    }

    /** Abre el formulario; con null registra a un socio nuevo. */
    void abrirFormulario(Socio socio) {
        var formulario = new FormularioSocioController(sesion.socios(), socio, guardado -> {
            cerrarHoja();
            if (socio == null) {
                busqueda.clear(); // Un filtro activo podría ocultar al socio recién registrado.
            }
            mostrar(vistaSocios, irSocios, "Socios");
            socios.mostrarGuardado(guardado, socio == null);
        }, () -> {
            cerrarHoja();
            socios.actualizar();
        });
        superponer(Vistas.cargar("formulario-socio", formulario));
        formulario.enfocar();
    }

    void abrirImportacion() {
        superponer(Vistas.cargar("importar", new ImportarController(sesion.importacion(), total -> {
            cerrarHoja();
            busqueda.clear();
            mostrarSocios();
            socios.mostrarImportados(total);
        }, this::cerrarHoja)));
    }

    void abrirHoja(Hoja hoja) {
        superponer(hoja);
        hoja.enfocar();
    }

    private void superponer(Parent vista) {
        capa.getChildren().setAll(vista);
        capa.setVisible(true);
        marco.setDisable(true);
    }

    void cerrarHoja() {
        capa.getChildren().clear();
        capa.setVisible(false);
        marco.setDisable(false);
    }

    private void mostrar(Parent vista, Button opcion, String titulo) {
        if (!contenido.getChildren().contains(vista)) {
            actualizarAvisos();
        }
        contenido.getChildren().setAll(vista);
        seccion.setText(titulo);
        // Visitas tiene su propio buscador, que registra la entrada; dos juntos confunden.
        buscador.setVisible(vista != vistaVisitas);
        buscador.setManaged(vista != vistaVisitas);
        for (Button b : List.of(irInicio, irSocios, irMembresias, irVisitas, irPagos, irEmpleados,
                irBitacora, irReportes, irConfiguracion)) {
            b.pseudoClassStateChanged(ACTIVA, b == opcion);
        }
    }

    private record Avisos(List<Socio> porVencer, boolean revisarRespaldo) {
    }

    /** Membresías por vencer y fallas de respaldo. Se revisan al cambiar de pantalla; elegir una membresía abre su cobro. */
    private void actualizarAvisos() {
        Tareas.ejecutar(() -> new Avisos(sesion.socios().resumen().porVencer(),
                puede(Permiso.GESTIONAR_RESPALDOS) && sesion.respaldos().requiereAtencion()), datos -> {
            var socios = datos.porVencer();
            int total = socios.size() + (datos.revisarRespaldo() ? 1 : 0);
            punto.setVisible(total > 0);
            campana.setAccessibleText(total == 0 ? "Avisos: ninguno" : "Avisos: " + total);
            List<MenuItem> avisos = new ArrayList<>();
            if (datos.revisarRespaldo()) {
                MenuItem aviso = new MenuItem("Revisa los respaldos en Configuración");
                aviso.setOnAction(e -> mostrarConfiguracion());
                avisos.add(aviso);
            }
            socios.stream().limit(AVISOS).forEach(s -> {
                MenuItem aviso = new MenuItem(s.nombre() + " · vence "
                        + Vistas.plazo(s.pagadoHasta()).toLowerCase(Vistas.MEXICO));
                aviso.setOnAction(e -> cobrarA(s));
                avisos.add(aviso);
            });
            if (socios.isEmpty() || socios.size() > AVISOS) {
                MenuItem nota = new MenuItem(socios.isEmpty() ? "No hay membresías por vencer"
                        : "Y " + (socios.size() - AVISOS) + " más");
                nota.setDisable(true);
                avisos.add(nota);
            }
            campana.getItems().setAll(avisos);
        }, error -> punto.setVisible(false));
    }

    private static String leerVersion() {
        Properties datos = new Properties();
        try (var entrada = PrincipalController.class.getResourceAsStream("/app.properties")) {
            datos.load(entrada);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return datos.getProperty("version");
    }
}
