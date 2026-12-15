package mx.gestiongym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import mx.gestiongym.Composicion;
import mx.gestiongym.dominio.AccesoDenegadoException;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.ValidacionException;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PerfilGimnasioTest {
    private static final String CLAVE = "gimnasio-2026";
    private static final String LOGO =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aQkoAAAAASUVORK5CYII=";

    @TempDir Path carpeta;

    @Test
    void guardaUnaConfiguracionYRegistraLosCambiosDelAdministrador() throws Exception {
        var servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym Central", "5512345678", "Calle Uno", null);
        assertThrows(ValidacionException.class, () -> servicios.negocios().crear("Otro gimnasio"));
        var acceso = servicios.accesoDe().apply(negocio);
        var adiel = acceso.crearAdministrador("Adiel", "adiel", CLAVE, CLAVE).autenticado();
        var admin = servicios.sesionDe().apply(negocio, adiel);
        var perfil = admin.perfilGimnasio();
        admin.usuarios().crear(new DatosUsuario("Pedro", "pedro", Rol.EMPLEADO), CLAVE, CLAVE);
        var recepcion = servicios.sesionDe().apply(negocio, acceso.entrar("pedro", CLAVE)).perfilGimnasio();

        assertThrows(AccesoDenegadoException.class, () -> recepcion.actualizar(1, "Intruso", "", "", null, CLAVE));
        assertThrows(ValidacionException.class, () -> perfil.actualizar(1, "Nuevo", "", "", LOGO, "incorrecta"));
        assertEquals(negocio, perfil.actual());
        int eventosPrevios = admin.bitacora().recientes().size();

        Instant antes = Instant.now();
        var actualizado = perfil.actualizar(1, "Gym Adiel", "5512345678", "Calle Uno", LOGO, CLAVE);
        assertEquals(2, actualizado.versionPerfil());
        assertThrows(ValidacionException.class, () -> perfil.actualizar(1, "Otra ventana", "", "", null, CLAVE));
        assertEquals(actualizado, perfil.actualizar(2, "Gym Adiel", "5512345678", "Calle Uno", LOGO, CLAVE));
        assertEquals(actualizado, Composicion.abrir(carpeta).negocios().actual().orElseThrow());

        var eventos = admin.bitacora().recientes().subList(0, 2);
        assertEquals(eventosPrevios + 2, admin.bitacora().recientes().size());
        assertEquals(List.of("Logo del gimnasio cambiado", "Nombre del gimnasio cambiado"),
                eventos.stream().map(Evento::accion).sorted().toList());
        assertTrue(eventos.stream().allMatch(e -> e.usuario().equals("Adiel") && !e.fecha().isBefore(antes)));
        assertTrue(eventos.stream().anyMatch(e -> e.detalle().equals("«Gym Central» → «Gym Adiel»")));
    }

    @Test
    void revierteElPerfilSiFallaLaBitacora() throws Exception {
        var servicios = Composicion.abrir(carpeta);
        var negocio = servicios.negocios().crear("Gym");
        var admin = servicios.accesoDe().apply(negocio)
                .crearAdministrador("Adiel", "adiel", CLAVE, CLAVE).autenticado();
        var sesion = servicios.sesionDe().apply(negocio, admin);
        try (var c = new BaseDatos(carpeta).conectar(); var s = c.createStatement()) {
            s.execute("""
                    CREATE TRIGGER fallo_logo BEFORE INSERT ON auditoria
                    WHEN NEW.accion = 'Logo del gimnasio cambiado'
                    BEGIN SELECT RAISE(ABORT, 'fallo de prueba'); END
                    """);
        }

        assertThrows(DatosException.class, () -> sesion.perfilGimnasio().actualizar(1, "Nuevo", "", "", LOGO, CLAVE));
        assertEquals(negocio, servicios.negocios().actual().orElseThrow());
        assertEquals(1, sesion.bitacora().recientes().size());
    }
}
