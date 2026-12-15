package mx.gestiongym.presentacion;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.dominio.DatosUsuario;
import mx.gestiongym.dominio.Rol;
import mx.gestiongym.dominio.Usuario;

public class EmpleadosController {

    private final PrincipalController principal;
    private final Servicios.DeSesion sesion;

    @FXML private TableView<Usuario> tablaUsuarios;
    @FXML private TableColumn<Usuario, String> colNombre;
    @FXML private TableColumn<Usuario, String> colAcceso;
    @FXML private TableColumn<Usuario, String> colRol;
    @FXML private TableColumn<Usuario, String> colEstado;
    @FXML private Label mensajeUsuarios;
    @FXML private Button editarCuenta;
    @FXML private Button restablecer;
    @FXML private Button estadoCuenta;

    EmpleadosController(PrincipalController principal, Servicios.DeSesion sesion) {
        this.principal = principal;
        this.sesion = sesion;
    }

    @FXML
    private void initialize() {
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colNombre.setCellFactory(c -> Vistas.celda(Vistas::avatar, true));
        colAcceso.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().acceso()));
        colRol.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().rol().toString()));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().activo() ? "Activo" : "Inactivo"));
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));

        var elegido = tablaUsuarios.getSelectionModel().selectedItemProperty();
        var propiaONinguna = Bindings.createBooleanBinding(() -> elegido.get() == null
                || elegido.get().id().equals(sesion.usuario().id()), elegido);
        editarCuenta.disableProperty().bind(elegido.isNull());
        restablecer.disableProperty().bind(propiaONinguna);
        estadoCuenta.disableProperty().bind(propiaONinguna);
        estadoCuenta.textProperty().bind(Bindings.createStringBinding(
                () -> elegido.get() == null || elegido.get().activo() ? "Desactivar" : "Reactivar", elegido));
    }

    void actualizar(String mensaje) {
        mensajeUsuarios.setText(mensaje);
        Tareas.ejecutar(sesion.usuarios()::listar, tablaUsuarios.getItems()::setAll, mensajeUsuarios::setText);
    }

    private void terminar(String mensaje) {
        principal.cerrarHoja();
        actualizar(mensaje);
    }

    @FXML
    private void nuevaCuenta() {
        Hoja hoja = new Hoja("Nueva cuenta", "Entrega la contraseña en persona. Después podrá cambiarla desde su menú.");
        var nombre = hoja.texto("nombreCuenta", "Nombre completo", "");
        var acceso = hoja.texto("acceso", "Usuario para entrar", "");
        var rol = hoja.opcion("rol", "Rol", Rol.values(), Rol.EMPLEADO);
        var contrasena = hoja.secreto("contrasena", "Contraseña (mínimo 8 caracteres)");
        var repetida = hoja.secreto("repetida", "Repite la contraseña");
        hoja.acciones("Crear cuenta", () -> {
            String n = nombre.getText();
            String a = acceso.getText();
            Rol elegido = rol.getValue();
            String c = contrasena.getText();
            String r = repetida.getText();
            return () -> sesion.usuarios().crear(new DatosUsuario(n, a, elegido), c, r);
        }, u -> terminar("Cuenta creada para " + u.nombre() + "."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    @FXML
    private void editar() {
        Usuario usuario = tablaUsuarios.getSelectionModel().getSelectedItem();
        Hoja hoja = new Hoja("Editar cuenta", "Usuario: " + usuario.acceso());
        var nombre = hoja.texto("nombreCuenta", "Nombre completo", usuario.nombre());
        var rol = hoja.opcion("rol", "Rol", Rol.values(), usuario.rol());
        hoja.acciones("Guardar", () -> {
            String n = nombre.getText();
            Rol elegido = rol.getValue();
            return () -> {
                sesion.usuarios().editar(usuario, n, elegido);
                return null;
            };
        }, listo -> terminar("Cambios guardados."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    @FXML
    private void restablecerContrasena() {
        Usuario usuario = tablaUsuarios.getSelectionModel().getSelectedItem();
        Hoja hoja = new Hoja("Restablecer contraseña", "Cuenta de " + usuario.nombre() + ".");
        var contrasena = hoja.secreto("contrasena", "Contraseña nueva");
        var repetida = hoja.secreto("repetida", "Repite la contraseña");
        hoja.acciones("Restablecer", () -> {
            String c = contrasena.getText();
            String r = repetida.getText();
            return () -> {
                sesion.usuarios().restablecer(usuario, c, r);
                return null;
            };
        }, listo -> terminar("Contraseña restablecida."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    @FXML
    private void cambiarEstado() {
        Usuario usuario = tablaUsuarios.getSelectionModel().getSelectedItem();
        boolean activar = !usuario.activo();
        if (!activar && !Vistas.confirmar(tablaUsuarios, "¿Desactivar la cuenta de " + usuario.nombre() + "?",
                "Ya no podrá usar el programa. Su historial se conserva.", "Desactivar")) {
            return;
        }
        Tareas.ejecutar(() -> {
            sesion.usuarios().cambiarEstado(usuario, activar);
            return null;
        }, listo -> actualizar(activar ? "Cuenta reactivada." : "Cuenta desactivada."), this::actualizar);
    }
}
