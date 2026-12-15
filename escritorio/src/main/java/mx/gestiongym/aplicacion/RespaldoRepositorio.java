package mx.gestiongym.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface RespaldoRepositorio {

    /** Aumenta con cada registro nuevo o cambiado. */
    long ultimoCambio();

    /** Crea o renueva la copia de ese día y conserva las más recientes. */
    void copiar(LocalDate dia, int conservar);

    Optional<Instant> ultimaCopia();

    Optional<ConexionWeb> conexion(String idNegocio);

    void guardarConexion(String idNegocio, ConexionWeb conexion, Movimiento movimiento);

    Optional<Instant> ultimaSubida(String idNegocio);

    long porSubir(String idNegocio);

    /** Los eventos más antiguos sin subir; vacío si no queda ninguno. */
    Optional<LoteWeb> siguienteLote(String idNegocio, ConexionWeb conexion, int limite);

    /** Quita de la cola lo recibido si la conexión sigue siendo la misma. */
    boolean confirmar(LoteWeb lote, ConexionWeb conexion, Instant ahora);
}
