package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.Socio;

public record ResumenSocios(int activos, int altasDeLaSemana, List<Socio> recientes, List<Socio> porVencer) {
}
