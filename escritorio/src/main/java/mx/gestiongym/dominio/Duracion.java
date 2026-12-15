package mx.gestiongym.dominio;

import java.time.Period;

/** De menor a mayor; en ese orden se muestran. */
public enum Duracion {
    UNA_SEMANA("1 semana", Period.ofDays(7)),
    UNA_QUINCENA("1 quincena (15 días)", Period.ofDays(15)),
    UN_MES("1 mes", Period.ofMonths(1)),
    DOS_MESES("2 meses", Period.ofMonths(2)),
    TRES_MESES("3 meses", Period.ofMonths(3)),
    SEIS_MESES("6 meses", Period.ofMonths(6)),
    UN_ANO("1 año", Period.ofMonths(12));

    private final String nombre;
    private final Period tiempo;

    Duracion(String nombre, Period tiempo) {
        this.nombre = nombre;
        this.tiempo = tiempo;
    }

    int dias() {
        return tiempo.getDays();
    }

    int meses() {
        return tiempo.getMonths();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
