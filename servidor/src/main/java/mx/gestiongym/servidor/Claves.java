package mx.gestiongym.servidor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Cada gimnasio tiene su clave. Aquí solo se guarda su huella: una copia de esta base no sirve para entrar. */
@Component
class Claves {

    enum Resultado { VALIDA, DESCONOCIDA, DE_OTRO_NEGOCIO }

    private final JdbcTemplate bd;

    Claves(JdbcTemplate bd) {
        this.bd = bd;
    }

    /** Sin negocio, la clave queda ligada al primer gimnasio que la use. */
    String crear(String nombre, String idNegocio) {
        byte[] azar = new byte[32];
        new SecureRandom().nextBytes(azar);
        String clave = Base64.getUrlEncoder().withoutPadding().encodeToString(azar);
        bd.update("INSERT INTO claves (nombre, hash, id_negocio, creada_utc) VALUES (?, ?, ?, ?)", nombre,
                huella(clave), idNegocio, LocalDateTime.now(ZoneOffset.UTC));
        return clave;
    }

    boolean revocar(String nombre) {
        return bd.update("UPDATE claves SET activa = FALSE WHERE nombre = ? AND activa", nombre) > 0;
    }

    /** La transacción conserva el turno de escritura de este gimnasio hasta confirmar el lote. */
    Resultado comprobar(String clave, String idNegocio) {
        record Fila(long id, String idNegocio) {
        }
        var filas = bd.query("SELECT id_clave, id_negocio FROM claves WHERE hash = ? AND activa FOR UPDATE",
                (r, n) -> new Fila(r.getLong(1), r.getString(2)), huella(clave));
        if (filas.isEmpty()) {
            return Resultado.DESCONOCIDA;
        }
        Fila fila = filas.getFirst();
        if (fila.idNegocio() != null && !fila.idNegocio().equals(idNegocio)) {
            return Resultado.DE_OTRO_NEGOCIO;
        }
        // Distintas claves del mismo gimnasio comparten este turno.
        bd.update("INSERT INTO turno_respaldo (id_negocio) VALUES (?) "
                + "ON DUPLICATE KEY UPDATE id_negocio = turno_respaldo.id_negocio", idNegocio);
        if (fila.idNegocio() == null) {
            // Quien conozca el identificador de otro gimnasio no puede apropiárselo con una clave nueva.
            Integer ocupado = bd.queryForObject("SELECT COUNT(*) FROM claves WHERE id_negocio = ?", Integer.class, idNegocio);
            if (ocupado != null && ocupado > 0) {
                return Resultado.DE_OTRO_NEGOCIO;
            }
        }
        bd.update("UPDATE claves SET id_negocio = ?, usada_utc = ? WHERE id_clave = ?", idNegocio,
                LocalDateTime.now(ZoneOffset.UTC), fila.id());
        return Resultado.VALIDA;
    }

    private static String huella(String clave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(clave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
