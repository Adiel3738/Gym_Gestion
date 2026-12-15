package mx.gestiongym.aplicacion;

import java.time.Instant;
import mx.gestiongym.dominio.Usuario;

/** Datos internos para comprobar el acceso; no deben llegar a las pantallas. */
public record Credencial(Usuario usuario, String hashContrasena, String hashRecuperacion, Instant bloqueadoHasta) {
}
