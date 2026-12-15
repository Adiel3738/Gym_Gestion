package mx.gestiongym.infraestructura;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class IconoWindowsTest {

    @Test
    void incluyeCadaMedidaConSuImagen() throws Exception {
        int[] rojo = new int[260 * 260];
        Arrays.fill(rojo, 0xFFFF0000);
        byte[] icono = IconoWindows.crear(rojo, 260);
        var datos = ByteBuffer.wrap(icono).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(1, datos.getShort(2));
        assertEquals(6, datos.getShort(4));
        for (int i = 0; i < 6; i++) {
            int renglon = 6 + 16 * i;
            int medida = icono[renglon] == 0 ? 256 : icono[renglon];
            var imagen = ImageIO.read(new ByteArrayInputStream(icono, datos.getInt(renglon + 12),
                    datos.getInt(renglon + 8)));
            assertEquals(medida, imagen.getWidth());
            assertEquals(0xFFFF0000, imagen.getRGB(medida / 2, medida / 2));
        }
    }
}
