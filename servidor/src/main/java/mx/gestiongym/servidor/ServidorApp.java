package mx.gestiongym.servidor;

import java.util.Arrays;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Sin argumentos atiende la API. Con {@code --crear-clave="Gym Titan"} o {@code --revocar-clave="Gym Titan"} hace
 * solo eso y termina. Para reemplazar la clave de un gimnasio se agrega {@code --negocio=su-identificador}.
 */
@SpringBootApplication
public class ServidorApp {

    public static void main(String[] args) {
        boolean orden = Arrays.stream(args).anyMatch(a -> a.startsWith("--crear-clave") || a.startsWith("--revocar-clave"));
        var app = new SpringApplicationBuilder(ServidorApp.class)
                .web(orden ? WebApplicationType.NONE : WebApplicationType.SERVLET).run(args);
        if (orden) {
            try (app) {
                var entorno = app.getEnvironment();
                var claves = app.getBean(Claves.class);
                String nueva = entorno.getProperty("crear-clave");
                String revocada = entorno.getProperty("revocar-clave");
                if (nueva != null && !nueva.isBlank()) {
                    System.out.println("\nClave de " + nueva + " (no se volverá a mostrar):\n"
                            + claves.crear(nueva, entorno.getProperty("negocio")) + "\n");
                } else if (revocada != null && !revocada.isBlank()) {
                    System.out.println(claves.revocar(revocada) ? "\nClave revocada.\n" : "\nNo existe esa clave activa.\n");
                } else {
                    System.out.println("\nEscribe el nombre del gimnasio: --crear-clave=\"Gym Titan\"\n");
                }
            }
        }
    }
}
