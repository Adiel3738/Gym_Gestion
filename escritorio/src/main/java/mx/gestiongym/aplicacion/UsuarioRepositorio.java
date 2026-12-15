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

    /** Suma un intento fallido y bloquea la cuenta si llega al límite. */
    void registrarFallo(String idUsuario, int limite, Instant bloquearHasta);

    void limpiarFallos(String idUsuario);

    /** Devuelve false si el gimnasio ya tiene usuarios. */
    boolean crearPrimero(String idNegocio, Usuario nuevo, String hash, String hashRecuperacion, Movimiento movimiento);

    /** Devuelve false si el nombre de acceso ya está ocupado. */
    boolean crear(String idNegocio, Usuario nuevo, String hash, Movimiento movimiento);

    /** Devuelve false si la cuenta cambió desde que se leyó o si el gimnasio quedaría sin administrador activo. */
    boolean actualizar(String idNegocio, Usuario leido, String nombre, Rol rol, boolean activo, Movimiento movimiento);

    /** Cambia la contraseña y quita el bloqueo. Si hashRecuperacion es null, conserva el código anterior. */
    void cambiarContrasena(String idNegocio, String idUsuario, String hash, String hashRecuperacion,
                           Movimiento movimiento);
}
