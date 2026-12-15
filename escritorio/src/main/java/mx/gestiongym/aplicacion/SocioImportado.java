package mx.gestiongym.aplicacion;

import java.time.LocalDate;
import mx.gestiongym.dominio.DatosSocio;

/** vigenteHasta es null si no tenía una membresía pagada. */
public record SocioImportado(int numero, DatosSocio datos, LocalDate vigenteHasta) {
}
