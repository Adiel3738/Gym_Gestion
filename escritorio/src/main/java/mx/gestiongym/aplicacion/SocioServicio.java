package mx.gestiongym.aplicacion;

import java.util.List;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.ValidacionException;

public class SocioServicio {

    public static final int LIMITE = 200;

    private final SocioRepositorio socios;
    private final String idNegocio;

    public SocioServicio(SocioRepositorio socios, String idNegocio) {
        this.socios = socios;
        this.idNegocio = idNegocio;
    }

    public List<Socio> buscar(String texto, boolean incluirInactivos) {
        return socios.buscar(idNegocio, texto == null ? "" : texto, incluirInactivos, LIMITE);
    }

    public Socio registrar(DatosSocio datos) {
        return socios.crear(idNegocio, datos);
    }

    public void editar(String idSocio, DatosSocio datos) {
        comprobar(socios.actualizar(idNegocio, idSocio, datos));
    }

    public void cambiarEstado(String idSocio, boolean activo) {
        comprobar(socios.cambiarEstado(idNegocio, idSocio, activo));
    }

    private static void comprobar(boolean encontrado) {
        if (!encontrado) {
            throw new ValidacionException("No se encontró el socio. Actualiza la lista.");
        }
    }
}
