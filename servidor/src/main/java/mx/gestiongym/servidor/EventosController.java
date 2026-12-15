package mx.gestiongym.servidor;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Recibe los registros de cada equipo. Esta API solo guarda: no devuelve datos de ningún gimnasio. */
@RestController
class EventosController {

    private static final Logger REGISTRO = LoggerFactory.getLogger(EventosController.class);
    private static final int MAXIMO = 4 * 1024 * 1024;

    private final Eventos eventos;
    private final JsonMapper json;

    EventosController(Eventos eventos, JsonMapper json) {
        this.eventos = eventos;
        this.json = json;
    }

    @GetMapping("/salud")
    String salud() {
        return "ok";
    }

    @PostMapping("/v1/negocios/{idNegocio:[0-9a-f-]{36}}/eventos")
    ResponseEntity<Void> recibir(@PathVariable String idNegocio, HttpServletRequest peticion,
                                 @RequestHeader(name = "Authorization", defaultValue = "") String autorizacion)
            throws IOException {
        if (!autorizacion.matches("Bearer [A-Za-z0-9_-]{43}")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build(); // Sin leer lo que envió.
        }
        byte[] cuerpo = peticion.getInputStream().readNBytes(MAXIMO + 1);
        if (cuerpo.length > MAXIMO) {
            return ResponseEntity.status(413).build();
        }
        try {
            return ResponseEntity.status(switch (eventos.recibir(autorizacion.substring(7), idNegocio,
                    json.readTree(cuerpo))) {
                case VALIDA -> HttpStatus.NO_CONTENT;
                case DESCONOCIDA -> HttpStatus.UNAUTHORIZED;
                case DE_OTRO_NEGOCIO -> HttpStatus.FORBIDDEN;
            }).build();
        } catch (JacksonException | EventoInvalidoException e) {
            // El motivo ayuda a dar soporte; los datos del socio no se anotan.
            REGISTRO.warn("Lote rechazado de {}: {}", idNegocio,
                    e instanceof EventoInvalidoException ? e.getMessage() : "JSON mal formado");
            return ResponseEntity.status(422).build();
        }
    }
}
