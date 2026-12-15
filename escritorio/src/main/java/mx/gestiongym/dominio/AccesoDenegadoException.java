package mx.gestiongym.dominio;

/** La cuenta perdió el permiso o dejó de estar activa; la pantalla debe cerrar la sesión. */
public class AccesoDenegadoException extends ValidacionException {
    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
