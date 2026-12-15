package mx.gestiongym;

import java.nio.file.Path;
import javafx.application.Application;
import javafx.stage.Stage;
import mx.gestiongym.presentacion.Navegador;
import mx.gestiongym.presentacion.Tareas;

public class App extends Application {

    @Override
    public void start(Stage ventana) {
        Navegador navegador = new Navegador();
        ventana.setTitle("Gestión Gym");
        ventana.setMinWidth(940);
        ventana.setMinHeight(640);
        ventana.setScene(navegador.escena());
        ventana.show();
        navegador.iniciar(() -> Composicion.abrir(carpetaDatos()));
    }

    @Override
    public void stop() {
        Tareas.cerrar();
    }

    /** Carpeta de datos: la de desarrollo si se indicó, o la del equipo. */
    private static Path carpetaDatos() {
        String indicada = System.getProperty("gestiongym.datos");
        if (indicada != null && !indicada.isBlank()) {
            return Path.of(indicada);
        }
        return Path.of(System.getenv().getOrDefault("ProgramData", "C:\\ProgramData"), "GestionGym", "datos");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
