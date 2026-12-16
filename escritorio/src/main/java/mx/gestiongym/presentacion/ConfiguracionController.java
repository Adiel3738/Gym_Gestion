package mx.gestiongym.presentacion;

import java.nio.file.Files;
import java.nio.file.Path;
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
import javafx.stage.DirectoryChooser;
import javafx.util.Duration;
import mx.gestiongym.aplicacion.CopiaExterna;
import mx.gestiongym.aplicacion.CopiaLocal;
import mx.gestiongym.aplicacion.EstadoRespaldo;
import mx.gestiongym.aplicacion.PerfilGimnasioServicio;
import mx.gestiongym.aplicacion.RespaldoServicio;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

public class ConfiguracionController {
    private static final DateTimeFormatter MOMENTO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Vistas.MEXICO).withZone(ZoneId.systemDefault());

    private final PrincipalController principal;
    private final Usuario usuario;
    private final BooleanProperty oscuro;
    private final String version;
    private final RespaldoServicio servicio;
    private final PerfilGimnasioServicio perfil;
    private final SocioServicio socios;
    private final Timeline refresco = new Timeline(new KeyFrame(Duration.seconds(2), e -> consultar()));
    private String direccion;
    private CopiaExterna externa;
    @FXML private VBox respaldos;
    @FXML private Label estadoLocal;
    @FXML private Label estadoExterno;
    @FXML private Button quitarCarpeta;
    @FXML private Button elegirCarpeta;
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
    @FXML private VBox eliminacion;
    @FXML private Label avisoEliminacion;

    ConfiguracionController(PrincipalController principal, Usuario usuario, BooleanProperty oscuro,
                            String version, RespaldoServicio servicio, PerfilGimnasioServicio perfil,
                            SocioServicio socios) {
        this.principal = principal;
        this.usuario = usuario;
        this.oscuro = oscuro;
        this.version = version;
        this.servicio = servicio;
        this.perfil = perfil;
        this.socios = socios;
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
        boolean elimina = usuario.rol().puede(Permiso.ELIMINAR_SOCIOS);
        eliminacion.setVisible(elimina);
        eliminacion.setManaged(elimina);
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
        externa = e.externa();
        quitarCarpeta.setVisible(externa != null);
        quitarCarpeta.setManaged(externa != null);
        elegirCarpeta.setText(externa == null ? "Elegir carpeta" : "Cambiar");
        String ultima = externa == null ? "" : "Última copia: " + momento(externa.ultima(), "todavía ninguna");
        describir(estadoExterno, e.errorExterno() == null ? null : e.errorExterno() + " " + ultima,
                externa == null ? "Elige tu carpeta de Google Drive o una USB. Protege los datos si la computadora se "
                        + "daña o se pierde." : externa.carpeta() + " · " + ultima);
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
    private void elegirCarpeta() {
        DirectoryChooser carpetas = new DirectoryChooser();
        carpetas.setTitle("Elegir dónde guardar la otra copia");
        if (externa != null && Files.isDirectory(externa.carpeta())) {
            carpetas.setInitialDirectory(externa.carpeta().toFile());
        }
        var elegida = carpetas.showDialog(elegirCarpeta.getScene().getWindow());
        if (elegida != null) {
            usarCarpeta(elegida.toPath());
        }
    }

    @FXML
    private void quitarCarpeta() {
        usarCarpeta(null); // Las copias que ya están ahí no se borran.
    }

    /** Un error se muestra en una hoja: el estado se renueva cada dos segundos y lo taparía. */
    void usarCarpeta(Path carpeta) {
        Tareas.ejecutar(() -> {
            servicio.usarCarpeta(carpeta);
            return null;
        }, listo -> consultar(), error -> {
            Hoja hoja = new Hoja("No se cambió la carpeta", error);
            hoja.acciones("Entendido", () -> () -> null, listo -> principal.cerrarHoja(), null, null);
            principal.abrirHoja(hoja);
        });
    }

    @FXML
    private void restaurar() {
        Tareas.ejecutar(servicio::copias, copias -> {
            if (estadoLocal.getScene() != null) {
                abrirRestauracion(copias.stream().map(Opcion::de).toArray(Opcion[]::new));
            }
        }, estadoLocal::setText);
    }

    private record Opcion(Path archivo, String texto) {

        static Opcion de(CopiaLocal copia) {
            String nombre = copia.archivo().getFileName().toString();
            return new Opcion(copia.archivo(), MOMENTO.format(copia.fecha()) + " · "
                    + (nombre.contains("antes-de-actualizar") ? "Antes de actualizar"
                    : nombre.contains("antes-de-importar") ? "Antes de importar socios"
                    : nombre.contains("antes-de-eliminar") ? "Antes de eliminar a los socios"
                    : nombre.contains("antes-de-restaurar") ? "Antes de restaurar" : "Copia del día"));
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private void abrirRestauracion(Opcion[] copias) {
        Hoja hoja = new Hoja("Restaurar un respaldo", "Todo quedará como estaba en esa copia y lo registrado después "
                + "dejará de aparecer. Antes se guarda una copia de lo que tienes ahora.");
        var copia = hoja.opcion("copiaRespaldo", "Copia", copias, null);
        Button otro = new Button("Buscar en Drive o en una USB…");
        otro.setId("otroRespaldo");
        otro.getStyleClass().add("enlace");
        otro.setOnAction(e -> Vistas.elegirRespaldo(otro).ifPresent(archivo -> {
            Opcion elegido = new Opcion(archivo, archivo.toString());
            copia.getItems().addFirst(elegido);
            copia.setValue(elegido);
        }));
        hoja.getChildren().add(otro);
        var contenido = hoja.aviso("contenidoRespaldo");
        contenido.setText("Elige una copia para ver qué contiene.");
        copia.valueProperty().addListener((o, antes, elegida) -> {
            contenido.setText("Revisando…");
            Tareas.ejecutar(() -> servicio.revisar(elegida.archivo()), c -> {
                if (copia.getValue() == elegida) {
                    contenido.setText(c.gimnasio() + " · " + (c.socios() == 1 ? "1 socio" : c.socios() + " socios")
                            + "\nÚltimo movimiento: " + momento(c.ultimoMovimiento(), "ninguno"));
                }
            }, error -> {
                if (copia.getValue() == elegida) {
                    contenido.setText(error);
                }
            });
        });
        var clave = hoja.secreto("claveRestaurar", "Tu contraseña actual");
        hoja.acciones("Restaurar", () -> {
            Opcion elegida = copia.getValue();
            String contrasena = clave.getText();
            return () -> {
                if (elegida == null) {
                    throw new ValidacionException("Elige una copia.");
                }
                servicio.restaurar(elegida.archivo(), contrasena);
                return null;
            };
        }, listo -> principal.restaurado(), "Cancelar", principal::cerrarHoja);
        principal.abrirHoja(hoja);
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
    private void eliminarSocios() {
        Tareas.ejecutar(socios::contarPorEliminar, cuantos -> {
            if (eliminacion.getScene() == null) {
                return;
            }
            if (cuantos == 0) {
                avisoEliminacion.setText("No hay socios por eliminar.");
            } else {
                confirmarEliminacion(cuantos);
            }
        }, avisoEliminacion::setText);
    }

    private void confirmarEliminacion(int cuantos) {
        String quienes = cuantos == 1 ? "1 socio" : String.format(Vistas.MEXICO, "%,d socios", cuantos);
        Hoja hoja = new Hoja("Eliminar a todos los socios", "Se eliminarán " + quienes + ", también los dados de baja, "
                + "con sus visitas y lo que tenían pagado.");
        hoja.aviso("alcanceEliminacion").setText("Se conservan los cobros, los planes, las cuentas y el logo. "
                + "Antes se guarda una copia, por si necesitas restaurarla.");
        var clave = hoja.secreto("claveEliminar", "Tu contraseña actual");
        hoja.acciones("Eliminar " + quienes, () -> {
            String contrasena = clave.getText();
            return () -> {
                socios.eliminarTodos(cuantos, contrasena);
                return null;
            };
        }, listo -> {
            principal.cerrarHoja();
            avisoEliminacion.setText((cuantos == 1 ? "Se eliminó 1 socio." : "Se eliminaron " + quienes + ".")
                    + " Para recuperarlos, restaura la copia «Antes de eliminar a los socios».");
        }, "Cancelar", principal::cerrarHoja);
        hoja.lookup("#guardarHoja").getStyleClass().setAll("button", "peligro");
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
