package mx.gestiongym.dominio;

import java.time.Instant;

/** La versión aumenta con cada cambio y evita sobrescribir datos que el usuario no ha visto. */
public record Socio(String id, int numero, String nombre, String telefono, String correo,
                    String observaciones, boolean activo, Instant creado, int version) {
}
