package mx.gestiongym.aplicacion;

/** Estado actual de los socios registrados durante el periodo consultado. */
public record ReporteAltas(int total, int activos) {
    public int inactivos() {
        return total - activos;
    }
}
