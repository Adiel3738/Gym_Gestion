package mx.gestiongym.presentacion;

import java.time.LocalDate;
import java.util.function.Supplier;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import mx.gestiongym.aplicacion.SocioServicio;

public class ReportesController {
    private final SocioServicio socios;
    private final Supplier<LocalDate> hoy;
    private boolean hastaHoy = true;
    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private Button consultar;
    @FXML private Label totalAltas;
    @FXML private Label altasActivas;
    @FXML private Label altasInactivas;
    @FXML private Label aviso;

    ReportesController(SocioServicio socios, Supplier<LocalDate> hoy) {
        this.socios = socios;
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
    }

    private void limpiar() {
        totalAltas.setText("—");
        altasActivas.setText("—");
        altasInactivas.setText("—");
        aviso.setText("");
    }

    @FXML
    void actualizar() {
        if (hastaHoy) {
            hasta.setValue(hoy.get()); // La app puede seguir abierta después de medianoche.
        }
        limpiar();
        LocalDate inicio = desde.getValue();
        LocalDate fin = hasta.getValue();
        consultar.setDisable(true);
        desde.setDisable(true);
        hasta.setDisable(true);
        aviso.setText("Consultando…");
        Tareas.ejecutar(() -> socios.reporteAltas(inicio, fin), informe -> {
            totalAltas.setText(String.valueOf(informe.total()));
            altasActivas.setText(String.valueOf(informe.activos()));
            altasInactivas.setText(String.valueOf(informe.inactivos()));
            terminar(informe.total() == 0 ? "Sin altas en este periodo." : "");
        }, this::terminar);
    }

    private void terminar(String mensaje) {
        aviso.setText(mensaje);
        consultar.setDisable(false);
        desde.setDisable(false);
        hasta.setDisable(false);
    }
}
