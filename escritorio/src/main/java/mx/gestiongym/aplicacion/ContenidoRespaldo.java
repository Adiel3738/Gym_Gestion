package mx.gestiongym.aplicacion;

import java.time.Instant;

/** Lo que permite reconocer un respaldo antes de restaurarlo. ultimoMovimiento es null si no tiene ninguno. */
public record ContenidoRespaldo(String gimnasio, int socios, Instant ultimoMovimiento) {
}
