package mx.gestiongym.dominio;

/** Datos editables de un socio, ya limpios y validados. Los opcionales vacíos quedan en null. */
public record DatosSocio(String nombre, String telefono, String correo, String observaciones) {

    public DatosSocio {
        nombre = limpiar(nombre);
        telefono = limpiar(telefono);
        correo = limpiar(correo);
        observaciones = limpiar(observaciones);
        if (nombre == null || nombre.length() > 120) {
            throw new ValidacionException("Escribe el nombre del socio (máximo 120 caracteres).");
        }
        if (telefono != null
                && !(telefono.matches("[\\d\\s()+-]+") && telefono.replaceAll("\\D", "").matches("\\d{10,15}"))) {
            throw new ValidacionException("El teléfono debe tener entre 10 y 15 dígitos.");
        }
        if (correo != null && !correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ValidacionException("Revisa el correo; debe ser como nombre@ejemplo.com.");
        }
        if (observaciones != null && observaciones.length() > 500) {
            throw new ValidacionException("Las observaciones no pueden pasar de 500 caracteres.");
        }
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
