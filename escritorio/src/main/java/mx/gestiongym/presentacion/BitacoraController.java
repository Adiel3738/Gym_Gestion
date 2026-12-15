package mx.gestiongym.presentacion;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import mx.gestiongym.aplicacion.BitacoraServicio;
import mx.gestiongym.aplicacion.Evento;

public class BitacoraController {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Vistas.MEXICO).withZone(ZoneId.systemDefault());

    private final BitacoraServicio servicio;

    @FXML private TableView<Evento> tablaEventos;
    @FXML private TableColumn<Evento, String> colFecha;
    @FXML private TableColumn<Evento, String> colUsuario;
    @FXML private TableColumn<Evento, String> colAccion;
    @FXML private TableColumn<Evento, String> colDetalle;
    @FXML private Label avisoBitacora;
    @FXML private TextArea detalleEvento;

    BitacoraController(BitacoraServicio servicio) {
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        columna(colFecha, e -> FECHA.format(e.fecha()));
        columna(colUsuario, Evento::usuario);
        columna(colAccion, Evento::accion);
        columna(colDetalle, Evento::detalle);
        tablaEventos.getSelectionModel().selectedItemProperty().addListener((o, antes, e) ->
                detalleEvento.setText(e == null ? "" : e.detalle()));
    }

    private static void columna(TableColumn<Evento, String> columna, Function<Evento, String> valor) {
        columna.setCellValueFactory(f -> new ReadOnlyStringWrapper(valor.apply(f.getValue()).replace('\n', ' ')));
    }

    void actualizar() {
        Tareas.ejecutar(servicio::recientes, eventos -> {
            tablaEventos.getItems().setAll(eventos);
            avisoBitacora.setText(eventos.size() == BitacoraServicio.LIMITE
                    ? "Se muestran los " + BitacoraServicio.LIMITE + " movimientos más recientes."
                    : "Elige un movimiento para leer el detalle completo.");
        }, avisoBitacora::setText);
    }
}
