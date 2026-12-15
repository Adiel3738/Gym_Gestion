package mx.gestiongym.aplicacion;

/** Falla técnica al leer o guardar, sin revelar qué base de datos se usa. */
public class DatosException extends RuntimeException {
    public DatosException(Throwable causa) {
        super("Falló el acceso a los datos", causa);
    }
}
