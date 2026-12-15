package mx.gestiongym.presentacion;

import java.util.Optional;
import java.util.concurrent.Callable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import mx.gestiongym.aplicacion.Autenticado;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.dominio.Negocio;

/** Decide si se muestra la configuración inicial o la pantalla principal. */
public class Navegador {

    private record Arranque(Servicios servicios, Optional<Negocio> negocio) {
    }

    private final Scene escena;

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
                () -> mostrar(Vistas.cargar("bienvenida", new BienvenidaController(a.servicios().negocios(),
                        n -> pedirAcceso(a.servicios(), n, null))))),
                error -> mostrar(aviso("No se pudo preparar la base de datos. "
                        + "Cierra el programa y vuelve a intentarlo. Si continúa, solicita soporte.")));
    }

    private void pedirAcceso(Servicios servicios, Negocio negocio, String motivo) {
        Tareas.siPierdeAcceso(null);
        escena.getAccelerators().clear();
        var acceso = servicios.accesoDe().apply(negocio);
        var pantallas = new PantallasAcceso(acceso, this::mostrar, u -> mostrarPrincipal(servicios, negocio, u));
        Tareas.ejecutar(acceso::faltaAdministrador, falta -> {
            if (falta) {
                pantallas.crearAdministrador();
            } else {
                pantallas.entrar(motivo);
            }
        }, error -> mostrar(aviso(error)));
    }

    private void mostrarPrincipal(Servicios servicios, Negocio negocio, Autenticado quien) {
        // Al salir se descarta la pantalla completa, con todo lo que tenía cargado.
        Tareas.siPierdeAcceso(motivo -> pedirAcceso(servicios, negocio, motivo));
        var principal = new PrincipalController(negocio, servicios.sesionDe().apply(negocio, quien),
                () -> pedirAcceso(servicios, negocio, null));
        mostrar(Vistas.cargar("principal", principal));
        principal.conectar(escena);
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
