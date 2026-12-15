package mx.gestiongym.infraestructura;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/** Guarda el logo como .ico. El acceso directo que crea el instalador toma su imagen de ese archivo. */
public final class IconoWindows {

    private static final int[] LADOS = {16, 24, 32, 48, 64, 256};

    private IconoWindows() {
    }

    /** Recibe una imagen cuadrada en ARGB. No hace nada si el icono ya es ese. */
    public static synchronized void guardar(Path archivo, int[] argb, int lado) throws IOException {
        byte[] icono = crear(argb, lado);
        if (Files.exists(archivo) && Arrays.equals(icono, Files.readAllBytes(archivo))) {
            return;
        }
        Path nuevo = archivo.resolveSibling("icono-nuevo.tmp");
        try {
            Files.write(nuevo, icono);
            Files.move(nuevo, archivo, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(nuevo);
        }
        // Windows recuerda los iconos; esto le pide volver a leerlos.
        new ProcessBuilder("ie4uinit.exe", "-show").start();
    }

    static byte[] crear(int[] argb, int lado) throws IOException {
        var original = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB);
        original.setRGB(0, 0, lado, lado, argb, 0, lado);
        List<byte[]> imagenes = new ArrayList<>();
        for (int medida : LADOS) {
            var copia = new BufferedImage(medida, medida, BufferedImage.TYPE_INT_ARGB);
            var dibujo = copia.createGraphics();
            dibujo.drawImage(original.getScaledInstance(medida, medida, Image.SCALE_AREA_AVERAGING), 0, 0, null);
            dibujo.dispose();
            var png = new ByteArrayOutputStream();
            ImageIO.write(copia, "png", png);
            imagenes.add(png.toByteArray());
        }
        // Formato ICO: encabezado, un renglón de 16 bytes por medida y después las imágenes PNG.
        int posicion = 6 + 16 * LADOS.length;
        var salida = ByteBuffer.allocate(posicion + imagenes.stream().mapToInt(i -> i.length).sum())
                .order(ByteOrder.LITTLE_ENDIAN);
        salida.putShort((short) 0).putShort((short) 1).putShort((short) LADOS.length);
        for (int i = 0; i < LADOS.length; i++) {
            byte medida = (byte) LADOS[i]; // 256 se escribe como 0.
            salida.put(medida).put(medida).putShort((short) 0).putShort((short) 1).putShort((short) 32)
                    .putInt(imagenes.get(i).length).putInt(posicion);
            posicion += imagenes.get(i).length;
        }
        imagenes.forEach(salida::put);
        return salida.array();
    }
}
