package mx.gestiongym.presentacion;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.aplicacion.SocioServicio;

public class SociosController {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final PseudoClass INACTIVO = PseudoClass.getPseudoClass("inactivo");

    private final Negocio negocio;
    private final SocioServicio servicio;
    private final PauseTransition espera = new PauseTransition(Duration.millis(200));
    private int consulta;
    private Socio enEdicion;

    @FXML private Label nombreNegocio;
    @FXML private TextField busqueda;
    @FXML private CheckBox verInactivos;
    @FXML private Button editar;
    @FXML private Button estado;
    @FXML private Label mensaje;
    @FXML private Label vacio;
    @FXML private Label conteo;
    @FXML private VBox lista;
    @FXML private TableView<Socio> tabla;
    @FXML private TableColumn<Socio, Number> colNumero;
    @FXML private TableColumn<Socio, String> colNombre;
    @FXML private TableColumn<Socio, String> colTelefono;
    @FXML private TableColumn<Socio, String> colAlta;
    @FXML private TableColumn<Socio, String> colEstado;
    @FXML private StackPane hoja;
    @FXML private Label tituloFormulario;
    @FXML private TextField nombre;
    @FXML private TextField telefono;
    @FXML private TextField correo;
    @FXML private TextArea observaciones;
    @FXML private Label errorFormulario;
    @FXML private Button guardar;
    @FXML private Button cancelar;

    SociosController(Negocio negocio, SocioServicio servicio) {
        this.negocio = negocio;
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        nombreNegocio.setText(negocio.nombre());
        colNumero.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().numero()));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colTelefono.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().telefono()));
        colAlta.setCellValueFactory(f -> new ReadOnlyStringWrapper(FECHA.format(f.getValue().creado())));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().activo() ? "Activo" : "Inactivo"));

        var seleccion = tabla.getSelectionModel().selectedItemProperty();
        editar.disableProperty().bind(seleccion.isNull());
        estado.disableProperty().bind(seleccion.isNull());
        estado.textProperty().bind(Bindings.createStringBinding(
                () -> seleccion.get() == null || seleccion.get().activo() ? "Dar de baja" : "Reactivar", seleccion));
        tabla.setRowFactory(t -> crearFila());

        espera.setOnFinished(e -> cargar(null));
        busqueda.textProperty().addListener((o, antes, ahora) -> espera.playFromStart());
        verInactivos.selectedProperty().addListener((o, antes, ahora) -> cargar(null));
        mostrarFormulario(false);
        cargar(null);
    }

    private TableRow<Socio> crearFila() {
        TableRow<Socio> fila = new TableRow<>() {
            @Override
            protected void updateItem(Socio socio, boolean sinDatos) {
                super.updateItem(socio, sinDatos);
                pseudoClassStateChanged(INACTIVO, !sinDatos && socio != null && !socio.activo());
            }
        };
        fila.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && !fila.isEmpty()) {
                editarSocio();
            }
        });
        return fila;
    }

    private void cargar(String idSeleccionado) {
        int actual = ++consulta;
        String texto = busqueda.getText();
        boolean inactivos = verInactivos.isSelected();
        Tareas.ejecutar(() -> servicio.buscar(texto, inactivos), socios -> {
            if (actual != consulta) {
                return; // Ya hay una búsqueda más reciente.
            }
            tabla.getSelectionModel().clearSelection();
            tabla.getItems().setAll(socios);
            vacio.setText(texto.isBlank() ? "No hay socios para mostrar. Usa «Nuevo socio» para registrar uno."
                    : "No hay socios que coincidan con la búsqueda.");
            conteo.setText(socios.size() == SocioServicio.LIMITE
                    ? "Se muestran los primeros " + SocioServicio.LIMITE + ". Usa la búsqueda para encontrar a otro."
                    : socios.size() == 1 ? "1 socio" : socios.size() + " socios");
            socios.stream().filter(s -> s.id().equals(idSeleccionado)).findFirst().ifPresent(s -> {
                tabla.getSelectionModel().select(s);
                tabla.scrollTo(s);
            });
        }, mensaje::setText);
    }

    @FXML
    private void nuevoSocio() {
        abrir(null);
    }

    @FXML
    private void editarSocio() {
        abrir(tabla.getSelectionModel().getSelectedItem());
    }

    private void abrir(Socio socio) {
        enEdicion = socio;
        tituloFormulario.setText(socio == null ? "Nuevo socio" : "Editar socio " + socio.numero());
        nombre.setText(socio == null ? "" : socio.nombre());
        telefono.setText(socio == null ? "" : socio.telefono());
        correo.setText(socio == null ? "" : socio.correo());
        observaciones.setText(socio == null ? "" : socio.observaciones());
        errorFormulario.setText("");
        mensaje.setText("");
        mostrarFormulario(true);
        nombre.requestFocus();
    }

    @FXML
    private void guardarSocio() {
        String n = nombre.getText();
        String t = telefono.getText();
        String c = correo.getText();
        String o = observaciones.getText();
        Socio original = enEdicion;
        guardando(true); // Evita registrar dos veces con doble clic.
        Tareas.ejecutar(() -> {
            DatosSocio datos = new DatosSocio(n, t, c, o);
            if (original == null) {
                return servicio.registrar(datos);
            }
            servicio.editar(original.id(), datos);
            return original;
        }, socio -> {
            guardando(false);
            mostrarFormulario(false);
            mensaje.setText(original == null ? "Socio registrado con el número " + socio.numero() + "."
                    : "Cambios guardados.");
            cargar(socio.id());
        }, error -> {
            guardando(false);
            errorFormulario.setText(error);
        });
    }

    private void guardando(boolean enCurso) {
        guardar.setDisable(enCurso);
        cancelar.setDisable(enCurso);
    }

    @FXML
    private void cancelar() {
        mostrarFormulario(false);
    }

    @FXML
    private void cambiarEstado() {
        Socio socio = tabla.getSelectionModel().getSelectedItem();
        boolean activar = !socio.activo();
        if (!activar && !confirmarBaja(socio)) {
            return;
        }
        Tareas.ejecutar(() -> {
            servicio.cambiarEstado(socio.id(), activar);
            return null;
        }, listo -> {
            mensaje.setText(socio.nombre() + (activar ? " está activo de nuevo." : " quedó inactivo."));
            cargar(socio.id());
        }, mensaje::setText);
    }

    private boolean confirmarBaja(Socio socio) {
        ButtonType baja = new ButtonType("Dar de baja", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION,
                "Su información se conserva y puedes reactivarlo después.", baja, no);
        alerta.initOwner(tabla.getScene().getWindow());
        alerta.setGraphic(null);
        alerta.getDialogPane().getStylesheets().setAll(tabla.getScene().getStylesheets());
        alerta.getDialogPane().lookupButton(baja).getStyleClass().add("peligro");
        alerta.setTitle("Dar de baja");
        alerta.setHeaderText("¿Dar de baja a " + socio.nombre() + "?");
        return alerta.showAndWait().filter(baja::equals).isPresent();
    }

    private void mostrarFormulario(boolean visible) {
        hoja.setVisible(visible);
        hoja.setDisable(!visible); // Enter y Esc no deben activar una hoja oculta.
        lista.setDisable(visible);
    }
}
