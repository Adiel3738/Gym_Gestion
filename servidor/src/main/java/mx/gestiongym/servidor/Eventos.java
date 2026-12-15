package mx.gestiongym.servidor;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
class Eventos {

    static final int LIMITE = 1000;

    private final JdbcTemplate bd;
    private final Claves claves;

    Eventos(JdbcTemplate bd, Claves claves) {
        this.bd = bd;
        this.claves = claves;
    }

    /** Guarda el lote completo o nada. Un evento ya recibido se ignora, así que repetir un envío no lo aplica otra vez. */
    @Transactional
    public Claves.Resultado recibir(String clave, String idNegocio, JsonNode lote) {
        var resultado = claves.comprobar(clave, idNegocio);
        if (resultado != Claves.Resultado.VALIDA) {
            return resultado;
        }
        JsonNode eventos = lote.get("eventos");
        if (eventos == null || !eventos.isArray() || eventos.size() > LIMITE) {
            throw new EventoInvalidoException("Lote mal formado");
        }
        try {
            Set<String> recibidos = yaRecibidos(idNegocio, eventos);
            LocalDateTime ahora = LocalDateTime.now(ZoneOffset.UTC);
            for (JsonNode evento : eventos) {
                String id = texto(evento, "id", "[0-9a-f]{32}");
                if (recibidos.add(id)) {
                    guardar(idNegocio, id, evento, ahora);
                }
            }
        } catch (DateTimeException | DataIntegrityViolationException e) {
            throw new EventoInvalidoException("Dato que no se puede guardar: " + e.getClass().getSimpleName());
        }
        return resultado;
    }

    private Set<String> yaRecibidos(String idNegocio, JsonNode eventos) {
        if (eventos.isEmpty()) {
            return new HashSet<>();
        }
        Object[] valores = new Object[eventos.size() + 1];
        valores[0] = idNegocio;
        for (int i = 0; i < eventos.size(); i++) {
            valores[i + 1] = texto(eventos.get(i), "id", "[0-9a-f]{32}");
        }
        List<String> ids = bd.queryForList("SELECT id_evento FROM eventos WHERE id_negocio = ? AND id_evento IN ("
                + String.join(", ", Collections.nCopies(eventos.size(), "?")) + ")", String.class, valores);
        return new HashSet<>(ids);
    }

    private void guardar(String idNegocio, String id, JsonNode evento, LocalDateTime ahora) {
        Tabla tabla = Tabla.de(texto(evento, "tabla", "[a-z]{1,20}"));
        String registro = texto(evento, "registro", "[0-9A-Za-z_-]{1,36}");
        JsonNode datos = evento.get("datos");
        if (datos == null || !datos.isObject()) {
            throw new EventoInvalidoException("Evento sin datos");
        }
        bd.update("INSERT INTO eventos (id_negocio, id_evento, tabla, id_registro, datos, creado_utc, recibido_utc) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)", idNegocio, id, tabla.nombre(), registro, datos.toString(),
                Tabla.momento(texto(evento, "creado", ".{20,35}")), ahora);
        bd.update(tabla.guardar(), tabla.valores(idNegocio, registro, datos));
    }

    private static String texto(JsonNode evento, String campo, String forma) {
        JsonNode valor = evento.get(campo);
        if (valor == null || !valor.isString() || !valor.stringValue().matches(forma)) {
            throw new EventoInvalidoException("Campo incorrecto: " + campo);
        }
        return valor.stringValue();
    }
}
