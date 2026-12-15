package mx.gestiongym.aplicacion;

/** El mensaje se muestra a la persona. */
public class ServidorWebException extends Exception {

    public ServidorWebException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
