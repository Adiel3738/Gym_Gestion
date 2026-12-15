package mx.gestiongym.presentacion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import mx.gestiongym.aplicacion.Reporte;
import mx.gestiongym.aplicacion.ReporteServicio;
import mx.gestiongym.dominio.Dinero;

public class ReportesController {
    private static final String SIN_COBROS = "Sin cobros en este periodo.";

    private final ReporteServicio servicio;
    private final Supplier<LocalDate> hoy;
    private boolean hastaHoy = true;
    @FXML private FlowPane periodo;
    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private Label totalIngresos;
    @FXML private Label totalCobros;
    @FXML private Label totalVisitas;
    @FXML private Label tiposVisita;
    @FXML private Label totalAltas;
    @FXML private Label estadoAltas;
    @FXML private VBox porConcepto;
    @FXML private VBox porForma;
    @FXML private VBox porEmpleado;
    @FXML private VBox masConstantes;
    @FXML private HBox porHora;
    @FXML private Label aviso;

    ReportesController(ReporteServicio servicio, Supplier<LocalDate> hoy) {
        this.servicio = servicio;
        this.hoy = hoy;
    }

    @FXML
    private void initialize() {
        LocalDate fecha = hoy.get();
        desde.setValue(fecha.withDayOfMonth(1));
        hasta.setValue(fecha);
        desde.valueProperty().addListener((o, anterior, nuevo) -> limpiar());
        hasta.valueProperty().addListener((o, anterior, nuevo) -> {
            hastaHoy = hoy.get().equals(nuevo);
            limpiar();
        });
        limpiar();
    }

    /** Las cifras de otro periodo no deben quedar junto a las fechas nuevas. */
    private void limpiar() {
        for (Label cifra : List.of(totalIngresos, totalVisitas, totalAltas)) {
            cifra.setText("—");
        }
        for (Label detalle : List.of(totalCobros, tiposVisita, estadoAltas, aviso)) {
            detalle.setText("");
        }
        for (var lista : List.of(porConcepto, porForma, porEmpleado, masConstantes, porHora)) {
            lista.getChildren().clear();
        }
    }

    @FXML
    private void verHoy() {
        elegir(hoy.get());
    }

    @FXML
    private void verSemana() {
        elegir(hoy.get().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
    }

    @FXML
    private void verMes() {
        elegir(hoy.get().withDayOfMonth(1));
    }

    private void elegir(LocalDate inicio) {
        desde.setValue(inicio);
        hasta.setValue(hoy.get());
        actualizar();
    }

    @FXML
    void actualizar() {
        if (hastaHoy) {
            hasta.setValue(hoy.get()); // La app puede seguir abierta después de medianoche.
        }
        limpiar();
        LocalDate inicio = desde.getValue();
        LocalDate fin = hasta.getValue();
        // La primera vez, la vista todavía no está dentro de la ventana.
        Node foco = periodo.getScene() == null ? null : periodo.getScene().getFocusOwner();
        periodo.setDisable(true);
        aviso.setText("Consultando…");
        Tareas.ejecutar(() -> servicio.consultar(inicio, fin), reporte -> {
            mostrar(reporte);
            terminar("", foco);
        }, error -> terminar(error, foco));
    }

    private void mostrar(Reporte r) {
        totalIngresos.setText(r.ingresos().toString());
        totalCobros.setText(r.cobros() == 1 ? "1 cobro" : r.cobros() + " cobros");
        totalVisitas.setText(String.format(Vistas.MEXICO, "%,d", r.visitasSocios() + r.visitasSueltas()));
        tiposVisita.setText("De socios: " + r.visitasSocios() + " · Sueltas: " + r.visitasSueltas());
        totalAltas.setText(String.valueOf(r.altas().total()));
        estadoAltas.setText("Activos hoy: " + r.altas().activos() + " · Inactivos: " + r.altas().inactivos());
        Graficas.renglones(porConcepto, r.porConcepto(), ReportesController::pesos, SIN_COBROS);
        Graficas.renglones(porForma, r.porForma(), ReportesController::pesos, SIN_COBROS);
        Graficas.renglones(porEmpleado, r.porEmpleado(), ReportesController::pesos, SIN_COBROS);
        Graficas.renglones(masConstantes, r.masConstantes(), v -> v == 1 ? "1 visita" : v + " visitas",
                "Sin visitas de socios en este periodo.");
        mostrarHoras(r.porHora());
    }

    /** Solo las horas entre la primera y la última con visitas. */
    private void mostrarHoras(List<Integer> horas) {
        var conVisitas = IntStream.range(0, 24).filter(h -> horas.get(h) > 0).summaryStatistics();
        if (conVisitas.getCount() == 0) {
            Label nota = new Label("Sin visitas en este periodo.");
            nota.getStyleClass().add("secundario");
            porHora.getChildren().setAll(nota);
            return;
        }
        int primera = conVisitas.getMin();
        int ultima = conVisitas.getMax();
        Graficas.columnas(porHora, IntStream.rangeClosed(primera, ultima)
                .mapToObj(h -> (h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " am" : " pm")).toList(),
                horas.subList(primera, ultima + 1), -1);
    }

    private static String pesos(long centavos) {
        return new Dinero(centavos).toString();
    }

    /** Al bloquear el periodo, el foco salta a otro control; aquí regresa al que se usó. */
    private void terminar(String mensaje, Node foco) {
        aviso.setText(mensaje);
        periodo.setDisable(false);
        if (foco != null && periodo.getChildren().contains(foco)) {
            foco.requestFocus();
        }
    }
}
