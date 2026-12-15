package mx.gestiongym.presentacion;

import java.util.prefs.Preferences;
import javafx.application.ColorScheme;
import javafx.scene.Parent;
import javafx.scene.Scene;

/** Modo claro u oscuro; se recuerda para cada usuario de Windows. */
final class Apariencia {

    private static final Preferences PREFERENCIAS = Preferences.userRoot().node("mx/gestiongym");

    private Apariencia() {
    }

    static boolean oscuro() {
        return PREFERENCIAS.getBoolean("modoOscuro", false);
    }

    static void guardar(boolean oscuro) {
        PREFERENCIAS.putBoolean("modoOscuro", oscuro);
    }

    static void aplicar(Scene escena, boolean oscuro) {
        escena.getPreferences().setColorScheme(oscuro ? ColorScheme.DARK : ColorScheme.LIGHT);
        aplicar(escena.getRoot(), oscuro);
    }

    static void aplicar(Parent raiz, boolean oscuro) {
        raiz.getStyleClass().remove("oscuro");
        if (oscuro) {
            raiz.getStyleClass().add("oscuro");
        }
    }
}
