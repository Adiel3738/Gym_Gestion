package mx.gestiongym.presentacion;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Formulario corto en una hoja centrada. Evita repetir una vista por cada captura sencilla. */
final class Hoja extends VBox {

    private Node primero;

    Hoja(String titulo, String explicacion) {
        getStyleClass().add("hoja");
        setMaxSize(460, Region.USE_PREF_SIZE);
        Label encabezado = new Label(titulo);
        encabezado.getStyleClass().add("subtitulo");
        getChildren().add(encabezado);
        if (explicacion != null) {
            Label nota = new Label(explicacion);
            nota.setWrapText(true);
            nota.setMinHeight(Region.USE_PREF_SIZE);
            nota.getStyleClass().add("secundario");
            getChildren().add(nota);
        }
    }

    TextField texto(String id, String etiqueta, String valor) {
        return campo(id, etiqueta, new TextField(valor));
    }

    PasswordField secreto(String id, String etiqueta) {
        return campo(id, etiqueta, new PasswordField());
    }

    <T> ComboBox<T> opcion(String id, String etiqueta, T[] valores, T elegido) {
        ComboBox<T> opciones = new ComboBox<>();
        opciones.getItems().setAll(valores);
        opciones.setValue(elegido);
        opciones.setMaxWidth(Double.MAX_VALUE);
        return campo(id, etiqueta, opciones);
    }

    private <C extends Control> C campo(String id, String etiqueta, C control) {
        Label nombre = new Label(etiqueta);
        nombre.getStyleClass().add("etiqueta");
        control.setId(id);
        control.setAccessibleText(etiqueta);
        getChildren().addAll(nombre, control);
        if (primero == null) {
            primero = control;
        }
        return control;
    }

    /**
     * Agrega el error y los botones. {@code preparar} lee los campos en la ventana; lo que devuelve
     * se ejecuta en segundo plano. Sin {@code alCancelar} no hay segundo botón.
     */
    <T> Hoja acciones(String textoGuardar, Supplier<Callable<T>> preparar, Consumer<T> alGuardar,
                      String textoCancelar, Runnable alCancelar) {
        Label error = new Label();
        error.setId("errorHoja");
        error.setWrapText(true);
        error.setMinHeight(Region.USE_PREF_SIZE);
        error.getStyleClass().add("error");
        Button guardar = new Button(textoGuardar);
        guardar.setId("guardarHoja");
        guardar.setDefaultButton(true);
        guardar.getStyleClass().add("principal");
        Button cancelar = new Button(textoCancelar);
        cancelar.setId("cancelarHoja");
        cancelar.setCancelButton(true);
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        HBox botones = new HBox(espacio);
        botones.getStyleClass().add("fila");
        if (alCancelar != null) {
            cancelar.setOnAction(e -> alCancelar.run());
            botones.getChildren().add(cancelar);
        }
        botones.getChildren().add(guardar);
        guardar.setOnAction(e -> {
            guardar.setDisable(true);
            cancelar.setDisable(true);
            error.setText("");
            Tareas.ejecutar(preparar.get(), alGuardar, mensaje -> {
                guardar.setDisable(false);
                cancelar.setDisable(false);
                error.setText(mensaje);
            });
        });
        getChildren().addAll(error, botones);
        return this;
    }

    void enfocar() {
        if (primero != null) {
            primero.requestFocus();
        }
    }
}
