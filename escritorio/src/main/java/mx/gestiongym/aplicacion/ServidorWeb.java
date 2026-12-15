package mx.gestiongym.aplicacion;

public interface ServidorWeb {

    /** Regresa solo si el servidor guardó el lote completo. Repetir un lote no duplica nada. */
    void enviar(ConexionWeb conexion, LoteWeb lote) throws ServidorWebException, InterruptedException;
}
