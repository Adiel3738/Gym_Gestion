package mx.gestiongym.dominio;

import java.time.Instant;

public record Socio(String id, int numero, String nombre, String telefono, String correo,
                    String observaciones, boolean activo, Instant creado) {
}
