package mx.gestiongym.ui;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import mx.gestiongym.datos.BaseDatos;

public class InicioController {

    @FXML private Label estado;
    @FXML private Label detalle;

    @FXML
    private void initialize() {
        Task<String[]> tarea = new Task<>() {
            @Override
            protected String[] call() throws Exception {
                BaseDatos base = new BaseDatos(BaseDatos.carpetaPredeterminada());
                return new String[]{base.actualizar(), base.archivo().toString()};
            }
        };
        tarea.setOnSucceeded(e -> {
            estado.setText("Base de datos lista (versión " + tarea.getValue()[0] + ")");
            detalle.setText(tarea.getValue()[1]);
        });
        tarea.setOnFailed(e -> {
            estado.setText("No se pudo preparar la base de datos");
            detalle.setText("Cierra el programa y vuelve a intentarlo. Si continúa, solicita soporte.");
            System.getLogger("gestiongym").log(System.Logger.Level.ERROR, "Error al preparar la base", tarea.getException());
        });
        Thread.ofVirtual().start(tarea);
    }
}
