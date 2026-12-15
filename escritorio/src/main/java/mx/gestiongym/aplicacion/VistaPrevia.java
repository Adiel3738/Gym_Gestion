package mx.gestiongym.aplicacion;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import mx.gestiongym.dominio.Socio;

/** Lo que se guardaría, para revisarlo antes. Los existentes permiten detectar si alguien cambió algo mientras tanto. */
public record VistaPrevia(List<Renglon> renglones, List<Socio> existentes) {

    public enum Estado {
        LISTO("Listo"), REVISAR("Revisar"), REPETIDO("Repetido"), CORREGIR("Corregir");

        private final String nombre;

        Estado(String nombre) {
            this.nombre = nombre;
        }

        @Override
        public String toString() {
            return nombre;
        }
    }

    /** El socio es null si el renglón no se importará. */
    public record Renglon(int linea, Estado estado, String nombre, String telefono, LocalDate vigenteHasta,
                          String nota, SocioImportado socio) {
    }

    public List<SocioImportado> porImportar() {
        return renglones.stream().map(Renglon::socio).filter(Objects::nonNull).toList();
    }
}
