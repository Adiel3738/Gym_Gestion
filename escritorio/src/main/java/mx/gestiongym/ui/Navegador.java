package mx.gestiongym.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import mx.gestiongym.datos.BaseDatos;
import mx.gestiongym.datos.NegocioRepositorio;
import mx.gestiongym.datos.SocioRepositorio;
import mx.gestiongym.modelo.Negocio;
import mx.gestiongym.servicio.NegocioServicio;
import mx.gestiongym.servicio.SocioServicio;

/** Prepara los datos y decide qué pantalla se muestra. */
public class Navegador {

    private final Scene escena;
    private volatile BaseDatos base;

    public Navegador() {
        escena = new Scene(aviso("Preparando la base de datos..."), 1080, 660);
        escena.getStylesheets().add(Navegador.class.getResource("/ui/estilos.css").toExternalForm());
    }

    public Scene escena() {
        return escena;
    }

    public void iniciar(Path carpeta) {
        Tareas.ejecutar(() -> {
            base = new BaseDatos(carpeta);
            base.actualizar();
            return new NegocioServicio(new NegocioRepositorio(base)).actual();
        }, negocio -> negocio.ifPresentOrElse(this::mostrarPrincipal, this::mostrarBienvenida),
                error -> escena.setRoot(aviso("No se pudo preparar la base de datos. "
                        + "Cierra el programa y vuelve a intentarlo. Si continúa, solicita soporte.")));
    }

    private void mostrarBienvenida() {
        var servicio = new NegocioServicio(new NegocioRepositorio(base));
        escena.setRoot(cargar("bienvenida", new BienvenidaController(servicio, this::mostrarPrincipal)));
    }

    private void mostrarPrincipal(Negocio negocio) {
        var servicio = new SocioServicio(new SocioRepositorio(base), negocio.id());
        escena.setRoot(cargar("socios", new SociosController(negocio, servicio)));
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
