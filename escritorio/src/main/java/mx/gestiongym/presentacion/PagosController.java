package mx.gestiongym.presentacion;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import mx.gestiongym.aplicacion.Cobro;
import mx.gestiongym.aplicacion.CobroServicio;

public class PagosController {

    private static final DateTimeFormatter MOMENTO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final PrincipalController principal;
    private final CobroServicio servicio;

    @FXML private TableView<Cobro> tablaPagos;
    @FXML private TableColumn<Cobro, String> colFolio;
    @FXML private TableColumn<Cobro, String> colFecha;
    @FXML private TableColumn<Cobro, String> colSocio;
    @FXML private TableColumn<Cobro, String> colPlan;
    @FXML private TableColumn<Cobro, String> colForma;
    @FXML private TableColumn<Cobro, String> colTotal;
    @FXML private TableColumn<Cobro, String> colEstado;
    @FXML private Label detallePago;
    @FXML private Button cancelarPago;

    PagosController(PrincipalController principal, CobroServicio servicio) {
        this.principal = principal;
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        columna(colFolio, c -> String.valueOf(c.folio()));
        columna(colFecha, c -> MOMENTO.format(c.fecha()));
        columna(colSocio, Cobro::socio);
        columna(colPlan, Cobro::concepto);
        columna(colForma, c -> c.forma().toString());
        columna(colTotal, c -> c.total().toString());
        columna(colEstado, c -> c.cancelado() ? "Cancelado" : "Cobrado");
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        var elegido = tablaPagos.getSelectionModel().selectedItemProperty();
        cancelarPago.disableProperty().bind(Bindings.createBooleanBinding(
                () -> elegido.get() == null || elegido.get().cancelado(), elegido));
        elegido.subscribe(c -> {
            if (c != null) {
                detallePago.setText("Cobró " + c.cobro()
                        + (c.vence() == null ? "" : " · vence el " + Vistas.FECHA.format(c.vence()))
                        + (c.cancelado() ? " · Cancelado: " + c.motivoCancelacion() : ""));
            }
        });
    }

    private static void columna(TableColumn<Cobro, String> columna, Function<Cobro, String> valor) {
        columna.setCellValueFactory(f -> new ReadOnlyStringWrapper(valor.apply(f.getValue())));
    }

    void actualizar(String mensaje) {
        Tareas.ejecutar(servicio::recientes, cobros -> {
            tablaPagos.getSelectionModel().clearSelection();
            tablaPagos.getItems().setAll(cobros);
            detallePago.setText(!mensaje.isEmpty() ? mensaje : cobros.size() == CobroServicio.LIMITE
                    ? "Se muestran los " + CobroServicio.LIMITE + " cobros más recientes." : "");
        }, detallePago::setText);
    }

    @FXML
    private void cancelar() {
        Cobro cobro = tablaPagos.getSelectionModel().getSelectedItem();
        Hoja hoja = new Hoja("Cancelar cobro", "Folio " + cobro.folio() + " · " + cobro.socio() + " · " + cobro.total()
                + (cobro.vence() == null ? ". La visita dejará de contarse." : ". El socio perderá esta membresía.")
                + " La devolución del dinero se hace por fuera del programa.");
        var motivo = hoja.texto("motivo", "Motivo", "");
        hoja.acciones("Cancelar cobro", () -> {
            String m = motivo.getText();
            return () -> {
                servicio.cancelar(cobro, m);
                return null;
            };
        }, listo -> terminar("Folio " + cobro.folio() + " cancelado."), "Volver", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    private void terminar(String mensaje) {
        principal.cerrarHoja();
        actualizar(mensaje);
    }
}
