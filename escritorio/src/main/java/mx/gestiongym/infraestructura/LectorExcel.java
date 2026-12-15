package mx.gestiongym.infraestructura;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import mx.gestiongym.aplicacion.LectorArchivo;
import mx.gestiongym.dominio.ValidacionException;

/** Lee la primera hoja con datos de un .xlsx, que es un zip con archivos XML, o un .csv. */
public class LectorExcel implements LectorArchivo {

    private static final int MAX_ARCHIVO = 20 * 1024 * 1024;
    private static final int MAX_EXTRAIDO = 100 * 1024 * 1024;
    private static final int MAX_COLUMNAS = 200;
    /** Formatos de fecha que trae Excel; los demás se reconocen por su código. */
    private static final Set<Integer> FECHAS = Set.of(14, 15, 16, 17, 22);

    private static final XMLInputFactory XML = XMLInputFactory.newFactory();

    static {
        XML.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        XML.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        XML.setProperty(XMLInputFactory.IS_COALESCING, true);
    }

    @Override
    public Contenido leer(Path archivo) {
        String nombre = archivo.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            if (Files.size(archivo) > MAX_ARCHIVO) {
                throw demasiadoGrande();
            }
            byte[] bytes = Files.readAllBytes(archivo);
            if (nombre.endsWith(".csv") || nombre.endsWith(".txt")) {
                return new Contenido(null, csv(texto(bytes)));
            }
            if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
                throw new ValidacionException("Este archivo no se puede leer. Ábrelo en Excel y usa "
                        + "«Guardar como → Libro de Excel (.xlsx)». Si tiene contraseña, quítasela antes.");
            }
            return excel(bytes);
        } catch (ValidacionException e) {
            throw e;
        } catch (java.nio.file.FileSystemException e) {
            throw new ValidacionException(
                    "No se pudo abrir el archivo. Si está abierto en Excel, ciérralo e inténtalo otra vez.");
        } catch (IOException | XMLStreamException | RuntimeException e) {
            System.getLogger("gestiongym").log(System.Logger.Level.WARNING, "No se pudo leer el Excel", e);
            throw new ValidacionException("No se pudo leer el archivo. Copia la lista desde Excel y pégala aquí.");
        }
    }

    private static ValidacionException demasiadoGrande() {
        return new ValidacionException("El archivo es demasiado grande. Deja solo la lista de socios.");
    }

    private static Contenido excel(byte[] bytes) throws IOException, XMLStreamException {
        Map<String, byte[]> partes = extraer(bytes);
        if (!partes.containsKey("xl/workbook.xml")) {
            throw new ValidacionException("Este archivo no es una hoja de Excel.");
        }
        Map<String, String> destinos = new HashMap<>();
        recorrer(partes.get("xl/_rels/workbook.xml.rels"), x -> {
            if (x.getLocalName().equals("Relationship")) {
                String destino = x.getAttributeValue(null, "Target");
                destinos.put(x.getAttributeValue(null, "Id"),
                        destino.startsWith("/") ? destino.substring(1) : "xl/" + destino);
            }
        });
        Map<String, String> hojas = new LinkedHashMap<>();
        boolean[] desde1904 = {false};
        recorrer(partes.get("xl/workbook.xml"), x -> {
            if (x.getLocalName().equals("workbookPr")) {
                String valor = x.getAttributeValue(null, "date1904");
                desde1904[0] = "1".equals(valor) || "true".equals(valor);
            } else if (x.getLocalName().equals("sheet")
                    && !String.valueOf(x.getAttributeValue(null, "state")).toLowerCase(Locale.ROOT).contains("hidden")) {
                for (int i = 0; i < x.getAttributeCount(); i++) {
                    if (x.getAttributeLocalName(i).equals("id") && x.getAttributeNamespace(i) != null) {
                        hojas.put(x.getAttributeValue(null, "name"), destinos.get(x.getAttributeValue(i)));
                    }
                }
            }
        });
        List<String> textos = new ArrayList<>();
        recorrer(partes.get("xl/sharedStrings.xml"), x -> {
            if (x.getLocalName().equals("si")) {
                textos.add(textoDentro(x));
            }
        });
        Set<Integer> fechas = estilosDeFecha(partes.get("xl/styles.xml"));
        LocalDate origen = desde1904[0] ? LocalDate.of(1904, 1, 1) : LocalDate.of(1899, 12, 30);
        for (var hoja : hojas.entrySet()) {
            byte[] parte = partes.get(hoja.getValue());
            String contenido = parte == null ? "" : hoja(parte, textos, fechas, origen);
            if (!contenido.isBlank()) {
                return new Contenido(hoja.getKey(), contenido);
            }
        }
        throw new ValidacionException("El archivo no tiene datos.");
    }

    /** Solo las partes que se usan y con un límite, por si el archivo está hecho para llenar la memoria. */
    private static Map<String, byte[]> extraer(byte[] bytes) throws IOException {
        Map<String, byte[]> partes = new HashMap<>();
        int disponible = MAX_EXTRAIDO;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var parte = zip.getNextEntry(); parte != null; parte = zip.getNextEntry()) {
                if (parte.getName().matches("xl/(workbook|sharedStrings|styles)\\.xml|xl/_rels/workbook\\.xml\\.rels"
                        + "|xl/worksheets/[^/]+\\.xml")) {
                    byte[] datos = zip.readNBytes(disponible + 1);
                    disponible -= datos.length;
                    if (disponible < 0) {
                        throw demasiadoGrande();
                    }
                    partes.put(parte.getName(), datos);
                }
            }
        }
        return partes;
    }

    @FunctionalInterface
    private interface Elemento {
        void abrir(XMLStreamReader x) throws XMLStreamException;
    }

    private static void recorrer(byte[] parte, Elemento alAbrir) throws XMLStreamException {
        if (parte == null) {
            return;
        }
        XMLStreamReader x = XML.createXMLStreamReader(new ByteArrayInputStream(parte));
        while (x.hasNext()) {
            if (x.next() == XMLStreamConstants.START_ELEMENT) {
                alAbrir.abrir(x);
            }
        }
    }

    /** Une el texto de un elemento, que puede venir en pedazos con distinto formato. Omite las guías fonéticas. */
    private static String textoDentro(XMLStreamReader x) throws XMLStreamException {
        String fin = x.getLocalName();
        StringBuilder texto = new StringBuilder();
        boolean guia = false;
        while (x.hasNext()) {
            int evento = x.next();
            if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("rPh")) {
                guia = true;
            } else if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("t") && !guia) {
                texto.append(x.getElementText());
            } else if (evento == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals("rPh")) {
                guia = false;
            } else if (evento == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals(fin)) {
                break;
            }
        }
        return texto.toString();
    }

    private static Set<Integer> estilosDeFecha(byte[] parte) throws XMLStreamException {
        Set<Integer> formatos = new HashSet<>(FECHAS);
        Set<Integer> estilos = new HashSet<>();
        boolean[] enCeldas = {false};
        int[] indice = {0};
        recorrer(parte, x -> {
            switch (x.getLocalName()) {
                case "numFmt" -> {
                    String codigo = x.getAttributeValue(null, "formatCode")
                            .replaceAll("\"[^\"]*\"|\\[[^\\]]*\\]|\\\\.", "").toLowerCase(Locale.ROOT);
                    if (codigo.contains("d") || codigo.contains("yy")) {
                        formatos.add(Integer.valueOf(x.getAttributeValue(null, "numFmtId")));
                    }
                }
                case "cellStyleXfs", "cellStyles", "dxfs" -> enCeldas[0] = false;
                case "cellXfs" -> enCeldas[0] = true;
                case "xf" -> {
                    if (enCeldas[0]) {
                        String formato = x.getAttributeValue(null, "numFmtId");
                        if (formato != null && formatos.contains(Integer.valueOf(formato))) {
                            estilos.add(indice[0]);
                        }
                        indice[0]++;
                    }
                }
                default -> { }
            }
        });
        return estilos;
    }

    private static String hoja(byte[] parte, List<String> textos, Set<Integer> fechas, LocalDate origen)
            throws XMLStreamException {
        StringBuilder salida = new StringBuilder();
        List<String> fila = new ArrayList<>();
        int siguiente = 0;
        int renglon = 0;
        int escritos = 0;
        XMLStreamReader x = XML.createXMLStreamReader(new ByteArrayInputStream(parte));
        while (x.hasNext()) {
            int evento = x.next();
            if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("row")) {
                String numero = x.getAttributeValue(null, "r");
                renglon = numero == null ? renglon + 1 : Integer.parseInt(numero);
            } else if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("c")) {
                String referencia = x.getAttributeValue(null, "r");
                int columna = referencia == null ? siguiente : columna(referencia);
                siguiente = columna + 1;
                String valor = limpiar(celda(x, textos, fechas, origen));
                if (columna < MAX_COLUMNAS && !valor.isEmpty()) {
                    while (fila.size() <= columna) {
                        fila.add("");
                    }
                    fila.set(columna, valor);
                }
            } else if (evento == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals("row")) {
                if (!fila.isEmpty()) {
                    // Deja los renglones vacíos, para que la numeración sea la misma que en Excel.
                    salida.append("\n".repeat(Math.clamp(renglon - escritos - 1, 0, 1000)));
                    escritos = Math.max(renglon, escritos + 1);
                    salida.append(String.join("\t", fila)).append('\n');
                    fila.clear();
                }
                siguiente = 0;
            }
        }
        return salida.toString();
    }

    /** «AB12» está en la columna 27, contando desde cero. */
    private static int columna(String referencia) {
        int columna = 0;
        for (int i = 0; i < referencia.length() && Character.isLetter(referencia.charAt(i)); i++) {
            columna = columna * 26 + Character.toUpperCase(referencia.charAt(i)) - 'A' + 1;
        }
        return columna - 1;
    }

    private static String celda(XMLStreamReader x, List<String> textos, Set<Integer> fechas, LocalDate origen)
            throws XMLStreamException {
        String tipo = x.getAttributeValue(null, "t");
        String estilo = x.getAttributeValue(null, "s");
        String valor = "";
        while (x.hasNext()) {
            int evento = x.next();
            if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("v")) {
                valor = x.getElementText();
            } else if (evento == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("is")) {
                valor = textoDentro(x);
            } else if (evento == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals("c")) {
                break;
            }
        }
        if (valor.isBlank() || "e".equals(tipo)) {
            return "";
        }
        if ("s".equals(tipo)) {
            return textos.get(Integer.parseInt(valor));
        }
        if (tipo != null && !"n".equals(tipo)) {
            return "d".equals(tipo) && valor.length() > 10 ? valor.substring(0, 10) : valor;
        }
        BigDecimal numero = new BigDecimal(valor.strip());
        if (estilo != null && fechas.contains(Integer.valueOf(estilo))) {
            return origen.plusDays(numero.longValue()).toString();
        }
        return numero.stripTrailingZeros().toPlainString(); // Un teléfono puede venir como 5.512345678E9.
    }

    private static String limpiar(String valor) {
        return valor.replaceAll("[\\t\\r\\n]+", " ").strip();
    }

    /** Excel guarda los .csv en español con la codificación de Windows; otros programas usan UTF-8. */
    private static String texto(byte[] bytes) {
        try {
            String texto = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return texto.startsWith("﻿") ? texto.substring(1) : texto;
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    private static String csv(String texto) {
        String primera = texto.lines().filter(l -> !l.isBlank()).findFirst().orElse("");
        char separador = primera.indexOf('\t') >= 0 ? '\t' : primera.indexOf(';') >= 0 ? ';' : ',';
        List<List<String>> filas = new ArrayList<>(List.of(new ArrayList<>()));
        StringBuilder celda = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '"') {
                if (comillas && i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                    celda.append('"');
                    i++;
                } else {
                    comillas = !comillas;
                }
            } else if (!comillas && (c == separador || c == '\n')) {
                filas.getLast().add(limpiar(celda.toString()));
                celda.setLength(0);
                if (c == '\n') {
                    filas.add(new ArrayList<>());
                }
            } else {
                celda.append(c);
            }
        }
        filas.getLast().add(limpiar(celda.toString()));
        return filas.stream().map(f -> String.join("\t", f)).collect(Collectors.joining("\n"));
    }
}
