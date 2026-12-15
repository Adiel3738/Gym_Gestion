package mx.gestiongym.dominio;

/** Un gimnasio. No puede existir sin un nombre válido. */
public record Negocio(String id, String nombre, String telefono, String direccion, String logo, int versionPerfil) {

    public Negocio(String id, String nombre) {
        this(id, nombre, "", "", null, 1);
    }

    public Negocio {
        nombre = nombre == null ? "" : nombre.strip();
        if (nombre.isEmpty() || nombre.length() > 100) {
            throw new ValidacionException("Escribe el nombre del gimnasio (máximo 100 caracteres).");
        }
        telefono = textoOpcional(telefono, 40, "teléfono");
        direccion = textoOpcional(direccion, 200, "dirección");
        if (logo != null && (logo.isEmpty() || logo.length() > 400_000)) {
            throw new ValidacionException("No se pudo guardar el logo.");
        }
    }

    private static String textoOpcional(String valor, int limite, String campo) {
        String texto = valor == null ? "" : valor.strip();
        if (texto.length() > limite) {
            throw new ValidacionException("Revisa el campo «" + campo + "» (máximo " + limite + " caracteres).");
        }
        return texto;
    }
}
