package mx.gestiongym.aplicacion;

import mx.gestiongym.dominio.Periodo;
import mx.gestiongym.dominio.Plan;
import mx.gestiongym.dominio.Socio;

/** Lo que se le muestra a quien cobra. Solo se guarda si nada cambió desde entonces. */
public record Cotizacion(Socio socio, Plan plan, UltimaMembresia anterior, Periodo periodo) {

    @Override
    public String toString() {
        return plan.nombre() + " · " + plan.precio();
    }
}
