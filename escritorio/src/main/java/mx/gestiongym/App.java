package mx.gestiongym;

import java.io.IOException;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.stage.Stage;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.infraestructura.RegistroErrores;
import mx.gestiongym.presentacion.Navegador;
import mx.gestiongym.presentacion.Tareas;

public class App extends Application {

    private volatile Respaldos respaldos;

    @Override
    public void start(Stage ventana) {
        Path carpeta = carpetaDatos();
        registrarErrores(carpeta);
        Navegador navegador = new Navegador();
        ventana.setTitle("Gimnasio"); // Cambia al nombre real en cuanto se lee la base.
        ventana.setMinWidth(1080);
        ventana.setMinHeight(640);
        ventana.setScene(navegador.escena());
        ventana.show();
        navegador.iniciar(() -> {
            var servicios = Composicion.abrir(carpeta);
            respaldos = servicios.respaldos();
            respaldos.iniciar();
            return servicios;
        });
    }

    @Override
    public void stop() {
        Tareas.cerrar();
        if (respaldos != null) {
            respaldos.cerrar();
        }
    }

    private static void registrarErrores(Path carpeta) {
        System.Logger registro = System.getLogger("gestiongym");
        try {
            new RegistroErrores(carpeta); // Queda activo hasta cerrar el programa.
        } catch (IOException e) {
            registro.log(System.Logger.Level.WARNING, "No se pudo crear el archivo de errores", e);
        }
        Thread.setDefaultUncaughtExceptionHandler((hilo, error) ->
                registro.log(System.Logger.Level.ERROR, "Error inesperado en " + hilo.getName(), error));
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
