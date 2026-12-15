package mx.gestiongym.dominio;

/** Error que el usuario puede corregir; su mensaje se muestra en pantalla. */
public class ValidacionException extends RuntimeException {
    public ValidacionException(String mensaje) {
        super(mensaje);
    }
}
