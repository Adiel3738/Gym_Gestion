package mx.gestiongym.presentacion;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.CobroServicio;
import mx.gestiongym.aplicacion.Cotizacion;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;

public class SociosController {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final PseudoClass INACTIVO = PseudoClass.getPseudoClass("inactivo");

    private final PrincipalController principal;
    private final SocioServicio servicio;
    private final CobroServicio cobros;
    private final boolean puedeCambiarEstado;
    private final boolean puedeImportar;
    private final PauseTransition espera = new PauseTransition(Duration.millis(200));
    private String filtro = "";
    private int consulta;

    @FXML private CheckBox verInactivos;
    @FXML private Button importar;
    @FXML private Button cobrar;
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
    @FXML private TableColumn<Socio, String> colVence;
    @FXML private TableColumn<Socio, String> colEstado;

    SociosController(PrincipalController principal, SocioServicio servicio, CobroServicio cobros,
                      boolean puedeCambiarEstado, boolean puedeImportar) {
        this.cobros = cobros;
        this.puedeCambiarEstado = puedeCambiarEstado;
        this.puedeImportar = puedeImportar;
        this.principal = principal;
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        colNumero.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().numero()));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colNombre.setCellFactory(c -> Vistas.celda(Vistas::avatar, true));
        colTelefono.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().telefono()));
        colAlta.setCellValueFactory(f -> new ReadOnlyStringWrapper(FECHA.format(f.getValue().creado())));
        colVence.setCellValueFactory(f -> new ReadOnlyStringWrapper(
                f.getValue().pagadoHasta() == null ? "—" : Vistas.FECHA.format(f.getValue().pagadoHasta())));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(!f.getValue().activo() ? "Inactivo"
                : f.getValue().pagado(LocalDate.now()) ? "Vigente" : "No pagado"));
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));

        var seleccion = tabla.getSelectionModel().selectedItemProperty();
        cobrar.disableProperty().bind(Bindings.createBooleanBinding(
                () -> seleccion.get() == null || !seleccion.get().activo(), seleccion));
        editar.disableProperty().bind(seleccion.isNull());
        estado.disableProperty().bind(seleccion.isNull());
        estado.textProperty().bind(Bindings.createStringBinding(
                () -> seleccion.get() == null || seleccion.get().activo() ? "Dar de baja" : "Reactivar", seleccion));
        estado.setVisible(puedeCambiarEstado);
        estado.setManaged(puedeCambiarEstado);
        importar.setVisible(puedeImportar);
        importar.setManaged(puedeImportar);
        tabla.setRowFactory(t -> crearFila());
        espera.setOnFinished(e -> cargar(null));
        verInactivos.selectedProperty().addListener((o, antes, ahora) -> cargar(null));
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

    /** Llega desde Inicio para elegir a quién cobrarle. */
    void pedirSocioParaCobrar() {
        mensaje.setText("Elige a un socio y pulsa «Cobrar membresía».");
    }

    @FXML
    private void cobrarMembresia() {
        cobrarA(tabla.getSelectionModel().getSelectedItem());
    }

    void cobrarA(Socio socio) {
        Tareas.ejecutar(() -> cobros.cotizar(socio), opciones -> {
            if (opciones.isEmpty()) {
                mensaje.setText("Aún no hay planes. El administrador puede crearlos en Membresías.");
            } else {
                abrirCobro(socio, opciones);
            }
        }, mensaje::setText);
    }

    private void abrirCobro(Socio socio, List<Cotizacion> opciones) {
        String situacion = socio.pagadoHasta() == null ? "sin membresía"
                : (socio.pagado(LocalDate.now()) ? "vigente hasta el " : "venció el ")
                        + Vistas.FECHA.format(socio.pagadoHasta());
        Hoja hoja = new Hoja("Cobrar membresía", socio.nombre() + " · núm. " + socio.numero() + " · " + situacion);
        var plan = hoja.opcion("planCobro", "Plan", opciones.toArray(Cotizacion[]::new),
                opciones.size() == 1 ? opciones.getFirst() : null);
        var forma = hoja.opcion("formaCobro", "Forma de pago", FormaPago.values(), null);
        Label resumen = hoja.aviso("resumenCobro");
        plan.valueProperty().subscribe(c -> resumen.setText(c == null ? "Elige un plan para ver el total y las fechas."
                : "Total a cobrar: " + c.plan().precio() + "\nDel " + Vistas.FECHA.format(c.periodo().inicio())
                        + " al " + Vistas.FECHA.format(c.periodo().vence())));
        hoja.acciones("Registrar pago", () -> {
            Cotizacion elegida = plan.getValue();
            FormaPago pago = forma.getValue();
            return () -> cobros.cobrar(elegida, pago);
        }, cobro -> {
            principal.cerrarHoja();
            mensaje.setText("Folio " + cobro.folio() + " cobrado: " + cobro.total() + " en "
                    + cobro.forma().toString().toLowerCase() + ".");
            cargar(socio.id());
        }, "Cancelar", () -> {
            principal.cerrarHoja();
            cargar(socio.id());
        });
        principal.abrirHoja(hoja);
    }

    void mostrarImportados(int total) {
        mensaje.setText(total == 1 ? "Se importó 1 socio." : "Se importaron " + total + " socios.");
        cargar(null);
    }

    @FXML
    private void importarSocios() {
        principal.abrirImportacion();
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
        if (!activar && !Vistas.confirmar(tabla, "¿Dar de baja a " + socio.nombre() + "?",
                "Su información se conserva y puedes reactivarlo después.", "Dar de baja")) {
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
}
