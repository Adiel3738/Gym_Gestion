package mx.gestiongym.presentacion;

import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.aplicacion.NegocioServicio;

public class BienvenidaController {

    private final NegocioServicio servicio;
    private final Consumer<Negocio> alCrear;

    @FXML private TextField nombre;
    @FXML private TextField telefono;
    @FXML private TextField direccion;
    @FXML private VBox elegirLogo;
    @FXML private Label error;
    @FXML private Button continuar;
    private final SelectorLogo logo = new SelectorLogo(null);

    BienvenidaController(NegocioServicio servicio, Consumer<Negocio> alCrear) {
        this.servicio = servicio;
        this.alCrear = alCrear;
    }

    @FXML
    private void initialize() {
        elegirLogo.getChildren().setAll(logo);
    }

    @FXML
    private void guardar() {
        String valor = nombre.getText();
        String contacto = telefono.getText();
        String ubicacion = direccion.getText();
        String imagen = logo.valor();
        continuar.setDisable(true);
        Tareas.ejecutar(() -> servicio.crear(valor, contacto, ubicacion, imagen), alCrear, mensaje -> {
            error.setText(mensaje);
            continuar.setDisable(false);
            nombre.requestFocus();
        });
    }
}
