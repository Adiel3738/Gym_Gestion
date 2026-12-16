package mx.gestiongym.presentacion;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.Candidato;
import mx.gestiongym.aplicacion.Entrada;
import mx.gestiongym.aplicacion.Visita;
import mx.gestiongym.aplicacion.VisitaServicio;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;

/** Recepción busca al socio y registra su entrada, una por día. También cobra las visitas sueltas. */
public class VisitasController {

    private record Datos(List<Visita> visitas, Optional<Dinero> precio) {
    }

    /** Si no se pudo identificar a un solo socio, trae a quienes se parecen para elegir. */
    private record Respuesta(Entrada entrada, List<Candidato> candidatos) {
    }

    private final PrincipalController principal;
    private final VisitaServicio servicio;
    private final boolean puedeCambiarPrecio;
    private final boolean puedeAnular;
    private final PauseTransition espera = new PauseTransition(Duration.millis(200));
    private int consulta;
    private Dinero precio;
    private Socio porCobrar;

    @FXML private TextField campoSocio;
    @FXML private Button registrarEntrada;
    @FXML private HBox resultado;
    @FXML private Label resultadoEntrada;
    @FXML private Label detalleEntrada;
    @FXML private Button cobrarSocio;
    @FXML private Label precioVisita;
    @FXML private Button cobrarVisita;
    @FXML private Button cambiarPrecio;
    @FXML private VBox panelCandidatos;
    @FXML private TableView<Candidato> tablaCandidatos;
    @FXML private TableColumn<Candidato, Number> colNumero;
    @FXML private TableColumn<Candidato, String> colSocio;
    @FXML private TableColumn<Candidato, String> colTelefono;
    @FXML private TableColumn<Candidato, String> colEstado;
    @FXML private Label mensajeCandidatos;
    @FXML private VBox panelVisitas;
    @FXML private TableView<Visita> tablaVisitas;
    @FXML private TableColumn<Visita, String> colHora;
    @FXML private TableColumn<Visita, String> colNombre;
    @FXML private TableColumn<Visita, String> colTipo;
    @FXML private TableColumn<Visita, String> colRegistro;
    @FXML private Label conteoVisitas;
    @FXML private Label mensajeVisitas;
    @FXML private Button anularVisita;

    VisitasController(PrincipalController principal, VisitaServicio servicio, boolean puedeCambiarPrecio,
                      boolean puedeAnular) {
        this.principal = principal;
        this.servicio = servicio;
        this.puedeCambiarPrecio = puedeCambiarPrecio;
        this.puedeAnular = puedeAnular;
    }

    @FXML
    private void initialize() {
        colHora.setCellValueFactory(f -> new ReadOnlyStringWrapper(Vistas.HORA.format(f.getValue().fecha())));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colNombre.setCellFactory(c -> Vistas.celda(Vistas::avatar, true));
        colTipo.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().suelta() ? "Visita suelta" : "Socio"));
        colTipo.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        colRegistro.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().registro()));
        colNumero.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().socio().numero()));
        colSocio.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().socio().nombre()));
        colSocio.setCellFactory(c -> Vistas.celda(Vistas::avatar, true));
        colTelefono.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().socio().telefono()));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(estado(f.getValue())));
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        tablaCandidatos.setRowFactory(t -> crearFila());
        tablaCandidatos.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                registrar();
            }
        });
        campoSocio.textProperty().addListener((o, antes, ahora) -> alEscribir(ahora));
        campoSocio.addEventFilter(KeyEvent.KEY_PRESSED, this::moverSeleccion);
        espera.setOnFinished(e -> buscar());
        cambiarPrecio.setVisible(puedeCambiarPrecio);
        cambiarPrecio.setManaged(puedeCambiarPrecio);
        cobrarVisita.setDisable(true);
        anularVisita.setVisible(puedeAnular);
        anularVisita.setManaged(puedeAnular);
        anularVisita.disableProperty().bind(tablaVisitas.getSelectionModel().selectedItemProperty().isNull());
    }

    /** Al llegar a la pantalla no queda a la vista el resultado de la persona anterior. */
    void abrir() {
        campoSocio.clear();
        responder("neutro", "¿Quién llegó?", "Escribe su nombre, número de socio o teléfono. Cuenta una visita por día.", null);
        actualizar("");
        campoSocio.requestFocus();
    }

    private void actualizar(String mensaje) {
        mensajeVisitas.setText(mensaje);
        Tareas.ejecutar(() -> new Datos(servicio.deHoy(), servicio.precioSuelta()), d -> {
            tablaVisitas.getItems().setAll(d.visitas());
            conteoVisitas.setText(d.visitas().size() == 1 ? "1 visita hoy" : d.visitas().size() + " visitas hoy");
            precio = d.precio().orElse(null);
            precioVisita.setText(precio == null ? "Sin precio" : precio.toString());
            cambiarPrecio.setText(precio == null ? "Definir precio" : "Cambiar precio");
            cobrarVisita.setDisable(precio == null);
        }, mensajeVisitas::setText);
    }

    @FXML
    private void registrar() {
        if (registrarEntrada.isDisabled()) {
            return; // Enter repetido mientras se guarda.
        }
        String texto = campoSocio.getText();
        Candidato elegido = tablaCandidatos.getSelectionModel().getSelectedItem();
        registrarEntrada.setDisable(true);
        Tareas.ejecutar(() -> {
            Entrada entrada = elegido == null ? servicio.registrar(texto) : servicio.registrar(elegido.socio());
            // Con un dato incompleto o repetido nunca se adivina: se pide elegir a la persona.
            return new Respuesta(entrada, entrada.socio() == null ? servicio.buscar(texto) : List.of());
        }, r -> {
            terminarRegistro();
            if (r.candidatos().isEmpty()) {
                if (r.entrada().socio() == null) {
                    campoSocio.selectAll(); // Se queda a la vista para corregirlo.
                } else {
                    campoSocio.clear();
                }
                mostrar(r.entrada());
                actualizar("");
            } else if (campoSocio.getText().equals(texto)) {
                espera.stop();
                consulta++;
                mostrarCandidatos(r.candidatos());
                tablaCandidatos.getSelectionModel().selectFirst();
                responder("ambar", r.candidatos().size() == 1 ? "¿Es esta persona?" : "Elige a la persona",
                        "Revisa que sea la correcta y pulsa Enter otra vez. Con las flechas cambias de renglón.", null);
            }
        }, error -> {
            terminarRegistro();
            responder("ambar", "No se registró la entrada", error, null);
        });
    }

    private void terminarRegistro() {
        registrarEntrada.setDisable(false);
        campoSocio.requestFocus();
    }

    /** Al cambiar el texto se quita la selección: Enter no debe registrar a alguien de la búsqueda anterior. */
    private void alEscribir(String texto) {
        consulta++;
        tablaCandidatos.getSelectionModel().clearSelection();
        if (texto.isBlank()) {
            espera.stop();
            verCandidatos(false);
        } else {
            espera.playFromStart();
        }
    }

    private void buscar() {
        int actual = consulta;
        String texto = campoSocio.getText();
        Tareas.ejecutar(() -> servicio.buscar(texto), candidatos -> {
            if (actual == consulta) {
                mostrarCandidatos(candidatos);
            }
        }, mensajeCandidatos::setText);
    }

    private void mostrarCandidatos(List<Candidato> candidatos) {
        tablaCandidatos.getItems().setAll(candidatos);
        mensajeCandidatos.setText(candidatos.size() == VisitaServicio.LIMITE
                ? "Se muestran los primeros " + VisitaServicio.LIMITE + ". Escribe más para encontrar a otra persona."
                : candidatos.isEmpty() ? "" : "Elige a la persona y pulsa Enter, o haz doble clic en su renglón.");
        verCandidatos(true);
    }

    /** Los resultados ocupan el lugar de las visitas de hoy mientras se busca. */
    private void verCandidatos(boolean ver) {
        panelCandidatos.setVisible(ver);
        panelVisitas.setVisible(!ver);
        if (!ver) {
            tablaCandidatos.getItems().clear();
        }
    }

    private void moverSeleccion(KeyEvent e) {
        if (!panelCandidatos.isVisible() || e.getCode() != KeyCode.DOWN && e.getCode() != KeyCode.UP) {
            return;
        }
        var seleccion = tablaCandidatos.getSelectionModel();
        if (e.getCode() == KeyCode.DOWN) {
            seleccion.selectNext();
        } else {
            seleccion.selectPrevious();
        }
        tablaCandidatos.scrollTo(Math.max(0, seleccion.getSelectedIndex() - 1));
        e.consume();
    }

    private TableRow<Candidato> crearFila() {
        TableRow<Candidato> fila = new TableRow<>();
        fila.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && !fila.isEmpty()) {
                registrar();
            }
        });
        return fila;
    }

    private static String estado(Candidato c) {
        return !c.socio().pagado(LocalDate.now()) ? "No pagado"
                : c.entroHoy() != null ? "Ya entró " + Vistas.HORA.format(c.entroHoy()) : "Vigente";
    }

    private void mostrar(Entrada entrada) {
        Socio socio = entrada.socio();
        switch (entrada.resultado()) {
            case REGISTRADA -> responder("verde", "Entrada registrada · " + socio.nombre(),
                    "Su membresía vence el " + Vistas.FECHA.format(socio.pagadoHasta()) + ".", null);
            case REPETIDA -> responder("ambar", "Ya visitó hoy · " + socio.nombre(), "Su entrada se registró a las "
                    + Vistas.HORA.format(entrada.hora()) + " y no se contó otra vez.", null);
            case NO_PAGADO -> responder("roja", "No pagado · " + socio.nombre(), (socio.pagadoHasta() == null
                    ? "Aún no tiene una membresía." : "Su membresía venció el "
                            + Vistas.FECHA.format(socio.pagadoHasta()) + ".") + " Debe pagar para entrar.", socio);
            case NO_ENCONTRADO, VARIOS -> responder("ambar", "No encontramos a ningún socio con ese dato",
                    "Revisa el nombre, el número de socio o el teléfono. También puede estar dado de baja.", null);
        }
    }

    private void responder(String color, String titulo, String detalle, Socio deudor) {
        resultado.getStyleClass().setAll("resultado", color);
        resultadoEntrada.setText(titulo);
        detalleEntrada.setText(detalle);
        porCobrar = deudor;
        cobrarSocio.setVisible(deudor != null);
        cobrarSocio.setManaged(deudor != null);
    }

    @FXML
    private void cobrarMembresia() {
        principal.cobrarA(porCobrar);
    }

    void enfocar() {
        campoSocio.requestFocus();
        campoSocio.selectAll();
    }

    @FXML
    private void anular() {
        Visita visita = tablaVisitas.getSelectionModel().getSelectedItem();
        if (visita.suelta()) {
            mensajeVisitas.setText("Una visita suelta se cancela en Pagos, junto con su cobro.");
            return;
        }
        Hoja hoja = new Hoja("Anular visita", visita.nombre() + " · entrada de las " + Vistas.HORA.format(visita.fecha())
                + " Dejará de contarse y quedará en la bitácora.");
        var motivo = hoja.texto("motivoVisita", "Motivo", "");
        motivo.setPromptText("Ej. Se registró a otra persona");
        hoja.acciones("Anular visita", () -> {
            String m = motivo.getText();
            return () -> {
                servicio.anular(visita, m);
                return null;
            };
        }, listo -> terminar("Visita de " + visita.nombre() + " anulada."), "Volver", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    @FXML
    private void cobrarSuelta() {
        Dinero mostrado = precio;
        Hoja hoja = new Hoja("Cobrar visita suelta", "Permite entrar una vez, hoy.");
        var nombre = hoja.texto("nombreVisita", "Nombre (opcional)", "");
        var forma = hoja.opcion("formaVisita", "Forma de pago", FormaPago.values(), null);
        hoja.aviso("resumenVisita").setText("Total a cobrar: " + mostrado);
        hoja.acciones("Registrar pago", () -> {
            String n = nombre.getText();
            FormaPago f = forma.getValue();
            return () -> servicio.cobrarSuelta(n, mostrado, f);
        }, cobro -> terminar("Folio " + cobro.folio() + " cobrado: " + cobro.total() + " en "
                + cobro.forma().toString().toLowerCase() + ". Puede pasar."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    @FXML
    private void definirPrecio() {
        Hoja hoja = new Hoja("Precio de la visita suelta", "Solo afecta los cobros nuevos.");
        var campo = hoja.texto("precioSuelta", "Precio en pesos", precio == null ? "" : precio.toString());
        hoja.acciones("Guardar", () -> {
            String p = campo.getText();
            return () -> {
                servicio.cambiarPrecioSuelta(Dinero.leer(p));
                return null;
            };
        }, listo -> terminar("Precio guardado."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    private void terminar(String mensaje) {
        principal.cerrarHoja();
        actualizar(mensaje);
        campoSocio.requestFocus();
    }
}
