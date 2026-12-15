package mx.gestiongym.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** Crea la base local, la actualiza y entrega conexiones. */
public final class BaseDatos {

    private final Path archivo;
    private final SQLiteDataSource origen;

    public BaseDatos(Path carpeta) throws IOException {
        Files.createDirectories(carpeta);
        archivo = carpeta.resolve("gimnasio.db").toAbsolutePath();
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setJournalMode(SQLiteConfig.JournalMode.WAL);
        config.setSynchronous(SQLiteConfig.SynchronousMode.FULL);
        config.setBusyTimeout(5000);
        origen = new SQLiteDataSource(config);
        origen.setUrl("jdbc:sqlite:" + archivo);
    }

    /** Carpeta de datos: la de desarrollo si se indicó, o la del equipo. */
    public static Path carpetaPredeterminada() {
        String indicada = System.getProperty("gestiongym.datos");
        if (indicada != null && !indicada.isBlank()) {
            return Path.of(indicada);
        }
        return Path.of(System.getenv().getOrDefault("ProgramData", "C:\\ProgramData"), "GestionGym", "datos");
    }

    /** Aplica las migraciones pendientes y devuelve la versión del esquema. */
    public String actualizar() {
        Flyway flyway = Flyway.configure().dataSource(origen).locations("classpath:db/migration").load();
        flyway.migrate();
        return flyway.info().current().getVersion().toString();
    }

    public Connection conectar() throws SQLException {
        return origen.getConnection();
    }

    public Path archivo() {
        return archivo;
    }
}
