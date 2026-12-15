package mx.gestiongym.presentacion;

import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import mx.gestiongym.dominio.Negocio;

/** Logo y nombre del gimnasio. Es la única marca que ve la persona; el nombre del programa no aparece. */
public class Firma extends HBox {

    private static final int ICONO = 52;
    private static final int DETALLE = 5;

    private final StackPane logo = new StackPane();
    private final Label nombre = new Label();

    public Firma() {
        getStyleClass().add("firma");
        logo.getStyleClass().addAll("simbolo", "grande");
        nombre.setId("nombreGimnasio");
        nombre.getStyleClass().add("marca");
        nombre.setWrapText(true);
        nombre.setMinWidth(0);
        nombre.setTooltip(new Tooltip()); // Un nombre muy largo se abrevia en tres líneas.
        HBox.setHgrow(nombre, Priority.ALWAYS);
        getChildren().addAll(logo, nombre);
    }

    Firma(Negocio negocio) {
        this();
        mostrar(negocio);
    }

    void mostrar(Negocio negocio) {
        nombre.setText(negocio.nombre());
        nombre.getTooltip().setText(negocio.nombre());
        SelectorLogo.mostrar(logo, negocio.logo());
    }

    /** Pone el nombre y el logo en la barra de la ventana y en la de tareas. */
    static void enVentana(Scene escena, Negocio negocio) {
        if (escena != null && escena.getWindow() instanceof Stage ventana) {
            ventana.setTitle(negocio.nombre());
            StackPane icono = new StackPane();
            icono.getStyleClass().addAll("simbolo", "grande");
            SelectorLogo.mostrar(icono, negocio.logo(), DETALLE);
            Scene lienzo = new Scene(icono, ICONO, ICONO, Color.TRANSPARENT);
            lienzo.getStylesheets().setAll(escena.getStylesheets());
            lienzo.snapshot(null); // Aplica los estilos y acomoda el contenido.
            // La ventana usa la pequeña; el acceso directo del escritorio, la grande.
            ventana.getIcons().setAll(foto(icono, 1), foto(icono, DETALLE));
        }
    }

    private static WritableImage foto(StackPane icono, int escala) {
        var opciones = new SnapshotParameters();
        opciones.setFill(Color.TRANSPARENT);
        opciones.setTransform(new Scale(escala, escala));
        var foto = icono.snapshot(opciones, null);
        int lado = ICONO * escala;
        // JavaFX ignora como icono el formato de una captura; copiarla a una imagen nueva la deja en uno que sí acepta.
        var imagen = new WritableImage(lado, lado);
        imagen.getPixelWriter().setPixels(0, 0, lado, lado, foto.getPixelReader(), 0, 0);
        return imagen;
    }
}
