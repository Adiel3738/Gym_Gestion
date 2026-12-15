package mx.gestiongym.dominio;

import java.text.Normalizer;
import java.util.Locale;

/** Formas de comparar lo que escriben las personas. */
public final class Texto {

    private Texto() {
    }

    /** Sin acentos, mayúsculas ni espacios de más. */
    public static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    public static String soloDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }
}
