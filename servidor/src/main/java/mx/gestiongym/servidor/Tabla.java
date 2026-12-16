package mx.gestiongym.servidor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/** Columnas que se aceptan de cada tabla. Los nombres del SQL salen de aquí, nunca de lo recibido. */
enum Tabla {
    NEGOCIOS("nombre:T telefono:T direccion:T logo:T precio_visita_centavos:N creado_utc:M version_perfil:N"),
    USUARIOS("nombre:T acceso:T rol:T activo:N creado_utc:M"),
    SOCIOS("numero:N nombre:T telefono:T correo:T observaciones:T activo:N creado_utc:M version:N importado:N "
            + "vigente_hasta:D eliminado_utc:M"),
    PLANES("nombre:T precio_centavos:N duracion:T activo:N creado_utc:M version:N"),
    PAGOS("folio:N concepto:T total_centavos:N forma:T id_usuario:T cobrado_utc:M cancelado_utc:M cancelado_por:T "
            + "motivo_cancelacion:T"),
    MEMBRESIAS("id_socio:T id_plan:T id_pago:T inicio:D vence:D dia_corte:N"),
    VISITAS("id_socio:T nombre:T id_pago:T id_usuario:T dia:D registrada_utc:M anulada_utc:M anulada_por:T "
            + "motivo_anulacion:T"),
    AUDITORIA("id_usuario:T nombre_usuario:T accion:T id_registro:T detalle:T fecha_utc:M");

    /** Las que un programa anterior todavía no envía. */
    private static final Set<String> AGREGADAS = Set.of("socios.importado", "socios.vigente_hasta",
            "socios.eliminado_utc", "visitas.anulada_utc", "visitas.anulada_por", "visitas.motivo_anulacion");

    /** Nombre de la columna y su tipo: T texto, N número entero, D día, M momento en UTC. */
    private final Map<String, Character> columnas = new LinkedHashMap<>();
    private final String guardar;

    Tabla(String definicion) {
        for (String columna : definicion.split(" ")) {
            columnas.put(columna.split(":")[0], columna.charAt(columna.length() - 1));
        }
        guardar = "INSERT INTO " + nombre() + " (id_negocio, id, " + String.join(", ", columnas.keySet()) + ") VALUES ("
                + String.join(", ", Collections.nCopies(columnas.size() + 2, "?")) + ") ON DUPLICATE KEY UPDATE "
                + columnas.keySet().stream().map(c -> c + " = VALUES(" + c + ")").collect(Collectors.joining(", "));
    }

    static Tabla de(String nombre) {
        for (Tabla tabla : values()) {
            if (tabla.nombre().equals(nombre)) {
                return tabla;
            }
        }
        throw new EventoInvalidoException("Tabla desconocida");
    }

    String nombre() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Inserta el registro o lo actualiza si ya existe. */
    String guardar() {
        return guardar;
    }

    Object[] valores(String idNegocio, String idRegistro, JsonNode datos) {
        List<Object> valores = new ArrayList<>(List.of(idNegocio, idRegistro));
        columnas.forEach((columna, tipo) -> {
            JsonNode valor = datos.get(columna);
            if (valor == null) { // Falta, que no es lo mismo que venir en null.
                if (AGREGADAS.contains(nombre() + "." + columna)) {
                    valores.add(columna.equals("importado") ? 0 : null);
                    return;
                }
                throw new EventoInvalidoException("Falta " + nombre() + "." + columna);
            }
            valores.add(valor.isNull() ? null : convertir(tipo, valor));
        });
        return valores.toArray();
    }

    private Object convertir(char tipo, JsonNode valor) {
        if (tipo == 'N' ? !valor.isIntegralNumber() : !valor.isString()) {
            throw new EventoInvalidoException("Tipo incorrecto en " + nombre());
        }
        return switch (tipo) {
            case 'N' -> valor.longValue();
            case 'D' -> LocalDate.parse(valor.stringValue());
            case 'M' -> momento(valor.stringValue());
            default -> valor.stringValue();
        };
    }

    static LocalDateTime momento(String texto) {
        return LocalDateTime.ofInstant(Instant.parse(texto).truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
    }
}
