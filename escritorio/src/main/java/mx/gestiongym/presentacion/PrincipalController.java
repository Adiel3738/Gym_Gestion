package mx.gestiongym.presentacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Properties;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Socio;

/** Marco de la aplicación: menú, buscador, modo oscuro y hojas superpuestas. */
public class PrincipalController {

    private static final PseudoClass ACTIVA = PseudoClass.getPseudoClass("activa");

    private final SocioServicio servicio;
    private final InicioController inicio;
    private final SociosController socios;
    private Parent vistaInicio;
    private Parent vistaSocios;

    @FXML private BorderPane marco;
    @FXML private StackPane contenido;
    @FXML private StackPane capa;
    @FXML private Label seccion;
    @FXML private Label version;
    @FXML private TextField busqueda;
    @FXML private Button irInicio;
    @FXML private Button irSocios;
    @FXML private ToggleButton modoOscuro;

    PrincipalController(Negocio negocio, SocioServicio servicio) {
        this.servicio = servicio;
        inicio = new InicioController(this, negocio, servicio);
        socios = new SociosController(this, servicio);
    }

    @FXML
    private void initialize() {
        vistaInicio = Vistas.cargar("inicio", inicio);
        vistaSocios = Vistas.cargar("socios", socios);
        version.setText("Gym_Gestion v" + leerVersion());
        busqueda.textProperty().addListener((o, antes, ahora) -> {
            if (!ahora.isBlank()) {
                mostrar(vistaSocios, irSocios, "Socios");
            }
            socios.filtrar(ahora);
        });
        cerrarHoja();
        mostrarInicio();
    }

    /** Lo que requiere que la vista ya esté dentro de la ventana. */
    void conectar(Scene escena) {
        modoOscuro.setSelected(Apariencia.oscuro());
        modoOscuro.selectedProperty().addListener((o, antes, oscuro) -> {
            Apariencia.guardar(oscuro);
            Apariencia.aplicar(escena, oscuro);
        });
        escena.getAccelerators().put(KeyCombination.valueOf("Shortcut+K"), () -> {
            if (!capa.isVisible()) {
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

    /** Abre el formulario; con null registra a un socio nuevo. */
    void abrirFormulario(Socio socio) {
        var formulario = new FormularioSocioController(servicio, socio, guardado -> {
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
        capa.getChildren().setAll(Vistas.cargar("formulario-socio", formulario));
        capa.setVisible(true);
        marco.setDisable(true);
        formulario.enfocar();
    }

    private void cerrarHoja() {
        capa.getChildren().clear();
        capa.setVisible(false);
        marco.setDisable(false);
    }

    private void mostrar(Parent vista, Button opcion, String titulo) {
        contenido.getChildren().setAll(vista);
        seccion.setText(titulo);
        irInicio.pseudoClassStateChanged(ACTIVA, opcion == irInicio);
        irSocios.pseudoClassStateChanged(ACTIVA, opcion == irSocios);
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
