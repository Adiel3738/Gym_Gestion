package mx.gestiongym.aplicacion;

import java.net.URI;
import mx.gestiongym.dominio.ValidacionException;

/** A dónde se suben los registros. La clave la entrega quien administra el servidor. */
public record ConexionWeb(String direccion, String clave) {

    public ConexionWeb {
        direccion = direccion == null ? "" : direccion.strip().replaceAll("/+$", "");
        clave = clave == null ? "" : clave.strip();
        if (!segura(direccion)) {
            throw new ValidacionException("La dirección debe empezar con https://, por ejemplo https://api.migimnasio.com");
        }
        if (!clave.matches("[A-Za-z0-9_-]{43}")) {
            throw new ValidacionException("La clave no está completa. Cópiala tal como la entregó el servidor.");
        }
    }

    /** Sin HTTPS, cualquiera en la red podría leer los datos. Solo se acepta para probar en el mismo equipo. */
    private static boolean segura(String direccion) {
        try {
            URI uri = URI.create(direccion);
            return uri.getHost() != null && uri.getQuery() == null && uri.getUserInfo() == null
                    && uri.getFragment() == null
                    && ("https".equals(uri.getScheme())
                            || "http".equals(uri.getScheme()) && uri.getHost().matches("localhost|127\\.0\\.0\\.1"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public String toString() {
        return direccion; // La clave no debe acabar en un registro de errores.
    }
}
