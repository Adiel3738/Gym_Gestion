package mx.gestiongym.dominio;

/** Un gimnasio. No puede existir sin un nombre válido. */
public record Negocio(String id, String nombre) {

    public Negocio {
        nombre = nombre == null ? "" : nombre.strip();
        if (nombre.isEmpty() || nombre.length() > 100) {
            throw new ValidacionException("Escribe el nombre del gimnasio (máximo 100 caracteres).");
        }
    }
}
