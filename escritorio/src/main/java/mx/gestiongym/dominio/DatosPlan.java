package mx.gestiongym.dominio;

public record DatosPlan(String nombre, Dinero precio, Duracion duracion) {

    public DatosPlan {
        nombre = nombre == null ? "" : nombre.strip();
        if (nombre.isEmpty() || nombre.length() > 60) {
            throw new ValidacionException("Escribe el nombre del plan (máximo 60 caracteres).");
        }
        if (precio == null || precio.centavos() <= 0) {
            throw new ValidacionException("El precio debe ser mayor que cero.");
        }
        if (duracion == null) {
            throw new ValidacionException("Elige la duración del plan.");
        }
    }
}
