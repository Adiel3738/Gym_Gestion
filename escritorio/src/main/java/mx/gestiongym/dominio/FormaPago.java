package mx.gestiongym.dominio;

public enum FormaPago {
    EFECTIVO("Efectivo"), TRANSFERENCIA("Transferencia");

    private final String nombre;

    FormaPago(String nombre) {
        this.nombre = nombre;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
