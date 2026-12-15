package mx.gestiongym.aplicacion;

/** Protege contraseñas de forma que no se puedan leer de vuelta. */
public interface Cifrador {

    String cifrar(String secreto);

    boolean coincide(String secreto, String hash);
}
