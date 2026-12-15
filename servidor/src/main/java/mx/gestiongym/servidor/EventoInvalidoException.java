package mx.gestiongym.servidor;

class EventoInvalidoException extends RuntimeException {

    EventoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
