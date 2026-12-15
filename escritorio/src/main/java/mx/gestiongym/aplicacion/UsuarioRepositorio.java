package mx.gestiongym.aplicacion;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;

public interface UsuarioRepositorio {

    boolean hayUsuarios(String idNegocio);

    List<Usuario> listar(String idNegocio);

    Optional<Usuario> buscar(String idNegocio, String idUsuario);

    Optional<Credencial> credencial(String idNegocio, String acceso);

    /**
     * Suma un intento fallido y bloquea la cuenta si llega al límite. Nunca quita un bloqueo vigente.
     * Consulta la hora cuando ya nadie más puede escribir; una hora leída antes podría estar atrasada.
     */
    void registrarFallo(String idUsuario, int limite, Supplier<Instant> reloj, Duration pausa);

    /** Devuelve false, sin limpiar nada, si otra instancia acaba de bloquear la cuenta. */
    boolean limpiarFallos(String idUsuario, Supplier<Instant> reloj, Duration pausa);

    /** Devuelve false si el gimnasio ya tiene usuarios. */
    boolean crearPrimero(String idNegocio, Usuario nuevo, String hash, String hashRecuperacion, Movimiento movimiento);

    /** Devuelve false si el nombre de acceso ya está ocupado. */
    boolean crear(String idNegocio, Usuario nuevo, String hash, Movimiento movimiento);

    /**
     * Devuelve false si la cuenta cambió desde que se leyó, o si se retira a un administrador y no quedaría
     * otro activo con código de recuperación.
     */
    boolean actualizar(String idNegocio, Usuario leido, String nombre, Rol rol, boolean activo, Movimiento movimiento);

    /**
     * Cambia la contraseña y el código, y quita el bloqueo; lo que llegue en null se conserva.
     * Devuelve false si la cuenta cambió desde que se leyó.
     */
    boolean cambiarContrasena(String idNegocio, Usuario leido, String hash, String hashRecuperacion,
                           Movimiento movimiento);
}
