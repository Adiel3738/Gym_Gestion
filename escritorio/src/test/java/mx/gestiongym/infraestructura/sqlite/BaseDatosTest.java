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
        assertEquals("14", base.actualizar());
        try (Connection c = base.conectar(); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO negocios (id_negocio, nombre, telefono, creado_utc) VALUES ('n1', 'Gym Prueba', NULL, '2026-12-14T00:00:00Z')");
        }
        BaseDatos reabierta = new BaseDatos(carpeta);
        assertEquals("14", reabierta.actualizar());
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

    @Test
    void respaldaAntesDeActualizarUnaBaseAnterior() throws Exception {
        BaseDatos base = new BaseDatos(carpeta);
        var anterior = new org.sqlite.SQLiteDataSource();
        anterior.setUrl("jdbc:sqlite:" + carpeta.resolve("gimnasio.db"));
        org.flywaydb.core.Flyway.configure().dataSource(anterior).target("2").load().migrate();
        try (Connection c = base.conectar(); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO negocios (id_negocio, nombre, creado_utc) VALUES ('n1', 'Gym', 'x')");
        }
        assertEquals("14", base.actualizar());
        base.actualizar(); // Sin cambios pendientes no debe crear otro respaldo.

        try (var copias = java.nio.file.Files.list(carpeta.resolve("respaldos"))) {
            var lista = copias.toList();
            assertEquals(1, lista.size());
            var copia = new org.sqlite.SQLiteDataSource();
            copia.setUrl("jdbc:sqlite:" + lista.getFirst());
            try (Connection c = copia.getConnection(); Statement s = c.createStatement();
                 var r = s.executeQuery("SELECT (SELECT nombre FROM negocios), MAX(version) FROM flyway_schema_history")) {
                assertTrue(r.next());
                assertEquals("Gym", r.getString(1));
                assertEquals("2", r.getString(2));
            }
        }
    }

    @Test
    void unaBaseNuevaNoGeneraRespaldo() throws Exception {
        new BaseDatos(carpeta).actualizar();
        assertFalse(java.nio.file.Files.exists(carpeta.resolve("respaldos")));
    }
}
