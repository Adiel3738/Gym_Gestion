package mx.gestiongym.aplicacion;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import mx.gestiongym.dominio.Texto;

/**
 * Entiende listas de socios escritas por personas: una tabla con encabezados, como la de Excel, o renglones libres,
 * como los de WhatsApp. No decide qué se guarda; lo dudoso queda en los avisos.
 */
final class ListaSocios {

    /** Lo que se pudo leer de un renglón. El error impide importarlo. */
    static final class Leido {
        final int linea;
        String nombre = "";
        String telefono;
        String correo;
        Integer numero;
        LocalDate vence;
        final List<String> notas = new ArrayList<>();
        final List<String> avisos = new ArrayList<>();
        String error;

        private Leido(int linea) {
            this.linea = linea;
        }

        private void falla(String motivo) {
            error = error == null ? motivo : error;
        }
    }

    private enum Columna {
        NUMERO("numero|num|no|n|id|#|numero de socio|num socio|no socio|no de socio|numero socio|clave|clave de socio"),
        NOMBRE("nombre|nombres|nombre completo|nombre del socio|socio|cliente|alumno|miembro|nombre y apellido"
                + "|nombre y apellidos"),
        APELLIDO("apellido|apellidos|apellido paterno|apellido materno|paterno|materno"),
        TELEFONO("telefono|tel|celular|cel|whatsapp|movil|numero de telefono|telefono celular|contacto"),
        CORREO("correo|email|e-mail|mail|correo electronico"),
        VENCE("pagado hasta|vence|vencimiento|fecha de vencimiento|fecha vencimiento|vigencia|vigente hasta|hasta"
                + "|fin|fecha fin|fecha de fin|termina|proximo pago|fecha de proximo pago"),
        PLAN("plan|membresia|paquete|mensualidad|tipo de membresia"),
        NOTAS("observaciones|observacion|notas|nota|comentarios|comentario");

        private final List<String> nombres;

        Columna(String nombres) {
            this.nombres = List.of(nombres.split("\\|"));
        }

        private static Columna de(String encabezado) {
            String limpio = Texto.normalizar(encabezado).replaceAll("[.:*]+", "").strip();
            for (Columna columna : values()) {
                if (columna.nombres.contains(limpio)) {
                    return columna;
                }
            }
            return null;
        }
    }

    private static final String MESES = "enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre"
            + "|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sept|sep|set|oct|nov|dic";
    private static final List<String> MES = List.of("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep",
            "oct", "nov", "dic");
    private static final int LETRAS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

    /** Año, mes y día; día, mes y año; día y mes con letra; o día y mes sin año. */
    private static final Pattern FECHA = Pattern.compile("(?<![\\d/.-])(?:(\\d{4})-(\\d{1,2})-(\\d{1,2})"
            + "|(\\d{1,2})([/.-])(\\d{1,2})\\5(\\d{4}|\\d{2})"
            + "|(\\d{1,2})(?:\\s+de\\s+|\\s+|[/-])(" + MESES + ")\\b\\.?"
            + "(?:(?:\\s+del?\\s+|[/-])(\\d{4}|\\d{2})\\b|\\s+(20\\d{2})\\b)?"
            + "|(\\d{1,2})/(\\d{1,2}))(?![\\d/]|-\\d)", LETRAS);
    private static final Pattern CORREO = Pattern.compile("[^@\\s,;|<>()]+@[^@\\s,;|<>()]+\\.[^@\\s,;|<>()]+");
    private static final Pattern TELEFONO = Pattern.compile("(?<!\\d)\\+?\\(?\\d(?:[ ().-]{0,2}\\d){9,14}(?!\\d)");

    /** Lo que WhatsApp agrega al copiar o exportar mensajes: fecha, hora y quién lo escribió. */
    private static final Pattern MENSAJE = Pattern.compile("^\\s*(?:\\[[^\\]]*\\d:\\d\\d[^\\]]*\\]\\s*[^:]{1,60}:"
            + "|\\d{1,2}/\\d{1,2}/\\d{2,4},?\\s+\\d{1,2}:\\d\\d[^-]{0,12}-\\s*[^:]{1,60}:)\\s*");
    private static final Pattern VINETA = Pattern.compile("^[\\s\\p{So}\\p{Cf}\\uFE0F•·*>✓-]+");
    private static final Pattern ENUMERACION = Pattern.compile("^#?\\d{1,4}\\s*[.):-](?=\\s|\\p{L})\\s*");
    private static final Pattern PALABRAS = Pattern.compile("\\b(?:tel[eé]fono|tel|celular|cel|whatsapp|whats|correo|email"
            + "|(?:vence|vencimiento|vigente|vigencia|pagad[oa]|pag[oó]|paga)(?:\\s+hasta)?(?:\\s+el|\\s+al)?(?:\\s+d[ií]a)?"
            + "|hasta(?:\\s+el)?(?:\\s+d[ií]a)?)\\b\\s*[.:]?", LETRAS);
    private static final Pattern DIA_DE_PAGO = Pattern.compile("\\bpag(?:[oó]|ad[oa])\\b(?!\\s+(?:hasta|al)\\b)", LETRAS);
    private static final Pattern SIN_FECHA =
            Pattern.compile("-+|—|n/?a|no|ningun[oa]|no pagado|vencid[oa]|pendiente|debe");

    /** Huellas de un archivo convertido sin respetar los acentos: «L?pez», «L\uFFFDpez» o «LÃ³pez». */
    private static final Pattern DANADO = Pattern.compile("[?\\uFFFD]|[ÃÂ][\\u0080-\\u00BF\\u0192\\u2018-\\u201D]");

    private final LocalDate hoy;

    private ListaSocios(LocalDate hoy) {
        this.hoy = hoy;
    }

    static List<Leido> leer(String texto, LocalDate hoy) {
        return new ListaSocios(hoy).leer(texto.replace('\u00A0', ' ').replace('\u202F', ' ').split("\\R", -1));
    }

    private List<Leido> leer(String[] lineas) {
        int revisadas = 0;
        for (int i = 0; i < lineas.length && revisadas < 10; i++) {
            if (lineas[i].isBlank()) {
                continue;
            }
            revisadas++;
            for (String separador : new String[] {"\t", ";", ",", "|"}) {
                Map<Columna, List<Integer>> columnas = encabezados(celdas(lineas[i], separador));
                if (columnas.containsKey(Columna.NOMBRE)) {
                    return tabla(lineas, i, separador, columnas);
                }
            }
        }
        return libres(lineas);
    }

    private static String[] celdas(String linea, String separador) {
        return linea.split(Pattern.quote(separador), -1);
    }

    private static Map<Columna, List<Integer>> encabezados(String[] celdas) {
        Map<Columna, List<Integer>> columnas = new EnumMap<>(Columna.class);
        for (int i = 0; i < celdas.length; i++) {
            Columna columna = Columna.de(celdas[i]);
            if (columna != null) {
                columnas.computeIfAbsent(columna, c -> new ArrayList<>()).add(i);
            }
        }
        return columnas;
    }

    private List<Leido> tabla(String[] lineas, int titulos, String separador, Map<Columna, List<Integer>> columnas) {
        String[] encabezados = celdas(lineas[titulos], separador);
        List<Leido> leidos = new ArrayList<>();
        for (int i = titulos + 1; i < lineas.length; i++) {
            if (lineas[i].replace(separador, "").isBlank()) {
                continue;
            }
            String[] celdas = celdas(lineas[i], separador);
            Leido l = new Leido(i + 1);
            l.nombre = (valor(celdas, columnas, Columna.NOMBRE) + " " + valor(celdas, columnas, Columna.APELLIDO))
                    .strip().replaceAll("\\s+", " ");
            String numero = valor(celdas, columnas, Columna.NUMERO);
            if (numero.matches("0*[1-9]\\d{0,8}")) {
                l.numero = Integer.valueOf(numero);
            } else if (!numero.isEmpty()) {
                l.avisos.add("Número de socio «" + numero + "» no válido; se le asignará otro");
            }
            leerTelefono(l, valor(celdas, columnas, Columna.TELEFONO));
            String correo = valor(celdas, columnas, Columna.CORREO);
            if (CORREO.matcher(correo).matches()) {
                l.correo = correo;
            } else if (!correo.isEmpty()) {
                l.avisos.add("El correo no es válido; quedará en observaciones");
                l.notas.add("Correo: " + correo);
            }
            String vence = valor(celdas, columnas, Columna.VENCE);
            if (!vence.isEmpty() && !SIN_FECHA.matcher(Texto.normalizar(vence)).matches()) {
                leerFecha(l, vence);
            }
            String plan = valor(celdas, columnas, Columna.PLAN);
            if (!plan.isEmpty()) {
                l.notas.add("Plan: " + plan);
            }
            String notas = valor(celdas, columnas, Columna.NOTAS);
            if (!notas.isEmpty()) {
                l.notas.add(notas);
            }
            // Lo que no se reconoce, como «Fecha de pago», se conserva con su título.
            for (int c = 0; c < Math.min(celdas.length, encabezados.length); c++) {
                if (!encabezados[c].isBlank() && !celdas[c].isBlank() && Columna.de(encabezados[c]) == null) {
                    l.notas.add(encabezados[c].strip() + ": " + celdas[c].strip());
                }
            }
            leidos.add(revisarNombre(l));
        }
        return leidos;
    }

    /** Une las columnas del mismo tipo; por ejemplo, apellido paterno y materno. */
    private static String valor(String[] celdas, Map<Columna, List<Integer>> columnas, Columna columna) {
        StringBuilder valor = new StringBuilder();
        for (int i : columnas.getOrDefault(columna, List.of())) {
            if (i < celdas.length && !celdas[i].isBlank()) {
                valor.append(valor.isEmpty() ? "" : " ").append(celdas[i].strip());
            }
        }
        return valor.toString();
    }

    private static void leerTelefono(Leido l, String texto) {
        if (texto.isEmpty()) {
            return;
        }
        var m = TELEFONO.matcher(texto);
        if (m.find()) {
            l.telefono = m.group().strip();
            String resto = (texto.substring(0, m.start()) + texto.substring(m.end())).replaceAll("^\\W+|\\W+$", "");
            if (!resto.isEmpty()) {
                l.notas.add("Otro teléfono: " + resto);
            }
        } else {
            l.avisos.add("El teléfono no tiene 10 dígitos; quedará en observaciones");
            l.notas.add("Teléfono: " + texto);
        }
    }

    private void leerFecha(Leido l, String texto) {
        if (texto.matches("\\d{5}")) { // Excel guarda las fechas como días contados desde 1900.
            l.vence = LocalDate.of(1899, 12, 30).plusDays(Integer.parseInt(texto));
            revisarFecha(l);
            return;
        }
        var fechas = FECHA.matcher(texto).results().toList();
        if (fechas.isEmpty()) {
            l.falla("No entiendo la fecha «" + texto + "». Escríbela como día/mes/año");
        } else {
            usarFechas(l, fechas);
        }
    }

    private void usarFechas(Leido l, List<MatchResult> fechas) {
        for (MatchResult f : fechas) {
            try {
                LocalDate fecha = fecha(l, f);
                l.vence = l.vence == null || fecha.isAfter(l.vence) ? fecha : l.vence;
            } catch (DateTimeException e) {
                l.falla("La fecha «" + f.group().strip() + "» no existe. Escríbela como día/mes/año");
                return;
            }
        }
        if (fechas.size() > 1) {
            l.avisos.add("Hay varias fechas; se usará la última");
        }
        revisarFecha(l);
    }

    private void revisarFecha(Leido l) {
        if (l.vence.getYear() < 2000 || l.vence.isAfter(hoy.plusYears(3))) {
            l.falla("Revisa el año de la fecha");
        }
    }

    private LocalDate fecha(Leido l, MatchResult f) {
        if (f.group(1) != null) {
            return LocalDate.of(entero(f, 1), entero(f, 2), entero(f, 3));
        }
        if (f.group(4) != null) {
            return LocalDate.of(anio(f.group(7)), entero(f, 6), entero(f, 4));
        }
        boolean conLetra = f.group(8) != null;
        int dia = entero(f, conLetra ? 8 : 12);
        int mes = conLetra ? MES.indexOf(Texto.normalizar(f.group(9)).replace("set", "sep").substring(0, 3)) + 1
                : entero(f, 13);
        String anio = conLetra ? f.group(10) != null ? f.group(10) : f.group(11) : null;
        if (anio != null) {
            return LocalDate.of(anio(anio), mes, dia);
        }
        // Sin año se elige la fecha más cercana a hoy.
        LocalDate cercana = null;
        for (int a = hoy.getYear() - 1; a <= hoy.getYear() + 1; a++) {
            LocalDate fecha = LocalDate.of(a, mes, mes == 2 && dia == 29 ? 28 : dia);
            if (cercana == null || Math.abs(fecha.toEpochDay() - hoy.toEpochDay())
                    < Math.abs(cercana.toEpochDay() - hoy.toEpochDay())) {
                cercana = fecha;
            }
        }
        l.avisos.add("La fecha no tenía año; se usará " + cercana.getYear());
        return cercana;
    }

    private static int entero(MatchResult f, int grupo) {
        return Integer.parseInt(f.group(grupo));
    }

    private static int anio(String texto) {
        return Integer.parseInt(texto) + (texto.length() == 2 ? 2000 : 0);
    }

    private List<Leido> libres(String[] lineas) {
        List<Leido> leidos = new ArrayList<>();
        Leido anterior = null;
        for (int i = 0; i < lineas.length; i++) {
            String linea = MENSAJE.matcher(lineas[i]).replaceFirst("");
            linea = ENUMERACION.matcher(VINETA.matcher(linea).replaceFirst("")).replaceFirst("").strip();
            if (linea.isEmpty()) {
                anterior = null;
                continue;
            }
            Leido l = libre(i + 1, linea);
            if (l.nombre.isEmpty() && anterior != null && completa(anterior, l)) {
                continue; // El teléfono o la fecha venían en el renglón siguiente al nombre.
            }
            leidos.add(l);
            anterior = l;
        }
        leidos.forEach(ListaSocios::revisarNombre);
        return leidos;
    }

    private Leido libre(int numeroLinea, String linea) {
        Leido l = new Leido(numeroLinea);
        if (linea.endsWith(":")) {
            l.nombre = linea;
            l.falla("Parece un título, no un socio");
            return l;
        }
        String resto = linea;
        var correo = CORREO.matcher(resto);
        if (correo.find()) {
            l.correo = correo.group();
            resto = correo.replaceFirst("|");
        }
        var fechas = FECHA.matcher(resto).results().toList();
        if (!fechas.isEmpty()) {
            usarFechas(l, fechas);
            if (DIA_DE_PAGO.matcher(resto).find()) {
                l.avisos.add("Confirma que la fecha sea hasta cuándo está pagado, no el día en que pagó");
            }
            resto = FECHA.matcher(resto).replaceAll("|");
        }
        var telefonos = TELEFONO.matcher(resto).results().map(m -> m.group().strip()).toList();
        if (!telefonos.isEmpty()) {
            l.telefono = telefonos.getFirst();
            telefonos.stream().skip(1).forEach(t -> l.notas.add("Otro teléfono: " + t));
            resto = TELEFONO.matcher(resto).replaceAll("|");
        }
        resto = PALABRAS.matcher(resto).replaceAll("|");
        for (String parte : resto.split("[|\\t,;]|\\s[-–—]\\s")) {
            String limpia = parte.replaceAll("^[^\\p{L}\\p{N}$]+|[^\\p{L}\\p{N}.)]+$", "").replaceAll("\\s+", " ");
            if (limpia.isEmpty()) {
                continue;
            }
            if (l.nombre.isEmpty() && limpia.matches(".*\\p{L}.*")) {
                l.nombre = limpia;
            } else if (!l.nombre.isEmpty() || !limpia.matches("\\d{1,6}")) {
                l.notas.add(limpia);
            }
        }
        return l;
    }

    private static boolean completa(Leido a, Leido b) {
        if (a.error != null || a.telefono != null && b.telefono != null || a.correo != null && b.correo != null
                || a.vence != null && b.vence != null) {
            return false;
        }
        a.telefono = a.telefono == null ? b.telefono : a.telefono;
        a.correo = a.correo == null ? b.correo : a.correo;
        a.vence = a.vence == null ? b.vence : a.vence;
        a.notas.addAll(b.notas);
        a.avisos.addAll(b.avisos);
        a.error = b.error;
        return true;
    }

    private static Leido revisarNombre(Leido l) {
        if (!l.nombre.matches(".*\\p{L}.*")) {
            l.falla("No encontré el nombre");
        } else if (l.nombre.matches(".*\\d.*")) {
            l.avisos.add("El nombre tiene números");
        }
        if (DANADO.matcher(l.nombre).find()) {
            l.avisos.add("Nombre con acentos dañados; corrígelo en la lista");
        }
        return l;
    }
}
