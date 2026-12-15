package mx.gestiongym.aplicacion;

import java.util.function.Function;
import mx.gestiongym.dominio.Negocio;

/** Lo que las pantallas pueden usar del sistema. */
public record Servicios(NegocioServicio negocios, Function<Negocio, SocioServicio> sociosDe) {
}
