package mx.gestiongym;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {

    @Override
    public void start(Stage ventana) throws Exception {
        Scene escena = new Scene(FXMLLoader.load(App.class.getResource("/ui/inicio.fxml")), 900, 560);
        escena.getStylesheets().add(App.class.getResource("/ui/estilos.css").toExternalForm());
        ventana.setTitle("Gestión Gym");
        ventana.setScene(escena);
        ventana.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
