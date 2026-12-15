package mx.gestiongym.servicio;

import java.sql.SQLException;
import java.util.List;
import mx.gestiongym.datos.SocioRepositorio;
import mx.gestiongym.modelo.DatosSocio;
import mx.gestiongym.modelo.Socio;

public class SocioServicio {

    public static final int LIMITE = 200;

    private final SocioRepositorio socios;
    private final String idNegocio;

    public SocioServicio(SocioRepositorio socios, String idNegocio) {
        this.socios = socios;
        this.idNegocio = idNegocio;
    }

    public List<Socio> buscar(String texto, boolean incluirInactivos) throws SQLException {
        return socios.buscar(idNegocio, texto == null ? "" : texto, incluirInactivos, LIMITE);
    }

    public Socio registrar(DatosSocio datos) throws SQLException {
        return socios.crear(idNegocio, validar(datos));
    }

    public void editar(String idSocio, DatosSocio datos) throws SQLException {
        comprobar(socios.actualizar(idNegocio, idSocio, validar(datos)));
    }

    public void cambiarEstado(String idSocio, boolean activo) throws SQLException {
        comprobar(socios.cambiarEstado(idNegocio, idSocio, activo));
    }

    private static void comprobar(boolean encontrado) {
        if (!encontrado) {
            throw new ValidacionException("No se encontró el socio. Actualiza la lista.");
        }
    }

    private static DatosSocio validar(DatosSocio d) {
        String nombre = limpiar(d.nombre());
        if (nombre == null || nombre.length() > 120) {
            throw new ValidacionException("Escribe el nombre del socio (máximo 120 caracteres).");
        }
        String telefono = limpiar(d.telefono());
        if (telefono != null
                && !(telefono.matches("[\\d\\s()+-]+") && telefono.replaceAll("\\D", "").matches("\\d{10,15}"))) {
            throw new ValidacionException("El teléfono debe tener entre 10 y 15 dígitos.");
        }
        String correo = limpiar(d.correo());
        if (correo != null && !correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ValidacionException("Revisa el correo; debe ser como nombre@ejemplo.com.");
        }
        String observaciones = limpiar(d.observaciones());
        if (observaciones != null && observaciones.length() > 500) {
            throw new ValidacionException("Las observaciones no pueden pasar de 500 caracteres.");
        }
        return new DatosSocio(nombre, telefono, correo, observaciones);
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
