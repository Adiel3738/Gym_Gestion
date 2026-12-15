package mx.gestiongym.dominio;

public record Usuario(String id, String nombre, String acceso, Rol rol, boolean activo, int version) {
}
