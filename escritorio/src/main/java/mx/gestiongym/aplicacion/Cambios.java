package mx.gestiongym.aplicacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Describe qué campos cambiaron, con su valor anterior y el nuevo. */
final class Cambios {

    private final List<String> lista = new ArrayList<>();

    Cambios agregar(String campo, Object antes, Object ahora) {
        if (!Objects.equals(antes, ahora)) {
            lista.add(campo + " «" + mostrar(antes) + "» → «" + mostrar(ahora) + "»");
        }
        return this;
    }

    String texto() {
        return String.join("; ", lista);
    }

    private static Object mostrar(Object valor) {
        return valor == null ? "vacío" : valor;
    }
}
