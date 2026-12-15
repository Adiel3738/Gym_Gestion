package mx.gestiongym;

import java.io.IOException;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.collections.ListChangeListener;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.stage.Stage;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.infraestructura.IconoWindows;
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
        ventana.getIcons().addListener((ListChangeListener<Image>) cambio -> guardarIcono(carpeta, ventana));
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

    private static void guardarIcono(Path carpeta, Stage ventana) {
        if (ventana.getIcons().isEmpty()) {
            return;
        }
        Image mayor = ventana.getIcons().getLast();
        int lado = (int) mayor.getWidth();
        int[] argb = new int[lado * lado];
        mayor.getPixelReader().getPixels(0, 0, lado, lado, PixelFormat.getIntArgbInstance(), argb, 0, lado);
        Thread.ofVirtual().start(() -> {
            try {
                IconoWindows.guardar(carpeta.resolve("icono.ico"), argb, lado);
            } catch (IOException e) {
                System.getLogger("gestiongym").log(System.Logger.Level.WARNING, "No se pudo guardar el icono", e);
            }
        });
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
