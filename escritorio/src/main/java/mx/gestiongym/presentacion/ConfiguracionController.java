package mx.gestiongym.presentacion;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.EstadoRespaldo;
import mx.gestiongym.aplicacion.PerfilGimnasioServicio;
import mx.gestiongym.aplicacion.RespaldoServicio;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;

public class ConfiguracionController {
    private static final DateTimeFormatter MOMENTO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Vistas.MEXICO).withZone(ZoneId.systemDefault());

    private final PrincipalController principal;
    private final Usuario usuario;
    private final BooleanProperty oscuro;
    private final String version;
    private final RespaldoServicio servicio;
    private final PerfilGimnasioServicio perfil;
    private final Timeline refresco = new Timeline(new KeyFrame(Duration.seconds(2), e -> consultar()));
    private String direccion;
    @FXML private VBox respaldos;
    @FXML private Label estadoLocal;
    @FXML private Label estadoWeb;
    @FXML private Button subirAhora;
    @FXML private StackPane retrato;
    @FXML private Label gimnasio;
    @FXML private Label contactoGimnasio;
    @FXML private Label avisoGimnasio;
    @FXML private StackPane logoPerfil;
    @FXML private Button editarGimnasio;
    @FXML private Label versionPrograma;
    @FXML private Label cuenta;
    @FXML private Label rol;
    @FXML private Button codigoNuevo;
    @FXML private ToggleButton temaOscuro;

    ConfiguracionController(PrincipalController principal, Usuario usuario, BooleanProperty oscuro,
                            String version, RespaldoServicio servicio, PerfilGimnasioServicio perfil) {
        this.principal = principal;
        this.usuario = usuario;
        this.oscuro = oscuro;
        this.version = version;
        this.servicio = servicio;
        this.perfil = perfil;
    }

    @FXML
    private void initialize() {
        mostrarGimnasio(principal.negocio());
        avisoGimnasio.managedProperty().bind(avisoGimnasio.visibleProperty());
        avisoGimnasio.visibleProperty().bind(avisoGimnasio.textProperty().isNotEmpty());
        boolean puedeEditar = usuario.rol().puede(Permiso.EDITAR_GIMNASIO);
        editarGimnasio.setVisible(puedeEditar);
        editarGimnasio.setManaged(puedeEditar);
        versionPrograma.setText(version);
        cuenta.setText(usuario.nombre());
        rol.setText(usuario.rol() + " · usuario «" + usuario.acceso() + "»");
        retrato.getChildren().setAll(Vistas.avatar(usuario.nombre()));
        boolean administra = usuario.rol().puede(Permiso.GESTIONAR_USUARIOS);
        codigoNuevo.setVisible(administra);
        codigoNuevo.setManaged(administra);
        boolean respalda = usuario.rol().puede(Permiso.GESTIONAR_RESPALDOS);
        respaldos.setVisible(respalda);
        respaldos.setManaged(respalda);
        if (respalda) { // La copia y la subida avanzan solas; su estado se actualiza mientras se ve la pantalla.
            refresco.setCycleCount(Animation.INDEFINITE);
            respaldos.sceneProperty().subscribe(escena -> {
                if (escena == null) {
                    refresco.stop();
                } else {
                    consultar();
                    refresco.play();
                }
            });
        }
        temaOscuro.selectedProperty().bindBidirectional(oscuro);
    }

    private void mostrarGimnasio(Negocio negocio) {
        gimnasio.setText(negocio.nombre());
        String contacto = Stream.of(negocio.telefono(), negocio.direccion())
                .filter(dato -> !dato.isEmpty()).collect(Collectors.joining(" · "));
        contactoGimnasio.setText(contacto);
        contactoGimnasio.setVisible(!contacto.isEmpty());
        contactoGimnasio.setManaged(!contacto.isEmpty());
        SelectorLogo.mostrar(logoPerfil, negocio.logo());
    }

    @FXML
    private void editarGimnasio() {
        avisoGimnasio.setText("");
        editarGimnasio.setDisable(true);
        Tareas.ejecutar(perfil::actual, datos -> {
            editarGimnasio.setDisable(false);
            if (editarGimnasio.getScene() != null) {
                abrirEditor(datos);
            }
        }, error -> {
            editarGimnasio.setDisable(false);
            avisoGimnasio.setText(error);
        });
    }

    private void abrirEditor(Negocio datos) {
        Hoja hoja = new Hoja("Editar gimnasio", "Confirma tu contraseña para guardar los cambios.");
        var nombre = hoja.texto("nombrePerfil", "Nombre del gimnasio", datos.nombre());
        var telefono = hoja.texto("telefonoPerfil", "Teléfono (opcional)", datos.telefono());
        var direccion = hoja.texto("direccionPerfil", "Dirección (opcional)", datos.direccion());
        var logo = new SelectorLogo(datos.logo());
        hoja.getChildren().add(logo);
        var clave = hoja.secreto("clavePerfil", "Tu contraseña");
        hoja.acciones("Guardar", () -> {
            String nuevoNombre = nombre.getText();
            String nuevoTelefono = telefono.getText();
            String nuevaDireccion = direccion.getText();
            String nuevoLogo = logo.valor();
            String contrasena = clave.getText();
            clave.clear();
            return () -> perfil.actualizar(datos.versionPerfil(), nuevoNombre, nuevoTelefono, nuevaDireccion,
                    nuevoLogo, contrasena);
        }, guardado -> {
            principal.actualizarGimnasio(guardado);
            mostrarGimnasio(guardado);
            avisoGimnasio.setText("Datos del gimnasio guardados.");
            principal.cerrarHoja();
        }, "Cancelar", principal::cerrarHoja);
        principal.abrirHoja(hoja);
    }

    private void consultar() {
        Tareas.ejecutar(servicio::estado, this::mostrar, estadoLocal::setText);
    }

    private void mostrar(EstadoRespaldo e) {
        describir(estadoLocal, e.errorLocal(), "Última copia: " + momento(e.copiaLocal(), "todavía ninguna")
                + " · Se renueva sola y se conservan " + Respaldos.DIAS + " días");
        direccion = e.direccion();
        subirAhora.setVisible(direccion != null);
        subirAhora.setManaged(direccion != null);
        String pendientes = e.porSubir() == 0 ? "Todo está subido"
                : e.porSubir() == 1 ? "1 cambio por subir" : e.porSubir() + " cambios por subir";
        if (direccion == null) {
            describir(estadoWeb, null, "Sin configurar. Los registros se guardan aquí y se subirán al conectarla.");
        } else {
            describir(estadoWeb, e.errorWeb() == null ? null : e.errorWeb() + " " + pendientes + ".",
                    pendientes + " · Última conexión: " + momento(e.ultimaSubida(), "todavía ninguna"));
        }
    }

    private static void describir(Label destino, String error, String normal) {
        destino.setText(error == null ? normal : error);
        destino.getStyleClass().setAll("label", error == null ? "secundario" : "error");
    }

    private static String momento(Instant momento, String siFalta) {
        return momento == null ? siFalta : MOMENTO.format(momento);
    }

    @FXML
    private void copiar() {
        pedir(servicio::copiarAhora, estadoLocal);
    }

    @FXML
    private void subir() {
        pedir(servicio::subirAhora, estadoWeb);
    }

    private void pedir(Runnable accion, Label destino) {
        Tareas.ejecutar(() -> {
            accion.run();
            return null;
        }, listo -> { }, destino::setText);
    }

    @FXML
    private void conectar() {
        Hoja hoja = new Hoja("Respaldo en la web",
                "Los registros se subirán solos cada 5 minutos. Las contraseñas nunca se suben.");
        var campo = hoja.texto("direccionWeb", "Dirección del servidor", direccion == null ? "https://" : direccion);
        var clave = hoja.secreto("claveWeb", "Clave del gimnasio");
        hoja.acciones("Guardar", () -> {
            String d = campo.getText();
            String c = clave.getText();
            return () -> {
                servicio.conectar(d, c);
                return null;
            };
        }, listo -> {
            principal.cerrarHoja();
            consultar();
        }, "Cancelar", principal::cerrarHoja);
        principal.abrirHoja(hoja);
    }

    @FXML
    private void cambiarClave() {
        principal.cambiarContrasena();
    }

    @FXML
    private void generarCodigo() {
        principal.generarCodigo();
    }
}
