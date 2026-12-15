package mx.gestiongym.dominio;

import java.time.Instant;
import java.time.LocalDate;

/** La versión aumenta con cada cambio y evita sobrescribir datos que el usuario no ha visto. pagadoHasta es null si nunca ha pagado. */
public record Socio(String id, int numero, String nombre, String telefono, String correo,
                    String observaciones, boolean activo, Instant creado, int version,
                    LocalDate pagadoHasta) {

    /** El día en que vence todavía cuenta. */
    public boolean pagado(LocalDate hoy) {
        return pagadoHasta != null && !pagadoHasta.isBefore(hoy);
    }
}
