package mx.gestiongym.aplicacion;

import java.util.List;
import java.util.UUID;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Administración de las cuentas del gimnasio. */
public class UsuarioServicio {

    private final UsuarioRepositorio usuarios;
    private final Cifrador cifrador;
    private final Sesion sesion;

    public UsuarioServicio(UsuarioRepositorio usuarios, Cifrador cifrador, Sesion sesion) {
        this.usuarios = usuarios;
        this.cifrador = cifrador;
        this.sesion = sesion;
    }

    public List<Usuario> listar() {
        sesion.exigir(Permiso.GESTIONAR_USUARIOS);
        return usuarios.listar(sesion.idNegocio());
    }

    public Usuario crear(DatosUsuario datos, String contrasena, String repetida) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_USUARIOS);
        AccesoServicio.validarNueva(contrasena, repetida, datos.acceso());
        Usuario nuevo = new Usuario(UUID.randomUUID().toString(), datos.nombre(), datos.acceso(), datos.rol(), true, 1);
        if (!usuarios.crear(sesion.idNegocio(), nuevo, cifrador.cifrar(contrasena),
                new Movimiento(actor.id(), Permiso.GESTIONAR_USUARIOS,
                        "Cuenta creada", nuevo.nombre() + " (" + nuevo.rol() + ")"))) {
            throw new ValidacionException("Ese usuario ya existe. Elige otro.");
        }
        return nuevo;
    }

    public void editar(Usuario leido, String nombre, Rol rol) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_USUARIOS);
        DatosUsuario datos = new DatosUsuario(nombre, leido.acceso(), rol);
        if (actor.id().equals(leido.id()) && rol != actor.rol()) {
            throw new ValidacionException("No puedes cambiar tu propio rol.");
        }
        String detalle = new Cambios().agregar("nombre", leido.nombre(), datos.nombre())
                .agregar("rol", leido.rol(), rol).texto();
        if (!detalle.isEmpty()) {
            guardar(leido, datos.nombre(), rol, leido.activo(),
                    new Movimiento(actor.id(), Permiso.GESTIONAR_USUARIOS,
                        "Cuenta editada", leido.nombre() + ": " + detalle));
        }
    }

    public void cambiarEstado(Usuario leido, boolean activo) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_USUARIOS);
        if (actor.id().equals(leido.id())) {
            throw new ValidacionException("No puedes desactivar tu propia cuenta.");
        }
        guardar(leido, leido.nombre(), leido.rol(), activo, new Movimiento(actor.id(), Permiso.GESTIONAR_USUARIOS,
                        activo ? "Cuenta reactivada" : "Cuenta desactivada", leido.nombre()));
    }

    public void restablecer(Usuario usuario, String contrasena, String repetida) {
        Usuario actor = sesion.exigir(Permiso.GESTIONAR_USUARIOS);
        if (actor.id().equals(usuario.id())) {
            throw new ValidacionException("Para tu propia cuenta usa «Cambiar contraseña» en el menú superior.");
        }
        AccesoServicio.validarNueva(contrasena, repetida, usuario.acceso());
        if (!usuarios.cambiarContrasena(sesion.idNegocio(), usuario, cifrador.cifrar(contrasena), null,
                new Movimiento(actor.id(), Permiso.GESTIONAR_USUARIOS, "Contraseña restablecida", usuario.nombre()))) {
            throw new ValidacionException("La cuenta cambió mientras la editabas. No se guardó nada.");
        }
    }

    private void guardar(Usuario leido, String nombre, Rol rol, boolean activo, Movimiento movimiento) {
        if (!usuarios.actualizar(sesion.idNegocio(), leido, nombre, rol, activo, movimiento)) {
            throw new ValidacionException("No se guardó nada. La cuenta cambió mientras la editabas, o no quedaría "
                    + "otro administrador activo con código de recuperación. Genera el tuyo en el menú superior.");
        }
    }
}
