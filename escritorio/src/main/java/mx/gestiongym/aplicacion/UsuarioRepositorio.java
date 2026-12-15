package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;

public interface UsuarioRepositorio {

    boolean hayUsuarios(String idNegocio);

    List<Usuario> listar(String idNegocio);

    Optional<Usuario> buscar(String idNegocio, String idUsuario);

    Optional<Credencial> credencial(String idNegocio, String acceso);

    /** Suma un intento fallido y bloquea la cuenta si llega al límite. Nunca quita un bloqueo vigente. */
    void registrarFallo(String idUsuario, int limite, Instant ahora, Instant bloquearHasta);

    /** Devuelve false, sin limpiar nada, si otra instancia acaba de bloquear la cuenta. */
    boolean limpiarFallos(String idUsuario, Instant ahora, Instant bloqueoMaximo);

    /** Devuelve false si el gimnasio ya tiene usuarios. */
    boolean crearPrimero(String idNegocio, Usuario nuevo, String hash, String hashRecuperacion, Movimiento movimiento);

    /** Devuelve false si el nombre de acceso ya está ocupado. */
    boolean crear(String idNegocio, Usuario nuevo, String hash, Movimiento movimiento);

    /** Devuelve false si la cuenta cambió desde que se leyó o si no quedaría
     * un administrador activo con código de recuperación. */
    boolean actualizar(String idNegocio, Usuario leido, String nombre, Rol rol, boolean activo, Movimiento movimiento);

    /**
     * Cambia la contraseña y el código, y quita el bloqueo; lo que llegue en null se conserva.
     * Devuelve false si la cuenta cambió desde que se leyó.
     */
    boolean cambiarContrasena(String idNegocio, Usuario leido, String hash, String hashRecuperacion,
                           Movimiento movimiento);
}
