package mx.gestiongym.infraestructura.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import mx.gestiongym.aplicacion.Cifrador;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/** Argon2id. Los parámetros se guardan junto al hash para poder reforzarlos después. */
public class CifradorArgon2 implements Cifrador {

    private static final int MEMORIA_KB = 19_456;
    private static final int VUELTAS = 2;
    private static final int HILOS = 1;

    private final SecureRandom azar = new SecureRandom();

    @Override
    public String cifrar(String secreto) {
        byte[] sal = new byte[16];
        azar.nextBytes(sal);
        var base64 = Base64.getEncoder().withoutPadding();
        return "argon2id$" + MEMORIA_KB + "$" + VUELTAS + "$" + HILOS + "$" + base64.encodeToString(sal) + "$"
                + base64.encodeToString(calcular(secreto, sal, MEMORIA_KB, VUELTAS, HILOS, 32));
    }

    @Override
    public boolean coincide(String secreto, String hash) {
        String[] p = hash.split("\\$");
        if (p.length != 6 || !p[0].equals("argon2id")) {
            throw new IllegalArgumentException("Formato de hash desconocido");
        }
        byte[] esperado = Base64.getDecoder().decode(p[5]);
        byte[] obtenido = calcular(secreto, Base64.getDecoder().decode(p[4]), Integer.parseInt(p[1]),
                Integer.parseInt(p[2]), Integer.parseInt(p[3]), esperado.length);
        return MessageDigest.isEqual(esperado, obtenido);
    }

    private static byte[] calcular(String secreto, byte[] sal, int memoria, int vueltas, int hilos, int largo) {
        var generador = new Argon2BytesGenerator();
        generador.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memoria).withIterations(vueltas).withParallelism(hilos).withSalt(sal).build());
        byte[] hash = new byte[largo];
        generador.generateBytes(secreto.getBytes(StandardCharsets.UTF_8), hash);
        return hash;
    }
}
