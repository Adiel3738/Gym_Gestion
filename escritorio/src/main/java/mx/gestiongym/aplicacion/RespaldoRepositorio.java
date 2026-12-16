package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.gestiongym.dominio.Negocio;

public interface RespaldoRepositorio {

    /** Aumenta con cada registro nuevo o cambiado. */
    long ultimoCambio();

    /** Crea o renueva la copia de ese día y conserva las más recientes. */
    void copiar(LocalDate dia, int conservar);

    Optional<Instant> ultimaCopia();

    Optional<CopiaExterna> copiaExterna(String idNegocio);

    /** Con null deja de usarse. Falla si no se puede escribir en la carpeta. */
    void guardarCarpeta(String idNegocio, Path carpeta, Movimiento movimiento);

    /** Lleva a la carpeta externa la copia de ese día, que ya debe existir. */
    void copiarFuera(Negocio negocio, Path carpeta, LocalDate dia, int conservar, Instant ahora);

    /** Las que hay en este equipo, de la más reciente a la más antigua. */
    List<CopiaLocal> copias();

    /** Comprueba que el archivo sea un respaldo válido y dice qué tiene. No lo modifica. */
    ContenidoRespaldo revisar(Path respaldo);

    /**
     * Sustituye todos los datos por los del respaldo, después de guardar una copia de los actuales. La carpeta externa
     * y la conexión web de este equipo se conservan. El movimiento es null si nadie ha entrado todavía.
     */
    void restaurar(Path respaldo, Movimiento movimiento);

    Optional<ConexionWeb> conexion(String idNegocio);

    void guardarConexion(String idNegocio, ConexionWeb conexion, Movimiento movimiento);

    Optional<Instant> ultimaSubida(String idNegocio);

    long porSubir(String idNegocio);

    /** Los eventos más antiguos sin subir; vacío si no queda ninguno. */
    Optional<LoteWeb> siguienteLote(String idNegocio, ConexionWeb conexion, int limite);

    /** Quita de la cola lo recibido si la conexión sigue siendo la misma. */
    boolean confirmar(LoteWeb lote, ConexionWeb conexion, Instant ahora);
}
