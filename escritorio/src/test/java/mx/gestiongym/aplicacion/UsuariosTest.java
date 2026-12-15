package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;
import mx.gestiongym.infraestructura.seguridad.CifradorArgon2;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.UsuarioRepositorioSqlite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

class UsuariosTest {

    private static final String CLAVE = "gimnasio-2026";

    /** Reloj que la prueba adelanta o atrasa. */
    private static class RelojMovil extends Clock {
        private volatile Instant ahora = Instant.parse("2026-12-14T15:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    @TempDir Path carpeta;
    private final RelojMovil reloj = new RelojMovil();
    private Servicios servicios;
    private Negocio negocio;
    private AccesoServicio acceso;
    private PrimerAcceso inicial;
    private Usuario laura;
    private Servicios.DeSesion admin;

    @BeforeEach
    void preparar() throws Exception {
        servicios = Composicion.abrir(carpeta);
        negocio = servicios.negocios().crear("Gym");
        acceso = accesoCon(new CifradorArgon2());
        inicial = acceso.crearAdministrador("Laura", "Laura", CLAVE, CLAVE);
        laura = inicial.autenticado().usuario();
        admin = sesion(inicial.autenticado());
    }

    private Servicios.DeSesion sesion(Autenticado quien) {
        return servicios.sesionDe().apply(negocio, quien);
    }

    private Servicios.DeSesion sesion(Usuario usuario) {
        return sesion(acceso.entrar(usuario.acceso(), CLAVE));
    }

    private AccesoServicio accesoCon(Cifrador cifrador) {
        return new AccesoServicio(new UsuarioRepositorioSqlite(abrirBase()), cifrador, reloj, negocio.id());
    }

    /** Ejecuta algo una sola vez justo antes de cifrar o comparar, como si otra ventana se adelantara. */
    private static class CifradorInterrumpido extends CifradorArgon2 {
        private Runnable antesDeCifrar;
        private Runnable antesDeComparar;

        @Override public String cifrar(String secreto) {
            Runnable r = antesDeCifrar;
            antesDeCifrar = null;
            if (r != null) {
                r.run();
            }
            return super.cifrar(secreto);
        }

        @Override public boolean coincide(String secreto, String hash) {
            Runnable r = antesDeComparar;
            antesDeComparar = null;
            if (r != null) {
                r.run();
            }
            return super.coincide(secreto, hash);
        }
    }

    private Usuario empleado(String usuario) {
        return admin.usuarios().crear(new DatosUsuario("Pedro", usuario, Rol.EMPLEADO), CLAVE, CLAVE);
    }

    private Usuario leer(Usuario usuario) {
        return admin.usuarios().listar().stream().filter(u -> u.id().equals(usuario.id())).findFirst().orElseThrow();
    }

    private static String rechaza(Executable accion) {
        return assertThrows(ValidacionException.class, accion).getMessage();
    }

    @Test
    void soloSePuedeCrearUnPrimerAdministrador() {
        assertFalse(acceso.faltaAdministrador());
        rechaza(() -> acceso.crearAdministrador("Intruso", "intruso", CLAVE, CLAVE));
        assertEquals(1, admin.usuarios().listar().size());
    }

    @Test
    void entraSinImportarMayusculasDelUsuarioYNoGuardaLaContrasena() throws Exception {
        assertEquals("Laura", acceso.entrar(" LAURA ", CLAVE).usuario().nombre());
        String porClave = rechaza(() -> acceso.entrar("laura", "equivocada"));
        assertEquals(porClave, rechaza(() -> acceso.entrar("no-existe", CLAVE)), "no debe revelar qué cuentas existen");
        try (var archivos = Files.list(carpeta)) {
            for (Path archivo : archivos.filter(Files::isRegularFile).toList()) {
                String bytes = new String(Files.readAllBytes(archivo), java.nio.charset.StandardCharsets.ISO_8859_1);
                assertFalse(bytes.contains(CLAVE));
                assertFalse(bytes.contains(inicial.codigoRecuperacion()));
            }
        }
    }

    @Test
    void bloqueaTrasCincoFallosYSeLibera() {
        for (int i = 0; i < 5; i++) {
            rechaza(() -> acceso.entrar("laura", "equivocada"));
        }
        assertTrue(rechaza(() -> acceso.entrar("laura", CLAVE)).contains("Espera"));
        reloj.ahora = reloj.ahora.plus(Duration.ofSeconds(61));
        assertNotNull(acceso.entrar("laura", CLAVE));
    }

    @Test
    void atrasarElRelojNoDejaLaCuentaBloqueadaParaSiempre() {
        for (int i = 0; i < 5; i++) {
            rechaza(() -> acceso.entrar("laura", "equivocada"));
        }
        reloj.ahora = reloj.ahora.minus(Duration.ofDays(365));
        assertNotNull(acceso.entrar("laura", CLAVE));
    }

    @Test
    void elCodigoDeRecuperacionSirveUnaSolaVez() {
        String codigo = inicial.codigoRecuperacion();
        rechaza(() -> acceso.recuperar("laura", "AAAAA-AAAAA-AAAAA-AAAAA", "nueva-clave-1", "nueva-clave-1"));
        PrimerAcceso nuevo = acceso.recuperar("laura", codigo.toLowerCase().replace("-", " "),
                "nueva-clave-1", "nueva-clave-1");
        assertNotNull(acceso.entrar("laura", "nueva-clave-1"));
        rechaza(() -> acceso.entrar("laura", CLAVE));
        rechaza(() -> acceso.recuperar("laura", codigo, "nueva-clave-2", "nueva-clave-2"));
        assertNotNull(acceso.recuperar("laura", nuevo.codigoRecuperacion(), "nueva-clave-3", "nueva-clave-3"));
    }

    @Test
    void elEmpleadoAtiendeSociosPeroNoHaceTareasDeAdministrador() {
        Usuario pedro = empleado("pedro");
        Servicios.DeSesion s = sesion(pedro);
        Socio socio = s.socios().registrar(new DatosSocio("Ana", null, null, null));
        s.socios().editar(socio, new DatosSocio("Ana López", null, null, null));
        Socio actual = s.socios().buscar("ana", false).getFirst();
        rechaza(() -> s.socios().cambiarEstado(actual, false));
        rechaza(() -> s.usuarios().listar());
        rechaza(() -> s.usuarios().crear(new DatosUsuario("Otro", "otro", Rol.ADMINISTRADOR), CLAVE, CLAVE));
        rechaza(() -> s.usuarios().editar(pedro, "Pedro", Rol.ADMINISTRADOR));
        rechaza(() -> s.usuarios().restablecer(laura, CLAVE, CLAVE));
        rechaza(() -> s.bitacora().recientes());
        assertTrue(s.socios().buscar("ana", false).getFirst().activo());
    }

    @Test
    void quitarPermisosAfectaALaSesionAbierta() {
        Usuario pedro = empleado("pedro");
        Servicios.DeSesion s = sesion(pedro);
        admin.usuarios().cambiarEstado(pedro, false);
        rechaza(() -> s.socios().registrar(new DatosSocio("Ana", null, null, null)));
        rechaza(() -> s.socios().buscar("", false));
        rechaza(() -> acceso.entrar("pedro", CLAVE));
    }

    @Test
    void siempreQuedaUnAdministradorQuePuedeRecuperarSuCuenta() {
        rechaza(() -> admin.usuarios().cambiarEstado(laura, false));
        rechaza(() -> admin.usuarios().editar(laura, "Laura", Rol.EMPLEADO));
        // Aun sin pasar por las reglas de la aplicación, la base lo impide.
        var repositorio = new UsuarioRepositorioSqlite(abrirBase());
        assertFalse(repositorio.actualizar(negocio.id(), laura, "Laura", Rol.EMPLEADO, true,
                new Movimiento(laura.id(), null, "x", "x")));
        admin.usuarios().crear(new DatosUsuario("Sara", "sara", Rol.ADMINISTRADOR), CLAVE, CLAVE);
        Autenticado sara = acceso.entrar("sara", CLAVE);
        rechaza(() -> sesion(sara).usuarios().cambiarEstado(laura, false)); // Sara aún no tiene código.
        rechaza(() -> acceso.generarCodigo(sara, "incorrecta"));
        String codigo = acceso.generarCodigo(sara, CLAVE).codigoRecuperacion();
        sesion(sara).usuarios().cambiarEstado(laura, false);
        assertNotNull(acceso.recuperar("sara", codigo, "nueva-clave-1", "nueva-clave-1"));
        rechaza(() -> admin.usuarios().listar());
    }

    private BaseDatos abrirBase() {
        return assertDoesNotThrow(() -> new BaseDatos(carpeta));
    }

    @Test
    void administraCuentasYContrasenas() {
        Usuario pedro = empleado("pedro");
        rechaza(() -> empleado("PEDRO"));
        rechaza(() -> admin.usuarios().crear(new DatosUsuario("Eva", "eva", Rol.EMPLEADO), "corta", "corta"));
        rechaza(() -> new DatosUsuario("Eva", "con espacio", Rol.EMPLEADO));
        admin.usuarios().restablecer(leer(pedro), "temporal-99", "temporal-99");
        assertNotNull(acceso.entrar("pedro", "temporal-99"));
        Autenticado sesionPedro = acceso.entrar("pedro", "temporal-99");
        rechaza(() -> acceso.cambiarPropia(sesionPedro, "incorrecta", "personal-88", "personal-88"));
        acceso.cambiarPropia(sesionPedro, "temporal-99", "personal-88", "personal-88");
        assertNotNull(acceso.entrar("pedro", "personal-88"));
        assertNotNull(acceso.entrar("laura", CLAVE), "cambiar la propia no toca otras cuentas");
        rechaza(() -> admin.usuarios().editar(pedro, "Dato viejo", Rol.EMPLEADO));
        admin.usuarios().editar(leer(pedro), "Pedro Ruiz", Rol.EMPLEADO);
        assertEquals("Pedro Ruiz", leer(pedro).nombre());
    }

    @Test
    void laBitacoraDiceQuienCambioQueYNoSePuedeAlterar() throws Exception {
        Servicios.DeSesion s = sesion(empleado("pedro"));
        Socio ana = s.socios().registrar(new DatosSocio("Ana", "5511111111", null, null));
        s.socios().editar(ana, new DatosSocio("Ana", "5511111111", null, null)); // Sin cambios no se anota nada.
        s.socios().editar(ana, new DatosSocio("Ana", "5522222222", null, null));
        rechaza(() -> s.socios().editar(ana, new DatosSocio("Otro", null, null, null))); // Un rechazo tampoco.
        List<Evento> eventos = admin.bitacora().recientes();
        assertEquals(List.of("Socio editado", "Socio registrado", "Cuenta creada", "Administrador creado"),
                eventos.stream().map(Evento::accion).toList());
        assertEquals("Pedro", eventos.getFirst().usuario());
        assertEquals("Ana (núm. 1): teléfono «5511111111» → «5522222222»", eventos.getFirst().detalle());
        try (var c = abrirBase().conectar(); var q = c.createStatement()) {
            assertThrows(SQLException.class, () -> q.executeUpdate("DELETE FROM auditoria"));
            assertThrows(SQLException.class, () -> q.executeUpdate("UPDATE auditoria SET accion = 'x'"));
        }
    }

    @Test
    void dosRecuperacionesConElMismoCodigoSoloCompletanUna() {
        var cifrador = new CifradorInterrumpido();
        var lenta = accesoCon(cifrador);
        String codigo = inicial.codigoRecuperacion();
        cifrador.antesDeCifrar = () -> acceso.recuperar("laura", codigo, "la-primera-1", "la-primera-1");
        rechaza(() -> lenta.recuperar("laura", codigo, "la-segunda-2", "la-segunda-2"));
        assertNotNull(acceso.entrar("laura", "la-primera-1"));
        assertEquals(1, admin.bitacora().recientes().stream()
                .filter(e -> e.accion().equals("Contraseña recuperada")).count());
    }

    @Test
    void retirarElPermisoAMediasImpideGuardar() {
        admin.usuarios().crear(new DatosUsuario("Sara", "sara", Rol.ADMINISTRADOR), CLAVE, CLAVE);
        var repositorio = new UsuarioRepositorioSqlite(abrirBase());
        Autenticado quien = acceso.entrar("sara", CLAVE);
        Usuario sara = quien.usuario();
        var cifrador = new CifradorInterrumpido();
        var deSara = new UsuarioServicio(repositorio, cifrador, new Sesion(repositorio, negocio.id(), quien));
        cifrador.antesDeCifrar = () -> admin.usuarios().editar(sara, "Sara", Rol.EMPLEADO);
        assertThrows(AccesoDenegadoException.class,
                () -> deSara.crear(new DatosUsuario("Espía", "espia", Rol.ADMINISTRADOR), CLAVE, CLAVE));
        assertEquals(2, admin.usuarios().listar().size());
        assertEquals("Cuenta editada", admin.bitacora().recientes().getFirst().accion());
    }

    @Test
    void unIntentoSimultaneoNoQuitaElBloqueo() {
        for (String tardia : List.of("equivocada", CLAVE)) {
            for (int i = 0; i < 4; i++) {
                rechaza(() -> acceso.entrar("laura", "equivocada"));
            }
            var cifrador = new CifradorInterrumpido();
            var lento = accesoCon(cifrador);
            cifrador.antesDeComparar = () -> rechaza(() -> acceso.entrar("laura", "equivocada"));
            rechaza(() -> lento.entrar("laura", tardia));
            assertTrue(rechaza(() -> acceso.entrar("laura", CLAVE)).contains("Espera"));
            reloj.ahora = reloj.ahora.plus(Duration.ofSeconds(61));
        }
        assertNotNull(acceso.entrar("laura", CLAVE));
    }

    @Test
    void unIntentoQueEsperoSuTurnoNoQuitaElBloqueoMasReciente() throws Exception {
        for (String tardia : List.of("equivocada", CLAVE)) {
            for (int i = 0; i < 4; i++) {
                rechaza(() -> acceso.entrar("laura", "equivocada"));
            }
            var comparando = new CountDownLatch(1);
            var cifrador = new CifradorInterrumpido();
            cifrador.antesDeComparar = comparando::countDown;
            var lento = accesoCon(cifrador);
            try (var c = abrirBase().conectar(); var q = c.createStatement()) {
                c.setAutoCommit(false);
                q.executeUpdate("UPDATE usuarios SET version = version"); // Toma el turno de escritura.
                var intento = CompletableFuture.supplyAsync(() -> rechaza(() -> lento.entrar("laura", tardia)));
                assertTrue(comparando.await(5, TimeUnit.SECONDS));
                Thread.sleep(700); // Termina de comparar y se queda esperando el turno.
                assertFalse(intento.isDone());
                reloj.ahora = reloj.ahora.plus(Duration.ofSeconds(2));
                q.executeUpdate("UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta_utc = '"
                        + reloj.ahora.plus(Duration.ofMinutes(1)) + "'");
                c.setAutoCommit(true); // Guarda y suelta el turno; commit() abriría otra transacción.
                intento.get(5, TimeUnit.SECONDS);
            }
            assertTrue(rechaza(() -> acceso.entrar("laura", CLAVE)).contains("Espera"));
            reloj.ahora = reloj.ahora.plus(Duration.ofSeconds(61));
        }
        assertNotNull(acceso.entrar("laura", CLAVE));
    }

    @Test
    void unAdministradorSinCodigoPuedeTrabajarYRecibeUnoAlEntrar() throws Exception {
        Usuario pedro = empleado("pedro");
        try (var c = abrirBase().conectar(); var q = c.createStatement()) {
            q.executeUpdate("UPDATE usuarios SET hash_recuperacion = NULL");
        }
        admin.usuarios().editar(pedro, "Pedro Ruiz", Rol.EMPLEADO);
        admin.usuarios().cambiarEstado(leer(pedro), false);
        admin.usuarios().cambiarEstado(leer(pedro), true);
        assertNull(acceso.iniciarSesion("pedro", CLAVE).codigoRecuperacion());
        String codigo = acceso.iniciarSesion("laura", CLAVE).codigoRecuperacion();
        assertNull(acceso.iniciarSesion("laura", CLAVE).codigoRecuperacion(), "solo se entrega una vez");
        assertNotNull(acceso.recuperar("laura", codigo, "nueva-clave-1", "nueva-clave-1"));
    }

    @Test
    void quienDejaDeSerAdministradorNoGeneraCodigosYSuSesionVence() {
        admin.usuarios().crear(new DatosUsuario("Sara", "sara", Rol.ADMINISTRADOR), CLAVE, CLAVE);
        Autenticado quien = acceso.entrar("sara", CLAVE);
        var vigencia = sesion(quien).sesion();
        vigencia.comprobarVigencia();
        admin.usuarios().editar(quien.usuario(), "Sara", Rol.EMPLEADO);
        assertThrows(AccesoDenegadoException.class, vigencia::comprobarVigencia);
        assertThrows(AccesoDenegadoException.class, () -> acceso.generarCodigo(quien, CLAVE));
        assertEquals("Cuenta editada", admin.bitacora().recientes().getFirst().accion());
    }

    @Test
    void siFallaLaBitacoraNoSeGuardaElCambio() throws Exception {
        try (var c = abrirBase().conectar(); var q = c.createStatement()) {
            q.executeUpdate("CREATE TRIGGER falla BEFORE INSERT ON auditoria BEGIN SELECT RAISE(ABORT, 'falla'); END");
        }
        assertThrows(DatosException.class,
                () -> admin.socios().registrar(new DatosSocio("Ana", null, null, null)));
        assertTrue(admin.socios().buscar("", true).isEmpty());
    }
}
