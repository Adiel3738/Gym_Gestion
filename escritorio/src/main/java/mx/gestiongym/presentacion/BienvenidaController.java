package mx.gestiongym.presentacion;

import java.nio.file.Path;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.gestiongym.aplicacion.NegocioServicio;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.dominio.Negocio;

public class BienvenidaController {

    private final NegocioServicio servicio;
    private final Respaldos respaldos;
    private final Consumer<Negocio> alCrear;
    private final Runnable alRestaurar;

    @FXML private TextField nombre;
    @FXML private TextField telefono;
    @FXML private TextField direccion;
    @FXML private VBox elegirLogo;
    @FXML private Label error;
    @FXML private Button continuar;
    @FXML private Button recuperar;
    private final SelectorLogo logo = new SelectorLogo(null);

    BienvenidaController(NegocioServicio servicio, Respaldos respaldos, Consumer<Negocio> alCrear,
                         Runnable alRestaurar) {
        this.servicio = servicio;
        this.respaldos = respaldos;
        this.alCrear = alCrear;
        this.alRestaurar = alRestaurar;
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
        ocupar(true);
        Tareas.ejecutar(() -> servicio.crear(valor, contacto, ubicacion, imagen), alCrear, mensaje -> {
            error.setText(mensaje);
            ocupar(false);
            nombre.requestFocus();
        });
    }

    private void ocupar(boolean ocupado) {
        continuar.setDisable(ocupado);
        recuperar.setDisable(ocupado);
    }

    /** Al cambiar de computadora se empieza con los datos de antes, no con un gimnasio vacío. */
    @FXML
    private void recuperar() {
        Vistas.elegirRespaldo(recuperar).ifPresent(this::restaurar);
    }

    void restaurar(Path archivo) {
        ocupar(true);
        error.setText("");
        Tareas.ejecutar(() -> {
            respaldos.restaurarInicial(archivo);
            return null;
        }, listo -> alRestaurar.run(), mensaje -> {
            error.setText(mensaje);
            ocupar(false);
        });
    }
}
