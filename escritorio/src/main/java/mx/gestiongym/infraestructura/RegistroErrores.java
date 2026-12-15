package mx.gestiongym.infraestructura;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/** Guarda advertencias y errores en archivos rotativos para poder dar soporte. */
public final class RegistroErrores implements AutoCloseable {

    private final FileHandler archivo;

    public RegistroErrores(Path carpetaDatos) throws IOException {
        Path carpeta = Files.createDirectories(carpetaDatos.resolve("logs"));
        // En los patrones de FileHandler, % es especial.
        String patron = carpeta.toAbsolutePath().toString().replace("%", "%%") + "/gestion-gym-%u.%g.log";
        archivo = new FileHandler(patron, 1_000_000, 5, true);
        archivo.setEncoding(StandardCharsets.UTF_8.name());
        archivo.setFormatter(new SimpleFormatter());
        archivo.setLevel(Level.WARNING);
        Logger.getLogger("").addHandler(archivo);
    }

    @Override
    public void close() {
        Logger.getLogger("").removeHandler(archivo);
        archivo.close();
    }
}
