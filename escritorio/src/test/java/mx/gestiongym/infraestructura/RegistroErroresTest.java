package mx.gestiongym.infraestructura;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistroErroresTest {

    @TempDir Path carpeta;

    @Test
    void guardaElErrorConSuCausa() throws Exception {
        try (var registro = new RegistroErrores(carpeta)) {
            System.getLogger("gestiongym").log(System.Logger.Level.ERROR, "Falla de prueba",
                    new IllegalStateException("disco lleno"));
        }
        try (var archivos = Files.list(carpeta.resolve("logs"))) {
            String texto = Files.readString(archivos.findFirst().orElseThrow());
            assertTrue(texto.contains("Falla de prueba") && texto.contains("disco lleno"));
        }
    }
}
