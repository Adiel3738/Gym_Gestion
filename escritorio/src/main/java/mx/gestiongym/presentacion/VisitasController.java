package mx.gestiongym.presentacion;

import java.util.List;
import java.util.Optional;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import mx.gestiongym.aplicacion.Entrada;
import mx.gestiongym.aplicacion.Visita;
import mx.gestiongym.aplicacion.VisitaServicio;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;
import mx.gestiongym.dominio.Socio;

/** Entrada de socios, que escriben su número o teléfono, y cobro de visitas sueltas. */
public class VisitasController {

    private record Datos(List<Visita> visitas, Optional<Dinero> precio) {
    }

    private final PrincipalController principal;
    private final VisitaServicio servicio;
    private final boolean puedeCambiarPrecio;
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
    @FXML private TableView<Visita> tablaVisitas;
    @FXML private TableColumn<Visita, String> colHora;
    @FXML private TableColumn<Visita, String> colNombre;
    @FXML private TableColumn<Visita, String> colTipo;
    @FXML private TableColumn<Visita, String> colRegistro;
    @FXML private Label conteoVisitas;
    @FXML private Label mensajeVisitas;

    VisitasController(PrincipalController principal, VisitaServicio servicio, boolean puedeCambiarPrecio) {
        this.principal = principal;
        this.servicio = servicio;
        this.puedeCambiarPrecio = puedeCambiarPrecio;
    }

    @FXML
    private void initialize() {
        colHora.setCellValueFactory(f -> new ReadOnlyStringWrapper(Vistas.HORA.format(f.getValue().fecha())));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colNombre.setCellFactory(c -> Vistas.celda(Vistas::avatar, true));
        colTipo.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().suelta() ? "Visita suelta" : "Socio"));
        colTipo.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        colRegistro.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().registro()));
        cambiarPrecio.setVisible(puedeCambiarPrecio);
        cambiarPrecio.setManaged(puedeCambiarPrecio);
        cobrarVisita.setDisable(true);
    }

    /** Al llegar a la pantalla no queda a la vista el resultado de la persona anterior. */
    void abrir() {
        campoSocio.clear();
        responder("neutro", "¡Hola!", "Escribe tu número de socio o tu teléfono y pulsa Enter.", null);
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
        String dato = campoSocio.getText();
        registrarEntrada.setDisable(true);
        Tareas.ejecutar(() -> servicio.registrar(dato), entrada -> {
            terminarRegistro();
            campoSocio.clear();
            mostrar(entrada);
            actualizar("");
        }, error -> {
            terminarRegistro();
            responder("ambar", "No se registró la entrada", error, null);
        });
    }

    private void terminarRegistro() {
        registrarEntrada.setDisable(false);
        campoSocio.requestFocus();
    }

    private void mostrar(Entrada entrada) {
        Socio socio = entrada.socio();
        switch (entrada.resultado()) {
            case REGISTRADA -> responder("verde", "¡Bienvenido/a, " + socio.nombre() + "!",
                    "Entrada registrada. Tu membresía vence el " + Vistas.FECHA.format(socio.pagadoHasta()) + ".", null);
            case REPETIDA -> responder("verde", "Tu entrada ya estaba registrada, " + socio.nombre(),
                    "Puedes pasar; no se contó dos veces.", null);
            case NO_PAGADO -> responder("roja", "No pagado · " + socio.nombre(), (socio.pagadoHasta() == null
                    ? "Aún no tienes una membresía." : "Tu membresía venció el "
                            + Vistas.FECHA.format(socio.pagadoHasta()) + ".") + " Paga en recepción para entrar.", socio);
            case NO_ENCONTRADO -> responder("ambar", "No encontramos ese dato",
                    "Revisa tu número de socio o escribe tu teléfono completo. Si no funciona, pide ayuda en recepción.", null);
            case VARIOS -> responder("ambar", "Ese teléfono lo comparten varios socios",
                    "Escribe tu número de socio.", null);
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
