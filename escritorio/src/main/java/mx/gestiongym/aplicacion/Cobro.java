package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.FormaPago;

/** Pago registrado. El motivo es null mientras no esté cancelado; vence es null en las visitas sueltas. */
public record Cobro(String id, int folio, Instant fecha, String socio, String concepto, LocalDate vence,
                    Dinero total, FormaPago forma, String cobro, String motivoCancelacion) {

    public boolean cancelado() {
        return motivoCancelacion != null;
    }
}
