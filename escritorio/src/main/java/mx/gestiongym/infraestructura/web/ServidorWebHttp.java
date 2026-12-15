package mx.gestiongym.infraestructura.web;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import mx.gestiongym.aplicacion.ConexionWeb;
import mx.gestiongym.aplicacion.LoteWeb;
import mx.gestiongym.aplicacion.ServidorWeb;
import mx.gestiongym.aplicacion.ServidorWebException;

public class ServidorWebHttp implements ServidorWeb {

    // Sin seguir redirecciones: la clave solo debe llegar a la dirección configurada.
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    @Override
    public void enviar(ConexionWeb conexion, LoteWeb lote) throws ServidorWebException, InterruptedException {
        var peticion = HttpRequest.newBuilder(URI.create(conexion.direccion() + "/v1/negocios/" + lote.idNegocio()
                        + "/eventos")).timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + conexion.clave()).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(lote.json())).build();
        int codigo;
        try {
            codigo = cliente.send(peticion, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new ServidorWebException(
                    "Sin conexión con el servidor. Los registros se subirán solos cuando regrese.", e);
        }
        // Solo 204 confirma: una página de inicio de sesión del wifi, por ejemplo, responde 200.
        if (codigo != 204) {
            throw new ServidorWebException(switch (codigo) {
                case 401 -> "El servidor no reconoce la clave. Pide una nueva y vuelve a configurarla.";
                case 403 -> "Esa clave pertenece a otro gimnasio.";
                case 422 -> "El servidor rechazó un registro. Puede que necesite actualizarse; solicita soporte.";
                default -> "El servidor respondió con un problema (" + codigo + "). Se volverá a intentar.";
            }, new IOException("Respuesta HTTP " + codigo));
        }
    }
}
