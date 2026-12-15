package mx.gestiongym.presentacion;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.ValidacionException;

/** Ejecuta las operaciones de datos en orden y fuera del hilo de la ventana. */
public final class Tareas {

    private static final ExecutorService HILO =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "datos"));

    // Solo se usa desde el hilo de la ventana.
    private static Consumer<String> alPerderAcceso;

    private Tareas() {
    }

    /** Qué hacer si a la persona le quitan el permiso con la sesión abierta; null si nadie ha entrado. */
    static void siPierdeAcceso(Consumer<String> accion) {
        alPerderAcceso = accion;
    }

    public static <T> void ejecutar(Callable<T> trabajo, Consumer<T> alTerminar, Consumer<String> alFallar) {
        if (HILO.isShutdown()) {
            return; // El programa se está cerrando.
        }
        Task<T> tarea = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.call();
            }
        };
        tarea.setOnSucceeded(e -> alTerminar.accept(tarea.getValue()));
        tarea.setOnFailed(e -> {
            Throwable error = tarea.getException();
            Consumer<String> salida = alPerderAcceso;
            if (error instanceof AccesoDenegadoException && salida != null) {
                alPerderAcceso = null;
                salida.accept(error.getMessage());
            } else if (error instanceof ValidacionException) {
                alFallar.accept(error.getMessage());
            } else {
                System.getLogger("gestiongym").log(System.Logger.Level.ERROR, "Error en una operación", error);
                alFallar.accept("No se pudo completar la operación. Vuelve a intentarlo.");
            }
        });
        HILO.execute(tarea);
    }

    /** Deja terminar lo pendiente: al cerrar no se corta un guardado. */
    public static void cerrar() {
        HILO.shutdown();
        try {
            HILO.awaitTermination(10, TimeUnit.SECONDS); // La copia final debe incluir ese último guardado.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
