package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.ValidacionException;

/**
 * Trabajo de fondo: renueva la copia local cuando hay cambios, la lleva a la carpeta externa y sube lo pendiente. La copia y la subida usan hilos
 * separados, para que una red lenta no retrase la copia ni la recepción.
 */
public class Respaldos {

    public static final int DIAS = 7;
    static final int LOTE = 500;
    private static final int MINUTOS_WEB = 5;
    /** Una USB o Google Drive no necesitan una copia por cada registro. */
    private static final Duration DESCANSO_EXTERNO = Duration.ofMinutes(30);
    /** Una copia grande se espacia para no ocupar el disco más de una centésima parte del tiempo. */
    private static final int DESCANSO = 100;

    private final NegocioRepositorio negocios;
    private final RespaldoRepositorio datos;
    private final ServidorWeb servidor;
    private final Clock reloj;
    private final ScheduledExecutorService hiloLocal = hilo("copia-local");
    private final ScheduledExecutorService hiloWeb = hilo("subida-web");
    private final Object turnoLocal = new Object();
    private final Object turnoWeb = new Object();
    private long copiado = -1;
    private LocalDate diaCopiado;
    private long esperarHasta = System.nanoTime();
    private long copiadoFuera = -1;
    private CopiaExterna destinoCopiado;
    private long esperarFueraHasta = System.nanoTime();
    private volatile String errorLocal;
    private volatile String errorExterno;
    private volatile String errorWeb;

    public Respaldos(NegocioRepositorio negocios, RespaldoRepositorio datos, ServidorWeb servidor, Clock reloj) {
        this.negocios = negocios;
        this.datos = datos;
        this.servidor = servidor;
        this.reloj = reloj;
    }

    private static ScheduledExecutorService hilo(String nombre) {
        return Executors.newSingleThreadScheduledExecutor(r -> {
            Thread hilo = new Thread(r, nombre);
            hilo.setDaemon(true);
            return hilo;
        });
    }

    public void iniciar() {
        hiloLocal.scheduleWithFixedDelay(() -> copiarSiHaceFalta(false), 1, 1, TimeUnit.MINUTES);
        hiloWeb.scheduleWithFixedDelay(this::subir, 0, MINUTOS_WEB, TimeUnit.MINUTES);
    }

    /** Antes de salir deja la copia al día. Lo que falte por subir sigue en la cola para la próxima vez. */
    public void cerrar() {
        hiloWeb.shutdownNow();
        hiloLocal.shutdown();
        copiarSiHaceFalta(true);
        try {
            hiloWeb.awaitTermination(3, TimeUnit.SECONDS); // Ya interrumpido, solo falta que suelte la base.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void copiarPronto() {
        pedir(hiloLocal, () -> {
            synchronized (turnoLocal) {
                olvidarCopiado();
                copiarSiHaceFalta(true);
            }
        });
    }

    void subirPronto() {
        pedir(hiloWeb, this::subir);
    }

    private static void pedir(ScheduledExecutorService hilo, Runnable trabajo) {
        try {
            hilo.execute(trabajo);
        } catch (RejectedExecutionException e) {
            // El programa se está cerrando, y al cerrar también se hace la copia.
        }
    }

    private void olvidarCopiado() {
        copiado = -1;
        copiadoFuera = -1;
    }

    void copiarSiHaceFalta(boolean sinEsperar) {
        synchronized (turnoLocal) {
            copiarAqui(sinEsperar);
            copiarFuera(sinEsperar);
        }
    }

    private void copiarAqui(boolean sinEsperar) {
        try {
            long cambio = datos.ultimoCambio();
            LocalDate hoy = LocalDate.now(reloj);
            if (cambio == copiado && hoy.equals(diaCopiado) || !sinEsperar && System.nanoTime() - esperarHasta < 0) {
                return;
            }
            long inicio = System.nanoTime();
            datos.copiar(hoy, DIAS);
            long fin = System.nanoTime();
            esperarHasta = fin + (fin - inicio) * DESCANSO;
            copiado = cambio;
            diaCopiado = hoy;
            errorLocal = null;
        } catch (RuntimeException e) {
            errorLocal = "No se pudo crear la copia. Revisa que haya espacio en el disco.";
            registrar("No se pudo crear la copia local", e);
        }
    }

    /** Si la USB no está conectada se vuelve a intentar cada minuto, sin avisar enseguida. */
    private void copiarFuera(boolean sinEsperar) {
        try {
            Negocio negocio = negocios.buscar().orElse(null);
            CopiaExterna externa = negocio == null ? null : datos.copiaExterna(negocio.id()).orElse(null);
            if (externa == null) {
                errorExterno = null;
                return;
            }
            boolean mismaCarpeta = destinoCopiado != null && destinoCopiado.carpeta().equals(externa.carpeta());
            if (diaCopiado == null || mismaCarpeta && errorExterno == null
                    && (copiado == copiadoFuera || !sinEsperar && System.nanoTime() - esperarFueraHasta < 0)) {
                return;
            }
            datos.copiarFuera(negocio, externa.carpeta(), diaCopiado, DIAS, reloj.instant());
            copiadoFuera = copiado;
            destinoCopiado = externa;
            esperarFueraHasta = System.nanoTime() + DESCANSO_EXTERNO.toNanos();
            errorExterno = null;
        } catch (RuntimeException e) {
            if (errorExterno == null) {
                registrar("No se pudo guardar la copia externa", e);
            }
            errorExterno = "No se pudo guardar en esa carpeta. Revisa que la USB o la nube esté conectada y con espacio.";
        }
    }

    void restaurar(Path respaldo, Movimiento movimiento) {
        synchronized (turnoLocal) {
            datos.restaurar(respaldo, movimiento);
            olvidarCopiado();
        }
        copiarPronto();
        subirPronto();
    }

    /** Para una computadora nueva: solo se permite mientras no haya un gimnasio configurado. */
    public void restaurarInicial(Path respaldo) {
        if (negocios.buscar().isPresent()) {
            throw new ValidacionException("El gimnasio ya está configurado. Restaura el respaldo desde Configuración.");
        }
        restaurar(respaldo, null);
    }

    void subir() {
        synchronized (turnoWeb) {
            try {
                Negocio negocio = negocios.buscar().orElse(null);
                ConexionWeb conexion = negocio == null ? null : datos.conexion(negocio.id()).orElse(null);
                if (conexion == null) {
                    return;
                }
                boolean enviado = false;
                for (var lote = datos.siguienteLote(negocio.id(), conexion, LOTE); lote.isPresent();
                        lote = datos.siguienteLote(negocio.id(), conexion, LOTE)) {
                    servidor.enviar(conexion, lote.get());
                    if (!datos.confirmar(lote.get(), conexion, reloj.instant())) {
                        return;
                    }
                    enviado = true;
                }
                if (!enviado && datos.conexion(negocio.id()).filter(conexion::equals).isPresent()) {
                    // Sin pendientes también se comprueba que el servidor responda.
                    var vacio = new LoteWeb(negocio.id(), 0, "{\"eventos\":[]}");
                    servidor.enviar(conexion, vacio);
                    if (!datos.confirmar(vacio, conexion, reloj.instant())) {
                        return;
                    }
                }
                errorWeb = null;
            } catch (ServidorWebException e) {
                if (errorWeb == null) { // Una falla larga se anota una vez, no cada cinco minutos.
                    registrar("No se pudo subir a la web", e);
                }
                errorWeb = e.getMessage();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); // El programa se está cerrando.
            } catch (RuntimeException e) {
                errorWeb = "No se pudieron leer los registros pendientes.";
                registrar("Error al preparar la subida", e);
            }
        }
    }

    EstadoRespaldo estado(String idNegocio) {
        var conexion = datos.conexion(idNegocio);
        return new EstadoRespaldo(datos.ultimaCopia().orElse(null), errorLocal,
                datos.copiaExterna(idNegocio).orElse(null), errorExterno,
                conexion.map(ConexionWeb::direccion).orElse(null), datos.porSubir(idNegocio),
                datos.ultimaSubida(idNegocio).orElse(null), conexion.isPresent() ? errorWeb : null);
    }

    Instant ahora() {
        return reloj.instant();
    }

    private static void registrar(String mensaje, Exception e) {
        System.getLogger("gestiongym").log(System.Logger.Level.WARNING, mensaje, e);
    }
}
