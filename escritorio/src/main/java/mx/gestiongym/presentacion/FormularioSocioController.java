package mx.gestiongym.presentacion;

import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;

public class FormularioSocioController {

    private final SocioServicio servicio;
    private final Socio original;
    private final Consumer<Socio> alGuardar;
    private final Runnable alCancelar;

    @FXML private Label titulo;
    @FXML private TextField nombre;
    @FXML private TextField telefono;
    @FXML private TextField correo;
    @FXML private TextArea observaciones;
    @FXML private Label errorFormulario;
    @FXML private Button guardar;
    @FXML private Button cancelar;

    FormularioSocioController(SocioServicio servicio, Socio original, Consumer<Socio> alGuardar, Runnable alCancelar) {
        this.servicio = servicio;
        this.original = original;
        this.alGuardar = alGuardar;
        this.alCancelar = alCancelar;
    }

    @FXML
    private void initialize() {
        if (original != null) {
            titulo.setText("Editar socio " + original.numero());
            nombre.setText(original.nombre());
            telefono.setText(original.telefono());
            correo.setText(original.correo());
            observaciones.setText(original.observaciones());
        }
    }

    void enfocar() {
        nombre.requestFocus();
    }

    @FXML
    private void guardarSocio() {
        String n = nombre.getText();
        String t = telefono.getText();
        String c = correo.getText();
        String o = observaciones.getText();
        guardando(true); // Evita registrar dos veces con doble clic.
        Tareas.ejecutar(() -> {
            DatosSocio datos = new DatosSocio(n, t, c, o);
            if (original == null) {
                return servicio.registrar(datos);
            }
            servicio.editar(original, datos);
            return original;
        }, alGuardar, error -> {
            guardando(false);
            errorFormulario.setText(error);
        });
    }

    private void guardando(boolean enCurso) {
        guardar.setDisable(enCurso);
        cancelar.setDisable(enCurso);
    }

    @FXML
    private void cancelarEdicion() {
        alCancelar.run();
    }
}
