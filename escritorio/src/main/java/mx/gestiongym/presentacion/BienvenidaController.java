package mx.gestiongym.presentacion;

import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.aplicacion.NegocioServicio;

public class BienvenidaController {

    private final NegocioServicio servicio;
    private final Consumer<Negocio> alCrear;

    @FXML private TextField nombre;
    @FXML private Label error;
    @FXML private Button continuar;

    BienvenidaController(NegocioServicio servicio, Consumer<Negocio> alCrear) {
        this.servicio = servicio;
        this.alCrear = alCrear;
    }

    @FXML
    private void guardar() {
        String valor = nombre.getText();
        continuar.setDisable(true);
        Tareas.ejecutar(() -> servicio.crear(valor), alCrear, mensaje -> {
            error.setText(mensaje);
            continuar.setDisable(false);
            nombre.requestFocus();
        });
    }
}
