package mx.gestiongym.dominio;

import java.util.Set;

public enum Rol {
    ADMINISTRADOR("Administrador", Set.of(Permiso.values())),
    EMPLEADO("Empleado", Set.of(Permiso.ATENDER_SOCIOS, Permiso.COBRAR));

    private final String nombre;
    private final Set<Permiso> permisos;

    Rol(String nombre, Set<Permiso> permisos) {
        this.nombre = nombre;
        this.permisos = permisos;
    }

    public boolean puede(Permiso permiso) {
        return permisos.contains(permiso);
    }

    @Override
    public String toString() {
        return nombre;
    }
}
