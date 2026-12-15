package mx.gestiongym.presentacion;

import java.util.function.Consumer;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.StackPane;
import mx.gestiongym.aplicacion.AccesoServicio;
import mx.gestiongym.aplicacion.Autenticado;
import mx.gestiongym.aplicacion.PrimerAcceso;
import mx.gestiongym.dominio.Negocio;

/** Crear al administrador, iniciar sesión y recuperar la cuenta. */
final class PantallasAcceso {

    private final AccesoServicio acceso;
    private final Negocio negocio;
    private final Consumer<Parent> mostrar;
    private final Consumer<Autenticado> alEntrar;

    PantallasAcceso(AccesoServicio acceso, Negocio negocio, Consumer<Parent> mostrar, Consumer<Autenticado> alEntrar) {
        this.acceso = acceso;
        this.negocio = negocio;
        this.mostrar = mostrar;
        this.alEntrar = alEntrar;
    }

    void crearAdministrador() {
        Hoja hoja = new Hoja("Crea tu cuenta de administrador",
                "Con ella podrás agregar empleados y decidir qué pueden hacer.");
        var nombre = hoja.texto("nombreCuenta", "Nombre completo", "");
        var usuario = hoja.texto("acceso", "Usuario para entrar", "");
        var contrasena = hoja.secreto("contrasena", "Contraseña (mínimo 8 caracteres)");
        var repetida = hoja.secreto("repetida", "Repite la contraseña");
        hoja.acciones("Crear cuenta", () -> {
            String n = nombre.getText();
            String u = usuario.getText();
            String c = contrasena.getText();
            String r = repetida.getText();
            return () -> acceso.crearAdministrador(n, u, c, r);
        }, this::mostrarCodigo, null, null);
        presentar(hoja);
    }

    /** El motivo explica por qué se cerró la sesión anterior; puede ser null. */
    void entrar(String motivo) {
        Hoja hoja = new Hoja("Inicia sesión", motivo);
        var usuario = hoja.texto("acceso", "Usuario", "");
        var contrasena = hoja.secreto("contrasena", "Contraseña");
        hoja.acciones("Entrar", () -> {
            String u = usuario.getText();
            String c = contrasena.getText();
            return () -> acceso.iniciarSesion(u, c);
        }, datos -> {
            if (datos.codigoRecuperacion() == null) {
                alEntrar.accept(datos.autenticado());
            } else {
                mostrarCodigo(datos);
            }
        }, null, null);
        Button olvido = new Button("¿Olvidaste tu contraseña?");
        olvido.setId("olvido");
        olvido.getStyleClass().add("enlace");
        olvido.setOnAction(e -> recuperar());
        hoja.getChildren().add(olvido);
        presentar(hoja);
    }

    private void recuperar() {
        Hoja hoja = new Hoja("Recupera tu cuenta", "Usa el código que guardaste al crear la cuenta de administrador. "
                + "Si no tienes uno, pide a un administrador que restablezca tu contraseña.");
        var usuario = hoja.texto("acceso", "Usuario", "");
        var codigo = hoja.texto("codigo", "Código de recuperación", "");
        var contrasena = hoja.secreto("contrasena", "Contraseña nueva");
        var repetida = hoja.secreto("repetida", "Repite la contraseña");
        hoja.acciones("Cambiar contraseña", () -> {
            String u = usuario.getText();
            String k = codigo.getText();
            String c = contrasena.getText();
            String r = repetida.getText();
            return () -> acceso.recuperar(u, k, c, r);
        }, this::mostrarCodigo, "Volver", () -> entrar(null));
        presentar(hoja);
    }

    private void mostrarCodigo(PrimerAcceso datos) {
        presentar(hojaCodigo(datos, alEntrar));
    }

    static Hoja hojaCodigo(PrimerAcceso datos, Consumer<Autenticado> alContinuar) {
        Hoja hoja = new Hoja("Guarda tu código de recuperación", "Lo necesitarás si olvidas tu contraseña. "
                + "Anótalo en papel y guárdalo fuera de esta computadora. No volverá a mostrarse.");
        TextField codigo = hoja.texto("codigo", "Código de recuperación", datos.codigoRecuperacion());
        codigo.setEditable(false);
        codigo.getStyleClass().add("codigo");
        return hoja.acciones("Ya lo guardé", () -> datos::autenticado, alContinuar, "Copiar", () -> {
            ClipboardContent contenido = new ClipboardContent();
            contenido.putString(datos.codigoRecuperacion());
            Clipboard.getSystemClipboard().setContent(contenido);
        });
    }

    private void presentar(Hoja hoja) {
        hoja.getChildren().addFirst(new Firma(negocio));
        StackPane fondo = new StackPane(hoja);
        fondo.getStyleClass().add("fondo");
        mostrar.accept(fondo);
        hoja.enfocar();
    }
}
