package mx.gestiongym.presentacion;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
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

    /** Contraseña oculta, con un botón para verla mientras se escribe. */
    PasswordField secreto(String id, String etiqueta) {
        PasswordField oculta = new PasswordField();
        TextField legible = new TextField();
        legible.setId(id + "Legible");
        legible.setAccessibleText(etiqueta);
        legible.textProperty().bindBidirectional(oculta.textProperty());

        ToggleButton ver = new ToggleButton();
        ver.setId(id + "Ver");
        ver.getStyleClass().add("ver-contrasena");
        ver.setTooltip(new Tooltip());
        legible.visibleProperty().bind(ver.selectedProperty());
        oculta.visibleProperty().bind(ver.selectedProperty().not());
        ver.selectedProperty().subscribe(visible -> {
            String accion = visible ? "Ocultar contraseña" : "Mostrar contraseña";
            ver.setGraphic(new Icono(visible ? "ocultar" : "ver"));
            ver.setAccessibleText(accion);
            ver.getTooltip().setText(accion);
        });
        ver.setOnAction(e -> {
            // Se sigue escribiendo en el mismo lugar.
            TextField antes = ver.isSelected() ? oculta : legible;
            TextField ahora = ver.isSelected() ? legible : oculta;
            int posicion = antes.getCaretPosition();
            ahora.requestFocus();
            ahora.positionCaret(posicion);
        });

        StackPane marco = new StackPane(oculta, legible, ver);
        marco.getStyleClass().add("campo-secreto");
        StackPane.setAlignment(ver, Pos.CENTER_RIGHT);
        return campo(id, etiqueta, oculta, marco);
    }

    <T> ComboBox<T> opcion(String id, String etiqueta, T[] valores, T elegido) {
        ComboBox<T> opciones = new ComboBox<>();
        opciones.getItems().setAll(valores);
        opciones.setValue(elegido);
        opciones.setPromptText("Elige una opción");
        opciones.setMaxWidth(Double.MAX_VALUE);
        return campo(id, etiqueta, opciones);
    }

    /** Texto destacado que la pantalla puede ir cambiando. */
    Label aviso(String id) {
        Label aviso = new Label();
        aviso.setId(id);
        aviso.setWrapText(true);
        aviso.setMinHeight(Region.USE_PREF_SIZE);
        aviso.setMaxWidth(Double.MAX_VALUE);
        aviso.getStyleClass().add("aviso-hoja");
        getChildren().add(aviso);
        return aviso;
    }

    private <C extends Control> C campo(String id, String etiqueta, C control) {
        return campo(id, etiqueta, control, control);
    }

    /** La vista es lo que se coloca en la hoja: el control mismo o un marco que lo contiene. */
    private <C extends Control> C campo(String id, String etiqueta, C control, Node vista) {
        Label nombre = new Label(etiqueta);
        nombre.getStyleClass().add("etiqueta");
        control.setId(id);
        control.setAccessibleText(etiqueta);
        getChildren().addAll(nombre, vista);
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
