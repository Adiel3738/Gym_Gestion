package mx.gestiongym.aplicacion;

import java.nio.file.Path;

public interface LectorArchivo {

    /** Un renglón por línea y sus celdas separadas por tabuladores. La hoja es null si el archivo no tiene hojas. */
    record Contenido(String hoja, String texto) {
    }

    Contenido leer(Path archivo);
}
