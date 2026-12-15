package mx.gestiongym.dominio;

import java.util.Locale;

/** Datos de una cuenta, ya limpios y validados. */
public record DatosUsuario(String nombre, String acceso, Rol rol) {

    public DatosUsuario {
        nombre = nombre == null ? "" : nombre.strip();
        acceso = normalizarAcceso(acceso);
        if (nombre.isEmpty() || nombre.length() > 120) {
            throw new ValidacionException("Escribe el nombre de la persona (máximo 120 caracteres).");
        }
        if (!acceso.matches("[a-z0-9._-]{3,30}")) {
            throw new ValidacionException("El usuario debe tener de 3 a 30 letras sin acento, números, puntos o guiones.");
        }
        if (rol == null) {
            throw new ValidacionException("Elige un rol.");
        }
    }

    public static String normalizarAcceso(String acceso) {
        return acceso == null ? "" : acceso.strip().toLowerCase(Locale.ROOT);
    }

    /** Reglas para una contraseña nueva. */
    public static void validarContrasena(String contrasena, String acceso) {
        if (contrasena == null || contrasena.length() < 8 || contrasena.length() > 128) {
            throw new ValidacionException("La contraseña debe tener entre 8 y 128 caracteres.");
        }
        if (!acceso.isEmpty() && contrasena.toLowerCase(Locale.ROOT).contains(acceso)
                || contrasena.chars().distinct().count() < 4) {
            throw new ValidacionException("Elige una contraseña más difícil: no repitas caracteres ni incluyas el usuario.");
        }
    }
}
