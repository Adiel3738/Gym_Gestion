package mx.gestiongym.presentacion;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

final class SelectorLogo extends VBox {

    private static final int MAX_ARCHIVO = 5 * 1024 * 1024;
    private static final int MAX_DIMENSION = 4096;
    private static final int LOGO = 256;

    private final StackPane vista = new StackPane();
    private final Button quitar = new Button("Quitar logo");
    private final Label aviso = new Label();
    private String valor;

    SelectorLogo(String logo) {
        setSpacing(6);
        vista.getStyleClass().add("simbolo");
        Button elegir = new Button("Elegir logo…");
        elegir.setId("elegirLogo");
        elegir.setOnAction(e -> elegirArchivo());
        quitar.setId("quitarLogo");
        quitar.setOnAction(e -> seleccionar(null));
        aviso.setWrapText(true);
        aviso.getStyleClass().add("error");
        aviso.managedProperty().bind(aviso.visibleProperty());
        aviso.visibleProperty().bind(aviso.textProperty().isNotEmpty());
        HBox opciones = new HBox(vista, elegir, quitar);
        opciones.getStyleClass().add("fila");
        getChildren().addAll(opciones, aviso);
        seleccionar(logo);
    }

    String valor() {
        return valor;
    }

    private void seleccionar(String logo) {
        valor = logo;
        aviso.setText("");
        mostrar(vista, logo);
        quitar.setDisable(logo == null);
    }

    private void elegirArchivo() {
        FileChooser archivos = new FileChooser();
        archivos.setTitle("Elegir el logo del gimnasio");
        archivos.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes PNG o JPEG",
                "*.png", "*.jpg", "*.jpeg"));
        var elegido = archivos.showOpenDialog(getScene().getWindow());
        if (elegido != null) {
            try {
                seleccionar(cargar(elegido.toPath()));
            } catch (IOException e) {
                aviso.setText(e.getMessage());
            }
        }
    }

    static void mostrar(StackPane vista, String logo) {
        mostrar(vista, logo, 2); // Al doble, para que se vea nítido en pantallas con escala.
    }

    static void mostrar(StackPane vista, String logo, int detalle) {
        vista.getStyleClass().removeAll("con-logo", "con-logo-claro");
        if (logo != null) {
            int lado = vista.getStyleClass().contains("grande") ? 52 : 40;
            Image imagen = new Image(new ByteArrayInputStream(Base64.getDecoder().decode(logo)),
                    lado * detalle, lado * detalle, true, true);
            if (!imagen.isError()) {
                ImageView icono = new ImageView(imagen);
                icono.setPreserveRatio(true);
                double[] tono = opacidadYLuz(imagen);
                boolean conFondo = tono[0] > 0.95;
                // Con fondo propio llena el cuadro; sin él, deja un margen.
                icono.setFitWidth(conFondo ? lado : lado - 6);
                icono.setFitHeight(conFondo ? lado : lado - 6);
                if (conFondo) {
                    var esquinas = new Rectangle(icono.getLayoutBounds().getWidth(), icono.getLayoutBounds().getHeight());
                    esquinas.setArcWidth(20);
                    esquinas.setArcHeight(20);
                    icono.setClip(esquinas);
                }
                // Un logo blanco sin fondo no se vería sobre blanco.
                vista.getStyleClass().add(!conFondo && tono[1] > 0.75 ? "con-logo-claro" : "con-logo");
                vista.getChildren().setAll(icono);
                return;
            }
        }
        vista.getChildren().setAll(new Icono("marca"));
    }

    /** Promedios de 0 a 1; la luz solo considera lo que no es transparente. */
    private static double[] opacidadYLuz(Image imagen) {
        double opacidad = 0;
        double luz = 0;
        int ancho = (int) imagen.getWidth();
        int alto = (int) imagen.getHeight();
        for (int y = 0; y < alto; y++) {
            for (int x = 0; x < ancho; x++) {
                var color = imagen.getPixelReader().getColor(x, y);
                opacidad += color.getOpacity();
                luz += color.getOpacity() * color.grayscale().getRed();
            }
        }
        return new double[] {opacidad / (ancho * alto), opacidad == 0 ? 0 : luz / opacidad};
    }

    private static String cargar(Path archivo) throws IOException {
        BufferedImage original;
        try (var entrada = Files.newInputStream(archivo)) {
            byte[] bytes = entrada.readNBytes(MAX_ARCHIVO + 1);
            if (bytes.length > MAX_ARCHIVO) {
                throw new IOException("El logo debe pesar como máximo 5 MB.");
            }
            original = leer(bytes);
        } catch (java.nio.file.FileSystemException e) {
            throw new IOException("No se pudo abrir el archivo del logo.", e);
        }
        double escala = Math.min(1.0, (double) LOGO / Math.max(original.getWidth(), original.getHeight()));
        int ancho = Math.max(1, (int) Math.round(original.getWidth() * escala));
        int alto = Math.max(1, (int) Math.round(original.getHeight() * escala));
        BufferedImage reducida = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        var dibujo = reducida.createGraphics();
        try {
            dibujo.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            dibujo.drawImage(original, 0, 0, ancho, alto, null);
        } finally {
            dibujo.dispose();
        }
        var salida = new ByteArrayOutputStream();
        ImageIO.write(reducida, "png", salida);
        return Base64.getEncoder().encodeToString(salida.toByteArray());
    }

    private static BufferedImage leer(byte[] bytes) throws IOException {
        try (var imagen = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var lectores = ImageIO.getImageReaders(imagen);
            if (!lectores.hasNext()) {
                throw new IOException("Elige una imagen PNG o JPEG válida.");
            }
            var lector = lectores.next();
            try {
                String formato = lector.getFormatName();
                if (!formato.equalsIgnoreCase("PNG") && !formato.equalsIgnoreCase("JPEG")) {
                    throw new IOException("Elige una imagen PNG o JPEG válida.");
                }
                lector.setInput(imagen);
                if (lector.getWidth(0) > MAX_DIMENSION || lector.getHeight(0) > MAX_DIMENSION) {
                    throw new IOException("El logo debe medir como máximo 4096 × 4096 píxeles.");
                }
                return lector.read(0);
            } catch (javax.imageio.IIOException | RuntimeException e) {
                throw new IOException("No se pudo leer la imagen del logo.", e);
            } finally {
                lector.dispose();
            }
        }
    }
}
