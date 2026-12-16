package mx.gestiongym.presentacion;

import java.util.Optional;
import java.util.concurrent.Callable;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.AccesoServicio;
import mx.gestiongym.aplicacion.Autenticado;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.dominio.Negocio;

/** Decide si se muestra la configuración inicial o la pantalla principal. */
public class Navegador {

    private record Arranque(Servicios servicios, Optional<Negocio> negocio) {
    }

    private record Entrada(Negocio negocio, boolean faltaAdministrador) {
    }

    private final Scene escena;
    private Timeline vigilancia;

    public Navegador() {
        escena = new Scene(aviso("Preparando la base de datos..."), 1240, 780);
        escena.getStylesheets().add(Navegador.class.getResource("/ui/estilos.css").toExternalForm());
        Apariencia.aplicar(escena, Apariencia.oscuro());
    }

    public Scene escena() {
        return escena;
    }

    public void iniciar(Callable<Servicios> abrir) {
        Tareas.ejecutar(() -> {
            Servicios servicios = abrir.call();
            return new Arranque(servicios, servicios.negocios().actual());
        }, a -> a.negocio().ifPresentOrElse(n -> pedirAcceso(a.servicios(), n, null),
                () -> {
                    Firma.enVentana(escena, new Negocio("", "Gimnasio")); // Mientras se escribe el nombre real.
                    mostrar(Vistas.cargar("bienvenida", new BienvenidaController(a.servicios().negocios(),
                            a.servicios().respaldos(), n -> pedirAcceso(a.servicios(), n, null),
                            () -> entrarDespuesDeRestaurar(a.servicios()))));
                }),
                error -> mostrar(aviso("No se pudo preparar la base de datos. "
                        + "Cierra el programa y vuelve a intentarlo. Si continúa, solicita soporte.")));
    }

    private void entrarDespuesDeRestaurar(Servicios servicios) {
        Tareas.siPierdeAcceso(null); // La sesión anterior ya no corresponde a estos datos.
        if (vigilancia != null) {
            vigilancia.stop();
        }
        Tareas.ejecutar(() -> servicios.negocios().actual().orElseThrow(), negocio -> pedirAcceso(servicios, negocio,
                "Respaldo restaurado. Entra con el usuario y la contraseña que tenía esa copia."),
                error -> mostrar(aviso(error)));
    }

    private void pedirAcceso(Servicios servicios, Negocio negocio, String motivo) {
        Tareas.siPierdeAcceso(null);
        if (vigilancia != null) {
            vigilancia.stop();
        }
        escena.getAccelerators().clear();
        var acceso = servicios.accesoDe().apply(negocio);
        // El nombre o el logo pudieron cambiar durante la sesión anterior.
        Tareas.ejecutar(() -> new Entrada(servicios.negocios().actual().orElse(negocio), acceso.faltaAdministrador()),
                entrada -> pedirCuenta(servicios, entrada, acceso, motivo), error -> mostrar(aviso(error)));
    }

    private void pedirCuenta(Servicios servicios, Entrada entrada, AccesoServicio acceso, String motivo) {
        Negocio negocio = entrada.negocio();
        Firma.enVentana(escena, negocio);
        var pantallas = new PantallasAcceso(acceso, negocio, this::mostrar,
                u -> Tareas.ejecutar(() -> servicios.negocios().actual().orElse(negocio),
                        actual -> mostrarPrincipal(servicios, actual, u), error -> mostrar(aviso(error))));
        if (entrada.faltaAdministrador()) {
            pantallas.crearAdministrador();
        } else {
            pantallas.entrar(motivo);
        }
    }

    private void mostrarPrincipal(Servicios servicios, Negocio negocio, Autenticado quien) {
        // Al salir se descarta la pantalla completa, con todo lo que tenía cargado.
        Tareas.siPierdeAcceso(motivo -> pedirAcceso(servicios, negocio, motivo));
        var sesion = servicios.sesionDe().apply(negocio, quien);
        var principal = new PrincipalController(negocio, sesion,
                () -> pedirAcceso(servicios, negocio, null), () -> entrarDespuesDeRestaurar(servicios));
        mostrar(Vistas.cargar("principal", principal));
        principal.conectar(escena);
        // Lo ya cargado sigue a la vista aunque nadie pulse nada, así que el acceso se revisa solo.
        vigilancia = new Timeline(new KeyFrame(Duration.seconds(5), e -> Tareas.ejecutar(() -> {
            sesion.sesion().comprobarVigencia();
            return null;
        }, vigente -> { }, error -> { })));
        vigilancia.setCycleCount(Animation.INDEFINITE);
        vigilancia.play();
    }

    private void mostrar(Parent raiz) {
        escena.setRoot(raiz);
        Apariencia.aplicar(escena, Apariencia.oscuro());
    }

    private static Label aviso(String texto) {
        Label aviso = new Label(texto);
        aviso.setWrapText(true);
        aviso.getStyleClass().add("aviso-inicial");
        return aviso;
    }
}
