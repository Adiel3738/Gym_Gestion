package mx.gestiongym.presentacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.concurrent.Callable;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.dominio.Negocio;

/** Decide qué pantalla se muestra. */
public class Navegador {

    private record Arranque(Servicios servicios, Optional<Negocio> negocio) {
    }

    private final Scene escena;

    public Navegador() {
        escena = new Scene(aviso("Preparando la base de datos..."), 1080, 680);
        escena.getStylesheets().add(Navegador.class.getResource("/ui/estilos.css").toExternalForm());
    }

    public Scene escena() {
        return escena;
    }

    public void iniciar(Callable<Servicios> abrir) {
        Tareas.ejecutar(() -> {
            Servicios servicios = abrir.call();
            return new Arranque(servicios, servicios.negocios().actual());
        }, a -> a.negocio().ifPresentOrElse(n -> mostrarPrincipal(a.servicios(), n),
                () -> mostrarBienvenida(a.servicios())),
                error -> escena.setRoot(aviso("No se pudo preparar la base de datos. "
                        + "Cierra el programa y vuelve a intentarlo. Si continúa, solicita soporte.")));
    }

    private void mostrarBienvenida(Servicios servicios) {
        escena.setRoot(cargar("bienvenida",
                new BienvenidaController(servicios.negocios(), n -> mostrarPrincipal(servicios, n))));
    }

    private void mostrarPrincipal(Servicios servicios, Negocio negocio) {
        escena.setRoot(cargar("socios", new SociosController(negocio, servicios.sociosDe().apply(negocio))));
    }

    private static Parent cargar(String pantalla, Object controlador) {
        FXMLLoader cargador = new FXMLLoader(Navegador.class.getResource("/ui/" + pantalla + ".fxml"));
        cargador.setController(controlador);
        try {
            return cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Label aviso(String texto) {
        Label aviso = new Label(texto);
        aviso.setWrapText(true);
        aviso.getStyleClass().add("aviso-inicial");
        return aviso;
    }
}
