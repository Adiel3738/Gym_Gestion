package mx.gestiongym.infraestructura.sqlite;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import mx.gestiongym.aplicacion.DatosException;
import mx.gestiongym.dominio.ValidacionException;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationState;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteDataSource;

/** Crea la base local, la actualiza y entrega conexiones. */
public final class BaseDatos {

    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private static final String DIARIA = "gimnasio-diario-";

    private final Path archivo;
    private final SQLiteDataSource origen;

    public BaseDatos(Path carpeta) throws IOException {
        Files.createDirectories(carpeta);
        archivo = carpeta.resolve("gimnasio.db").toAbsolutePath();
        origen = origen(archivo, SQLiteConfig.JournalMode.WAL);
    }

    private static SQLiteDataSource origen(Path archivo, SQLiteConfig.JournalMode diario) {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setJournalMode(diario);
        config.setSynchronous(SQLiteConfig.SynchronousMode.FULL);
        config.setBusyTimeout(5000);
        // Cada transacción espera su turno de escritura al empezar, no a la mitad.
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        SQLiteDataSource origen = new SQLiteDataSource(config);
        origen.setUrl("jdbc:sqlite:" + archivo);
        return origen;
    }

    /** Aplica las migraciones pendientes, con un respaldo previo, y devuelve la versión del esquema. */
    public String actualizar() throws IOException, SQLException {
        Flyway flyway = flyway(origen);
        var estado = flyway.info();
        if (estado.current() != null && estado.pending().length > 0) {
            respaldar("antes-de-actualizar-v" + estado.current().getVersion());
        }
        flyway.migrate();
        return flyway.info().current().getVersion().toString();
    }

    private static Flyway flyway(SQLiteDataSource origen) {
        return Flyway.configure().dataSource(origen).locations("classpath:db/migration").load();
    }

    /** Copia completa y consistente, aunque la base esté en uso. Falla si la copia no es válida. */
    Path respaldar(String motivo) throws IOException, SQLException {
        Path carpeta = Files.createDirectories(archivo.resolveSibling("respaldos"));
        Path copia = carpeta.resolve("gimnasio-" + motivo + "-" + LocalDateTime.now().format(MARCA) + ".db");
        copiarA(copia);
        return copia;
    }

    /** Renueva la copia del día. La anterior solo se reemplaza cuando la nueva ya pasó la revisión. */
    void respaldarDia(LocalDate dia, int conservar) throws IOException, SQLException {
        Path carpeta = Files.createDirectories(archivo.resolveSibling("respaldos"));
        Path nueva = carpeta.resolve("nueva-" + UUID.randomUUID() + ".tmp");
        try {
            copiarA(nueva);
            Files.move(nueva, carpeta.resolve(DIARIA + dia + ".db"), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(nueva);
        }
        conservarRecientes(carpeta, conservar);
    }

    /** Lleva la copia de ese día a una carpeta de fuera, con la misma precaución al reemplazar. */
    void copiarFuera(Path destino, LocalDate dia, int conservar) throws IOException {
        Path copia = archivo.resolveSibling("respaldos").resolve(DIARIA + dia + ".db");
        if (!Files.isDirectory(destino.getParent())) {
            throw new NoSuchFileException(destino.getParent().toString()); // No se crea: quizá falta conectar la USB.
        }
        Files.createDirectories(destino);
        Path nueva = destino.resolve("nueva-" + UUID.randomUUID() + ".tmp");
        try {
            Files.copy(copia, nueva);
            if (Files.mismatch(copia, nueva) != -1) {
                throw new IOException("La copia externa quedó distinta a la original");
            }
            Files.move(nueva, destino.resolve(DIARIA + dia + ".db"), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(nueva);
        }
        conservarRecientes(destino, conservar);
    }

    private static void conservarRecientes(Path carpeta, int conservar) throws IOException {
        var copias = copiasDiarias(carpeta);
        for (Path sobrante : copias.subList(0, Math.max(0, copias.size() - conservar))) {
            Files.deleteIfExists(sobrante);
        }
    }

    Optional<Instant> ultimaCopiaDiaria() throws IOException {
        var copias = copiasDiarias(archivo.resolveSibling("respaldos"));
        return copias.isEmpty() ? Optional.empty()
                : Optional.of(Files.getLastModifiedTime(copias.getLast()).toInstant());
    }

    /** De la más antigua a la más reciente, según la fecha de su nombre. */
    private static List<Path> copiasDiarias(Path carpeta) throws IOException {
        return archivos(carpeta, DIARIA + "\\d{4}-\\d\\d-\\d\\d\\.db");
    }

    private static List<Path> archivos(Path carpeta, String nombre) throws IOException {
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        try (var archivos = Files.list(carpeta)) {
            return archivos.filter(a -> a.getFileName().toString().matches(nombre)).sorted().toList();
        }
    }

    /** Las diarias y las que se hacen antes de actualizar, importar o restaurar. */
    List<Path> copias() throws IOException {
        return archivos(archivo.resolveSibling("respaldos"), "gimnasio-.+\\.db");
    }

    /** Si la ruta queda dentro de la carpeta de datos del programa. */
    boolean contiene(Path ruta) {
        return ruta.toAbsolutePath().normalize().startsWith(archivo.getParent().normalize());
    }

    @FunctionalInterface
    interface Uso<T> {
        T con(Connection respaldo) throws IOException, SQLException;
    }

    /** Abre un respaldo, ya revisado y puesto al día, sobre una copia temporal: el archivo elegido no se toca. */
    <T> T abrirRespaldo(Path respaldo, Uso<T> uso) throws IOException, SQLException {
        return conCopiaDe(respaldo, temporal -> {
            try (Connection c = temporal.getConnection()) {
                return uso.con(c);
            }
        });
    }

    /**
     * Sustituye los datos por los del respaldo, con los ajustes indicados. SQLite lo hace en una sola transacción: si se
     * interrumpe, todo queda como estaba.
     */
    void restaurar(Path respaldo, Uso<Void> ajustes) throws IOException, SQLException {
        conCopiaDe(respaldo, temporal -> {
            respaldar("antes-de-restaurar");
            try (Connection c = temporal.getConnection()) {
                c.setAutoCommit(false);
                ajustes.con(c);
                c.commit();
            }
            try (Connection c = conectar()) {
                String ruta = temporal.getUrl().substring("jdbc:sqlite:".length());
                int resultado = c.unwrap(SQLiteConnection.class).getDatabase().restore("main", ruta, null, 100, 100, -1);
                if (resultado != 0) {
                    throw new SQLException("SQLite no pudo restaurar el respaldo: " + resultado);
                }
            }
            return null;
        });
    }

    @FunctionalInterface
    private interface Trabajo<T> {
        T con(SQLiteDataSource temporal) throws IOException, SQLException;
    }

    private <T> T conCopiaDe(Path respaldo, Trabajo<T> trabajo) throws IOException, SQLException {
        if (!Files.isRegularFile(respaldo)) {
            throw new ValidacionException("No se encontró ese archivo.");
        }
        if (Files.isSameFile(respaldo, archivo)) {
            throw new ValidacionException("Ese archivo es el que el programa está usando. Elige un respaldo.");
        }
        Path temporal = archivo.resolveSibling("restaurando-" + UUID.randomUUID() + ".db");
        try {
            Files.copy(respaldo, temporal);
            // Si es la base de un disco rescatado, sus últimos cambios pueden seguir en este otro archivo.
            Path pendientes = respaldo.resolveSibling(respaldo.getFileName() + "-wal");
            if (Files.exists(pendientes)) {
                Files.copy(pendientes, junto(temporal, "-wal"));
            }
            SQLiteDataSource copia = origen(temporal, SQLiteConfig.JournalMode.DELETE);
            comprobar(copia);
            Flyway flyway = flyway(copia);
            if (Stream.of(flyway.info().all()).anyMatch(v -> v.getState() == MigrationState.FUTURE_SUCCESS)) {
                throw new ValidacionException("Ese respaldo es de una versión más nueva del programa. "
                        + "Instala primero la actualización.");
            }
            flyway.migrate();
            return trabajo.con(copia);
        } finally {
            for (String parte : List.of("", "-wal", "-shm", "-journal")) {
                Files.deleteIfExists(junto(temporal, parte));
            }
        }
    }

    private static Path junto(Path ruta, String sufijo) {
        return ruta.resolveSibling(ruta.getFileName() + sufijo);
    }

    private static void comprobar(SQLiteDataSource copia) {
        try (var c = copia.getConnection(); var s = c.createStatement()) {
            try (var r = s.executeQuery("PRAGMA integrity_check")) {
                if (!r.next() || !"ok".equals(r.getString(1))) {
                    throw new ValidacionException("Ese respaldo está dañado. Elige otro.");
                }
            }
            try (var r = s.executeQuery("SELECT (SELECT COUNT(*) FROM flyway_schema_history), COUNT(*) FROM negocios")) {
                if (!r.next() || r.getInt(2) != 1) {
                    throw new ValidacionException("Ese respaldo todavía no tiene un gimnasio configurado.");
                }
            }
        } catch (SQLException e) {
            throw new ValidacionException("Ese archivo no es un respaldo del programa, o está dañado.");
        }
    }

    private void copiarA(Path copia) throws SQLException {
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
