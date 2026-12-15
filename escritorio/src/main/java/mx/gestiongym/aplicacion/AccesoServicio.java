package mx.gestiongym.aplicacion;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Entrada al sistema y recuperación de la cuenta del administrador. */
public class AccesoServicio {

    static final int INTENTOS = 5;
    static final Duration PAUSA = Duration.ofMinutes(1);
    // Sin 0, 1, I ni O, para que el código se pueda copiar a mano sin confusiones.
    private static final String LETRAS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final UsuarioRepositorio usuarios;
    private final Cifrador cifrador;
    private final Clock reloj;
    private final String idNegocio;
    private final SecureRandom azar = new SecureRandom();
    private String hashSenuelo;

    public AccesoServicio(UsuarioRepositorio usuarios, Cifrador cifrador, Clock reloj, String idNegocio) {
        this.usuarios = usuarios;
        this.cifrador = cifrador;
        this.reloj = reloj;
        this.idNegocio = idNegocio;
    }

    public boolean faltaAdministrador() {
        return !usuarios.hayUsuarios(idNegocio);
    }

    public PrimerAcceso crearAdministrador(String nombre, String acceso, String contrasena, String repetida) {
        DatosUsuario datos = new DatosUsuario(nombre, acceso, Rol.ADMINISTRADOR);
        validarNueva(contrasena, repetida, datos.acceso());
        Usuario nuevo = new Usuario(UUID.randomUUID().toString(), datos.nombre(), datos.acceso(), datos.rol(), true, 1);
        String codigo = nuevoCodigo();
        if (!usuarios.crearPrimero(idNegocio, nuevo, cifrador.cifrar(contrasena), cifrador.cifrar(normalizar(codigo)),
                new Movimiento(nuevo.id(), "Administrador creado", nuevo.nombre()))) {
            throw new ValidacionException("El gimnasio ya tiene un administrador. Vuelve a abrir el programa.");
        }
        return new PrimerAcceso(nuevo, codigo);
    }

    public Usuario entrar(String acceso, String contrasena) {
        return comprobar(acceso, contrasena, false, "Usuario o contraseña incorrectos.");
    }

    /** Cambia la contraseña con el código de recuperación y entrega uno nuevo. */
    public PrimerAcceso recuperar(String acceso, String codigo, String contrasena, String repetida) {
        validarNueva(contrasena, repetida, DatosUsuario.normalizarAcceso(acceso));
        Usuario usuario = comprobar(acceso, normalizar(codigo), true, "Usuario o código incorrectos.");
        String nuevoCodigo = nuevoCodigo();
        usuarios.cambiarContrasena(idNegocio, usuario.id(), cifrador.cifrar(contrasena),
                cifrador.cifrar(normalizar(nuevoCodigo)),
                new Movimiento(usuario.id(), "Contraseña recuperada", usuario.nombre()));
        return new PrimerAcceso(usuario, nuevoCodigo);
    }

    public void cambiarPropia(Usuario usuario, String actual, String contrasena, String repetida) {
        validarNueva(contrasena, repetida, usuario.acceso());
        comprobar(usuario.acceso(), actual, false, "La contraseña actual no es correcta.");
        usuarios.cambiarContrasena(idNegocio, usuario.id(), cifrador.cifrar(contrasena), null,
                new Movimiento(usuario.id(), "Contraseña cambiada", usuario.nombre()));
    }

    private Usuario comprobar(String acceso, String secreto, boolean conCodigo, String mensaje) {
        Credencial c = usuarios.credencial(idNegocio, DatosUsuario.normalizarAcceso(acceso)).orElse(null);
        Instant ahora = reloj.instant();
        // Una hora muy lejana significa que se atrasó el reloj de Windows; no debe bloquear para siempre.
        if (c != null && c.bloqueadoHasta() != null && ahora.isBefore(c.bloqueadoHasta())
                && !c.bloqueadoHasta().isAfter(ahora.plus(PAUSA))) {
            throw new ValidacionException("Demasiados intentos. Espera un minuto y vuelve a intentarlo.");
        }
        String hash = c == null ? null : conCodigo ? c.hashRecuperacion() : c.hashContrasena();
        // Se hace el mismo trabajo aunque la cuenta no exista, para no revelar cuáles existen.
        boolean coincide = cifrador.coincide(secreto == null ? "" : secreto, hash == null ? senuelo() : hash);
        if (hash == null || !coincide || !c.usuario().activo()) {
            if (c != null && !coincide) {
                usuarios.registrarFallo(c.usuario().id(), INTENTOS, ahora.plus(PAUSA));
            }
            throw new ValidacionException(mensaje);
        }
        usuarios.limpiarFallos(c.usuario().id());
        return c.usuario();
    }

    static void validarNueva(String contrasena, String repetida, String acceso) {
        DatosUsuario.validarContrasena(contrasena, acceso);
        if (!contrasena.equals(repetida)) {
            throw new ValidacionException("Las contraseñas no coinciden.");
        }
    }

    private synchronized String senuelo() {
        if (hashSenuelo == null) {
            hashSenuelo = cifrador.cifrar(nuevoCodigo());
        }
        return hashSenuelo;
    }

    private String nuevoCodigo() {
        StringBuilder codigo = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            codigo.append(i > 0 && i % 5 == 0 ? "-" : "").append(LETRAS.charAt(azar.nextInt(LETRAS.length())));
        }
        return codigo.toString();
    }

    private static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }
}
