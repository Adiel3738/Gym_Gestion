package mx.gestiongym.aplicacion;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Entrada al sistema y recuperación de la cuenta del administrador. */
public class AccesoServicio {

    static final int INTENTOS = 5;
    static final Duration PAUSA = Duration.ofMinutes(1);
    // Sin 0, 1, I ni O, para que el código se pueda copiar a mano sin confusiones.
    private static final String LETRAS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private static final String ESPERA = "Demasiados intentos. Espera un minuto y vuelve a intentarlo.";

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
                new Movimiento(nuevo.id(), null, "Administrador creado", nuevo.nombre()))) {
            throw new ValidacionException("El gimnasio ya tiene un administrador. Vuelve a abrir el programa.");
        }
        return new PrimerAcceso(new Autenticado(nuevo), codigo);
    }

    public Autenticado entrar(String acceso, String contrasena) {
        return new Autenticado(comprobar(acceso, contrasena, false, "Usuario o contraseña incorrectos."));
    }

    Usuario confirmarContrasena(Usuario quien, String contrasena) {
        Usuario confirmado = comprobar(quien.acceso(), contrasena, false, "La contraseña no es correcta.");
        if (!confirmado.id().equals(quien.id())) {
            throw new ValidacionException("La cuenta cambió. Vuelve a iniciar sesión.");
        }
        return confirmado;
    }

    /** Como {@link #entrar}, pero entrega un código de recuperación al administrador que aún no tiene. */
    public PrimerAcceso iniciarSesion(String acceso, String contrasena) {
        Autenticado quien = entrar(acceso, contrasena);
        boolean faltaCodigo = quien.usuario().rol() == Rol.ADMINISTRADOR
                && usuarios.credencial(idNegocio, quien.usuario().acceso())
                        .filter(c -> c.hashRecuperacion() == null).isPresent();
        return faltaCodigo ? generarCodigo(quien, contrasena) : new PrimerAcceso(quien, null);
    }

    /** Cambia la contraseña con el código de recuperación y entrega uno nuevo. */
    public PrimerAcceso recuperar(String acceso, String codigo, String contrasena, String repetida) {
        validarNueva(contrasena, repetida, DatosUsuario.normalizarAcceso(acceso));
        Usuario usuario = comprobar(acceso, normalizar(codigo), true, "Usuario o código incorrectos.");
        return renovar(usuario, contrasena, null, "Contraseña recuperada");
    }

    /** Entrega un código nuevo a quien confirme su contraseña; el anterior deja de servir. */
    public PrimerAcceso generarCodigo(Autenticado quien, String contrasena) {
        Usuario usuario = comprobar(quien.usuario().acceso(), contrasena, false, "La contraseña no es correcta.");
        return renovar(usuario, null, Permiso.GESTIONAR_USUARIOS, "Código de recuperación generado");
    }

    private PrimerAcceso renovar(Usuario usuario, String contrasena, Permiso permiso, String accion) {
        String codigo = nuevoCodigo();
        guardar(usuario, contrasena, cifrador.cifrar(normalizar(codigo)), permiso, accion);
        return new PrimerAcceso(new Autenticado(usuario), codigo);
    }

    public void cambiarPropia(Autenticado quien, String actual, String contrasena, String repetida) {
        validarNueva(contrasena, repetida, quien.usuario().acceso());
        Usuario usuario = comprobar(quien.usuario().acceso(), actual, false, "La contraseña actual no es correcta.");
        guardar(usuario, contrasena, null, null, "Contraseña cambiada");
    }

    private void guardar(Usuario leido, String contrasena, String hashCodigo, Permiso permiso, String accion) {
        if (!usuarios.cambiarContrasena(idNegocio, leido, contrasena == null ? null : cifrador.cifrar(contrasena),
                hashCodigo, new Movimiento(leido.id(), permiso, accion, leido.nombre()))) {
            throw new ValidacionException("La cuenta cambió en otra ventana y no se guardó nada. Vuelve a intentarlo.");
        }
    }

    private Usuario comprobar(String acceso, String secreto, boolean conCodigo, String mensaje) {
        Credencial c = usuarios.credencial(idNegocio, DatosUsuario.normalizarAcceso(acceso)).orElse(null);
        Instant ahora = ahora();
        // Una hora muy lejana significa que se atrasó el reloj de Windows; no debe bloquear para siempre.
        if (c != null && c.bloqueadoHasta() != null && ahora.isBefore(c.bloqueadoHasta())
                && !c.bloqueadoHasta().isAfter(ahora.plus(PAUSA))) {
            throw new ValidacionException(ESPERA);
        }
        String hash = c == null ? null : conCodigo ? c.hashRecuperacion() : c.hashContrasena();
        // Se hace el mismo trabajo aunque la cuenta no exista, para no revelar cuáles existen.
        boolean coincide = cifrador.coincide(secreto == null ? "" : secreto, hash == null ? senuelo() : hash);
        if (hash == null || !coincide || !c.usuario().activo()) {
            if (c != null && !coincide) {
                usuarios.registrarFallo(c.usuario().id(), INTENTOS, this::ahora, PAUSA);
            }
            throw new ValidacionException(mensaje);
        }
        if (!usuarios.limpiarFallos(c.usuario().id(), this::ahora, PAUSA)) {
            throw new ValidacionException(ESPERA);
        }
        return c.usuario();
    }

    /** En segundos enteros, para que los textos guardados se puedan comparar en orden. */
    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.SECONDS);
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
