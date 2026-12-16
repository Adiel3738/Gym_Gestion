package mx.gestiongym.presentacion;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.stage.FileChooser;

final class Vistas {

    static final Locale MEXICO = Locale.of("es", "MX");

    static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("hh:mm a", MEXICO).withZone(ZoneId.systemDefault());

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Vistas() {
    }

    static Parent cargar(String pantalla, Object controlador) {
        FXMLLoader cargador = new FXMLLoader(Vistas.class.getResource("/ui/" + pantalla + ".fxml"));
        cargador.setController(controlador);
        try {
            return cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Círculo con las iniciales del nombre y del primer apellido. */
    static Label avatar(String nombre) {
        String[] partes = nombre.strip().split("\\s+");
        String iniciales = inicial(partes[0]) + (partes.length > 1 ? inicial(partes[1]) : "");
        Label avatar = new Label(iniciales.toUpperCase(MEXICO));
        avatar.getStyleClass().addAll("avatar", "tono-" + Math.floorMod(nombre.hashCode(), 4));
        return avatar;
    }

    static String plazo(LocalDate vence) {
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), vence);
        return dias <= 0 ? "Hoy" : dias == 1 ? "Mañana" : "En " + dias + " días";
    }

    static Label estado(String valor) {
        Label etiqueta = new Label(valor);
        etiqueta.getStyleClass().addAll("pastilla", switch (valor) {
            case "Activo", "Vigente", "Cobrado", "Socio", "Listo" -> "verde";
            case "No pagado", "Cancelado", "Corregir" -> "roja";
            case "Visita suelta", "Revisar" -> "morada";
            default -> "neutra";
        });
        return etiqueta;
    }

    /** Celda que acompaña o sustituye el texto con un elemento gráfico. */
    static <T> TableCell<T, String> celda(Function<String, Label> grafico, boolean conTexto) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean sinDatos) {
                super.updateItem(valor, sinDatos);
                boolean vacia = sinDatos || valor == null;
                setText(vacia || !conTexto ? null : valor);
                setGraphic(vacia ? null : grafico.apply(valor));
            }
        };
    }

    /** Pregunta antes de una acción delicada. */
    static boolean confirmar(Node origen, String pregunta, String explicacion, String accion) {
        ButtonType si = new ButtonType(accion, ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, explicacion, si, no);
        alerta.initOwner(origen.getScene().getWindow());
        alerta.setGraphic(null);
        alerta.getDialogPane().getStylesheets().setAll(origen.getScene().getStylesheets());
        Apariencia.aplicar(alerta.getDialogPane(), Apariencia.oscuro());
        alerta.getDialogPane().lookupButton(si).getStyleClass().add("peligro");
        alerta.setTitle(accion);
        alerta.setHeaderText(pregunta);
        return alerta.showAndWait().filter(si::equals).isPresent();
    }

    /** Pide el archivo de un respaldo; vacío si se cancela. */
    static Optional<Path> elegirRespaldo(Node origen) {
        FileChooser archivos = new FileChooser();
        archivos.setTitle("Elegir respaldo");
        archivos.getExtensionFilters().add(new FileChooser.ExtensionFilter("Respaldos del gimnasio", "*.db"));
        return Optional.ofNullable(archivos.showOpenDialog(origen.getScene().getWindow())).map(File::toPath);
    }

    private static String inicial(String palabra) {
        return palabra.substring(0, palabra.offsetByCodePoints(0, 1));
    }
}
