package mx.gestiongym.presentacion;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.beans.property.BooleanProperty;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Usuario;

public class ConfiguracionController {
    private final Negocio negocio;
    private final Usuario usuario;
    private final BooleanProperty oscuro;
    private final Runnable cambiarClave;
    @FXML private Label gimnasio;
    @FXML private Label cuenta;
    @FXML private CheckBox temaOscuro;

    ConfiguracionController(Negocio negocio, Usuario usuario, BooleanProperty oscuro, Runnable cambiarClave) {
        this.negocio = negocio;
        this.usuario = usuario;
        this.oscuro = oscuro;
        this.cambiarClave = cambiarClave;
    }

    @FXML
    private void initialize() {
        gimnasio.setText(negocio.nombre());
        cuenta.setText(usuario.nombre() + " · " + usuario.rol());
        temaOscuro.selectedProperty().bindBidirectional(oscuro);
    }

    @FXML
    private void cambiarClave() {
        cambiarClave.run();
    }
}
