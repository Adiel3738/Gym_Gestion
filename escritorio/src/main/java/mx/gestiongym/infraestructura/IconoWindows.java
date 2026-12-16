package mx.gestiongym.infraestructura;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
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
        actualizarEscritorio();
    }

    /** Windows recuerda los iconos. Este aviso hace que el escritorio y la barra de tareas los vuelvan a leer. */
    private static void actualizarEscritorio() throws IOException {
        int cambioGeneral = 0x08000000; // SHCNE_ASSOCCHANGED: con uno solo del archivo, el escritorio no se entera.
        int esperar = 0x1000; // SHCNF_FLUSH
        try (Arena memoria = Arena.ofConfined()) {
            var funcion = SymbolLookup.libraryLookup("shell32", memoria).find("SHChangeNotify").orElseThrow();
            Linker.nativeLinker().downcallHandle(funcion, FunctionDescriptor.ofVoid(ValueLayout.JAVA_INT,
                    ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS))
                    .invokeExact(cambioGeneral, esperar, MemorySegment.NULL, MemorySegment.NULL);
        } catch (Throwable e) {
            throw new IOException("Windows no actualizó los iconos", e);
        }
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
