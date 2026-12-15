package mx.gestiongym.infraestructura.sqlite;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BaseDatosTest {

    @TempDir Path carpeta;

    @Test
    void conservaLosDatosAlVolverAAbrir() throws Exception {
        BaseDatos base = new BaseDatos(carpeta);
        assertEquals("2", base.actualizar());
        try (Connection c = base.conectar(); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO negocios (id_negocio, nombre, telefono, creado_utc) VALUES ('n1', 'Gym Prueba', NULL, '2026-12-14T00:00:00Z')");
        }
        BaseDatos reabierta = new BaseDatos(carpeta);
        assertEquals("2", reabierta.actualizar());
        try (Connection c = reabierta.conectar(); Statement s = c.createStatement();
             var r = s.executeQuery("SELECT nombre FROM negocios")) {
            assertTrue(r.next());
            assertEquals("Gym Prueba", r.getString(1));
        }
    }

    @Test
    void rechazaSocioDeUnNegocioInexistente() throws Exception {
        BaseDatos base = new BaseDatos(carpeta);
        base.actualizar();
        try (Connection c = base.conectar(); Statement s = c.createStatement()) {
            SQLException error = assertThrows(SQLException.class, () -> s.executeUpdate(
                "INSERT INTO socios (id_socio, id_negocio, numero, nombre, creado_utc) "
                + "VALUES ('s1', 'no-existe', 1, 'Juan', '2026-12-14T00:00:00Z')"));
            assertTrue(error.getMessage().contains("FOREIGN KEY"));
        }
    }
}
