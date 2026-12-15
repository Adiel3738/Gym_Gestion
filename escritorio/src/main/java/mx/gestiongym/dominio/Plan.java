package mx.gestiongym.dominio;

public record Plan(String id, DatosPlan datos, boolean activo, int version) {

    public String nombre() {
        return datos.nombre();
    }

    public Dinero precio() {
        return datos.precio();
    }

    public Duracion duracion() {
        return datos.duracion();
    }
}
