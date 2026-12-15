package mx.gestiongym;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Falla si una capa usa algo que no le corresponde. */
class ArquitecturaTest {

    private static final Map<String, List<String>> PROHIBIDO = Map.of(
            "dominio", List.of("mx.gestiongym.aplicacion", "mx.gestiongym.infraestructura",
                    "mx.gestiongym.presentacion", "java.sql", "javafx"),
            "aplicacion", List.of("mx.gestiongym.infraestructura", "mx.gestiongym.presentacion", "java.sql", "javafx"),
            "infraestructura", List.of("mx.gestiongym.presentacion", "javafx"),
            "presentacion", List.of("mx.gestiongym.infraestructura", "java.sql"));

    @Test
    void lasCapasRespetanSusDependencias() throws Exception {
        for (var regla : PROHIBIDO.entrySet()) {
            Path capa = Path.of("src/main/java/mx/gestiongym", regla.getKey());
            try (var archivos = Files.walk(capa)) {
                var clases = archivos.filter(a -> a.toString().endsWith(".java")).toList();
                assertFalse(clases.isEmpty(), "No hay clases en " + capa);
                for (Path clase : clases) {
                    String codigo = Files.readString(clase);
                    for (String paquete : regla.getValue()) {
                        assertFalse(codigo.contains(paquete + "."), clase + " no debe usar " + paquete);
                    }
                }
            }
        }
    }
}
