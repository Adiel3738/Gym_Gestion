package mx.gestiongym.infraestructura.sqlite;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import mx.gestiongym.aplicacion.DatosException;
import org.flywaydb.core.Flyway;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** Crea la base local, la actualiza y entrega conexiones. */
public final class BaseDatos {

    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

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
        // Cada transacción espera su turno de escritura al empezar, no a la mitad.
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        origen = new SQLiteDataSource(config);
        origen.setUrl("jdbc:sqlite:" + archivo);
    }

    /** Aplica las migraciones pendientes, con un respaldo previo, y devuelve la versión del esquema. */
    public String actualizar() throws IOException, SQLException {
        Flyway flyway = Flyway.configure().dataSource(origen).locations("classpath:db/migration").load();
        var estado = flyway.info();
        if (estado.current() != null && estado.pending().length > 0) {
            respaldar("antes-de-actualizar-v" + estado.current().getVersion());
        }
        flyway.migrate();
        return flyway.info().current().getVersion().toString();
    }

    /** Copia completa y consistente, aunque la base esté en uso. Falla si la copia no es válida. */
    Path respaldar(String motivo) throws IOException, SQLException {
        Path carpeta = Files.createDirectories(archivo.resolveSibling("respaldos"));
        Path copia = carpeta.resolve("gimnasio-" + motivo + "-" + LocalDateTime.now().format(MARCA) + ".db");
        try (var c = conectar(); var s = c.prepareStatement("VACUUM INTO ?")) {
            s.setString(1, copia.toString());
            s.execute();
        }
        SQLiteDataSource respaldo = new SQLiteDataSource();
        respaldo.setUrl("jdbc:sqlite:" + copia);
        try (var c = respaldo.getConnection(); var s = c.createStatement();
             var r = s.executeQuery("PRAGMA integrity_check")) {
            if (!r.next() || !"ok".equals(r.getString(1))) {
                throw new SQLException("El respaldo no pasó la revisión de integridad");
            }
        }
        return copia;
    }

    public Connection conectar() throws SQLException {
        return origen.getConnection();
    }

    @FunctionalInterface
    interface Operacion<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }

    /** Todo lo que haga la operación se guarda junto, o no se guarda nada. */
    <T> T enTransaccion(Operacion<T> operacion) {
        try (Connection c = conectar()) {
            c.setAutoCommit(false);
            try {
                T resultado = operacion.ejecutar(c);
                c.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException(e);
        }
    }
}
