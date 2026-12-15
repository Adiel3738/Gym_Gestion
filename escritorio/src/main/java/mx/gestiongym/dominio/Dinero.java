package mx.gestiongym.dominio;

import java.util.Locale;

/** Pesos guardados como centavos enteros, para no perder centavos al redondear. */
public record Dinero(long centavos) {

    /** Acepta «450», «450.50» o «$1,200.00». Rechaza «450,50» para no confundirlo con 45,050. */
    public static Dinero leer(String texto) {
        String limpio = texto == null ? "" : texto.strip().replaceFirst("^\\$\\s*", "");
        if (!limpio.matches("(\\d{1,6}|\\d{1,3},\\d{3})(\\.\\d{1,2})?")) {
            throw new ValidacionException("Escribe el precio en pesos, por ejemplo 450 o 450.50.");
        }
        String[] partes = limpio.replace(",", "").split("\\.");
        String centavos = partes.length == 1 ? "00" : (partes[1] + "0").substring(0, 2);
        return new Dinero(Long.parseLong(partes[0]) * 100 + Long.parseLong(centavos));
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "$%,d.%02d", centavos / 100, centavos % 100);
    }
}
