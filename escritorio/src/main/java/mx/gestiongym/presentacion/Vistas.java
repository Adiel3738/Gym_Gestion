package mx.gestiongym.presentacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Label;

final class Vistas {

    static final Locale MEXICO = Locale.of("es", "MX");

    private Vistas() {
    }

    static Parent cargar(String pantalla, Object controlador) {
        FXMLLoader cargador = new FXMLLoader(Vistas.class.getResource("/ui/" + pantalla + ".fxml"));
        cargador.setController(controlador);
        try {
            return cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Círculo con las iniciales del nombre y del primer apellido. */
    static Label avatar(String nombre) {
        String[] partes = nombre.strip().split("\\s+");
        String iniciales = inicial(partes[0]) + (partes.length > 1 ? inicial(partes[1]) : "");
        Label avatar = new Label(iniciales.toUpperCase(MEXICO));
        avatar.getStyleClass().addAll("avatar", "tono-" + Math.floorMod(nombre.hashCode(), 4));
        return avatar;
    }

    private static String inicial(String palabra) {
        return palabra.substring(0, palabra.offsetByCodePoints(0, 1));
    }
}
