package mx.gestiongym;

import javafx.application.Application;
import javafx.stage.Stage;
import mx.gestiongym.datos.BaseDatos;
import mx.gestiongym.ui.Navegador;
import mx.gestiongym.ui.Tareas;

public class App extends Application {

    @Override
    public void start(Stage ventana) {
        Navegador navegador = new Navegador();
        ventana.setTitle("Gestión Gym");
        ventana.setMinWidth(940);
        ventana.setMinHeight(600);
        ventana.setScene(navegador.escena());
        ventana.show();
        navegador.iniciar(BaseDatos.carpetaPredeterminada());
    }

    @Override
    public void stop() {
        Tareas.cerrar();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
