package mx.gestiongym.dominio;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Vigencia de una membresía. El día en que vence todavía se puede entrar.
 * El día de corte recuerda el 29, 30 o 31 original después de pasar por un mes más corto.
 */
public record Periodo(LocalDate inicio, LocalDate vence, int diaCorte) {

    /** Si la anterior sigue vigente, continúa donde termina; si no hay o ya venció, empieza hoy. */
    public static Periodo siguiente(Periodo anterior, LocalDate hoy, Duracion duracion) {
        boolean continua = anterior != null && !anterior.vence.isBefore(hoy);
        LocalDate inicio = continua ? anterior.vence : hoy;
        if (duracion.meses() == 0) {
            LocalDate vence = inicio.plusDays(duracion.dias());
            return new Periodo(inicio, vence, vence.getDayOfMonth());
        }
        int dia = continua ? anterior.diaCorte : hoy.getDayOfMonth();
        YearMonth mes = YearMonth.from(inicio).plusMonths(duracion.meses());
        return new Periodo(inicio, mes.atDay(Math.min(dia, mes.lengthOfMonth())), dia);
    }
}
