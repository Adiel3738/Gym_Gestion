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
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.Socio;

public class SociosController {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final PseudoClass INACTIVO = PseudoClass.getPseudoClass("inactivo");

    private final PrincipalController principal;
    private final SocioServicio servicio;
    private final PauseTransition espera = new PauseTransition(Duration.millis(200));
    private String filtro = "";
    private int consulta;

    @FXML private CheckBox verInactivos;
    @FXML private Button editar;
    @FXML private Button estado;
    @FXML private Label mensaje;
    @FXML private Label vacio;
    @FXML private Label conteo;
    @FXML private TableView<Socio> tabla;
    @FXML private TableColumn<Socio, Number> colNumero;
    @FXML private TableColumn<Socio, String> colNombre;
    @FXML private TableColumn<Socio, String> colTelefono;
    @FXML private TableColumn<Socio, String> colAlta;
    @FXML private TableColumn<Socio, String> colEstado;

    SociosController(PrincipalController principal, SocioServicio servicio) {
        this.principal = principal;
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        colNumero.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().numero()));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colNombre.setCellFactory(c -> celda(false));
        colTelefono.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().telefono()));
        colAlta.setCellValueFactory(f -> new ReadOnlyStringWrapper(FECHA.format(f.getValue().creado())));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().activo() ? "Activo" : "Inactivo"));
        colEstado.setCellFactory(c -> celda(true));

        var seleccion = tabla.getSelectionModel().selectedItemProperty();
        editar.disableProperty().bind(seleccion.isNull());
        estado.disableProperty().bind(seleccion.isNull());
        estado.textProperty().bind(Bindings.createStringBinding(
                () -> seleccion.get() == null || seleccion.get().activo() ? "Dar de baja" : "Reactivar", seleccion));
        tabla.setRowFactory(t -> crearFila());
        espera.setOnFinished(e -> cargar(null));
        verInactivos.selectedProperty().addListener((o, antes, ahora) -> cargar(null));
    }

    /** Celda con etiqueta de estado, o con avatar y nombre. */
    private static TableCell<Socio, String> celda(boolean esEstado) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean sinDatos) {
                super.updateItem(valor, sinDatos);
                setText(sinDatos || esEstado ? null : valor);
                if (sinDatos || valor == null) {
                    setGraphic(null);
                } else if (esEstado) {
                    Label etiqueta = new Label(valor);
                    etiqueta.getStyleClass().addAll("pastilla", "Activo".equals(valor) ? "verde" : "neutra");
                    setGraphic(etiqueta);
                } else {
                    setGraphic(Vistas.avatar(valor));
                }
            }
        };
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

    void filtrar(String texto) {
        filtro = texto;
        espera.playFromStart();
    }

    void actualizar() {
        mensaje.setText("");
        cargar(null);
    }

    void mostrarGuardado(Socio socio, boolean nuevo) {
        espera.stop(); // Evita que una búsqueda pendiente quite la selección.
        mensaje.setText(nuevo ? "Socio registrado con el número " + socio.numero() + "." : "Cambios guardados.");
        cargar(socio.id());
    }

    private void cargar(String idSeleccionado) {
        int actual = ++consulta;
        String texto = filtro;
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
                    ? "Se muestran los primeros " + SocioServicio.LIMITE + ". Usa el buscador para encontrar a otro."
                    : socios.size() == 1 ? "1 socio" : socios.size() + " socios");
            socios.stream().filter(s -> s.id().equals(idSeleccionado)).findFirst().ifPresent(s -> {
                tabla.getSelectionModel().select(s);
                tabla.scrollTo(s);
            });
        }, mensaje::setText);
    }

    @FXML
    private void nuevoSocio() {
        principal.abrirFormulario(null);
    }

    @FXML
    private void editarSocio() {
        principal.abrirFormulario(tabla.getSelectionModel().getSelectedItem());
    }

    @FXML
    private void cambiarEstado() {
        Socio socio = tabla.getSelectionModel().getSelectedItem();
        boolean activar = !socio.activo();
        if (!activar && !confirmarBaja(socio)) {
            return;
        }
        Tareas.ejecutar(() -> {
            servicio.cambiarEstado(socio, activar);
            return null;
        }, listo -> {
            mensaje.setText(socio.nombre() + (activar ? " está activo de nuevo." : " quedó inactivo."));
            cargar(socio.id());
        }, error -> {
            mensaje.setText(error);
            cargar(socio.id());
        });
    }

    private boolean confirmarBaja(Socio socio) {
        ButtonType baja = new ButtonType("Dar de baja", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION,
                "Su información se conserva y puedes reactivarlo después.", baja, no);
        alerta.initOwner(tabla.getScene().getWindow());
        alerta.setGraphic(null);
        alerta.getDialogPane().getStylesheets().setAll(tabla.getScene().getStylesheets());
        Apariencia.aplicar(alerta.getDialogPane(), Apariencia.oscuro());
        alerta.getDialogPane().lookupButton(baja).getStyleClass().add("peligro");
        alerta.setTitle("Dar de baja");
        alerta.setHeaderText("¿Dar de baja a " + socio.nombre() + "?");
        return alerta.showAndWait().filter(baja::equals).isPresent();
    }
}
