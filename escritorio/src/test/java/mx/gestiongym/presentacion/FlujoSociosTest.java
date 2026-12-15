package mx.gestiongym.presentacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.Socio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Recorre las pantallas reales: configurar, registrar, corregir un error, editar y buscar. */
class FlujoSociosTest {

    @TempDir Path carpeta;
    private Scene escena;

    @Test
    void flujoCompleto() throws Exception {
        Platform.startup(() -> { });
        Navegador navegador = enVentana(Navegador::new);
        escena = navegador.escena();
        enVentana(() -> { navegador.iniciar(() -> Composicion.abrir(carpeta)); return null; });

        esperar(() -> nodo("#continuar") != null);
        pulsar("#continuar");
        esperar(() -> !texto("#error").isEmpty());
        escribir("#nombre", "Gym Prueba");
        pulsar("#continuar");
        esperar(() -> nodo("#tabla") != null);
        assertEquals("Gym Prueba", enVentana(() -> texto("#nombreNegocio")));

        pulsar("#nuevo");
        escribir("#nombre", "María Gómez");
        escribir("#telefono", "123");
        pulsar("#guardar");
        esperar(() -> texto("#errorFormulario").contains("teléfono"));
        escribir("#telefono", "5512345678");
        pulsar("#guardar");
        esperar(() -> tabla().getItems().size() == 1 && tabla().getSelectionModel().getSelectedItem() != null);
        assertFalse(enVentana(() -> nodo("#hoja").isVisible()));
        assertTrue(enVentana(() -> nodo("#guardar").isDisabled()), "una hoja oculta no debe guardar");

        pulsar("#editar");
        escribir("#nombre", "María Gómez Ruiz");
        pulsar("#guardar");
        esperar(() -> tabla().getItems().getFirst().nombre().equals("María Gómez Ruiz"));

        escribir("#busqueda", "nadie");
        esperar(() -> tabla().getItems().isEmpty());
        escribir("#busqueda", "maria");
        esperar(() -> tabla().getItems().size() == 1);
    }

    private Node nodo(String id) {
        return escena.lookup(id);
    }

    private String texto(String id) {
        return ((Label) nodo(id)).getText();
    }

    @SuppressWarnings("unchecked")
    private TableView<Socio> tabla() {
        return (TableView<Socio>) nodo("#tabla");
    }

    private void pulsar(String id) throws Exception {
        enVentana(() -> {
            Button boton = (Button) nodo(id);
            assertFalse(boton.isDisabled(), id + " está deshabilitado");
            boton.fire();
            return null;
        });
    }

    private void escribir(String id, String valor) throws Exception {
        enVentana(() -> { ((TextInputControl) nodo(id)).setText(valor); return null; });
    }

    private static <T> T enVentana(Callable<T> accion) throws Exception {
        var resultado = new CompletableFuture<T>();
        Platform.runLater(() -> {
            try {
                resultado.complete(accion.call());
            } catch (Throwable e) {
                resultado.completeExceptionally(e);
            }
        });
        return resultado.get(10, TimeUnit.SECONDS);
    }

    private static void esperar(Callable<Boolean> condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!enVentana(condicion)) {
            assertTrue(System.nanoTime() < limite, "La pantalla no llegó al estado esperado");
            Thread.sleep(30);
        }
    }
}
