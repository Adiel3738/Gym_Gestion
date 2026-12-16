package mx.gestiongym.presentacion;

import java.util.Map;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;

/** Icono de línea de 24 x 24; toma su color del CSS. Uso en FXML: {@code <Icono nombre="socios"/>}. */
public class Icono extends Region {

    private static final Map<String, String> TRAZOS = Map.ofEntries(
            Map.entry("marca", "M3 10v4 M6 7v10 M18 7v10 M21 10v4 M6 12h12"),
            Map.entry("inicio", "M3 11l9-8 9 8 M5 9.5V21h14V9.5 M10 21v-6h4v6"),
            Map.entry("socios", "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M2 21v-2a4 4 0 0 1 4-4h6a4 4 0 0 1 4 4v2 M16 3.5a4 4 0 0 1 0 7.3 M22 21v-2a4 4 0 0 0-3-3.8"),
            Map.entry("socio-nuevo", "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M2 21v-2a4 4 0 0 1 4-4h6a4 4 0 0 1 4 4v2 M19 8v6 M16 11h6"),
            Map.entry("membresias", "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M2 10h20 M6 15h3"),
            Map.entry("visitas", "M14 3h5a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1h-5 M3 12h11 M10 8l4 4-4 4"),
            Map.entry("pagos", "M4 6a8 3 0 1 0 16 0 8 3 0 1 0-16 0z M4 6v6c0 1.7 3.6 3 8 3s8-1.3 8-3V6 M4 12v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6"),
            Map.entry("reportes", "M4 13h4v8H4z M10 8h4v13h-4z M16 3h4v18h-4z"),
            Map.entry("configuracion", "M4 6h9 M17 6h3 M4 12h3 M11 12h9 M4 18h7 M15 18h5 M13 6a2 2 0 1 0 4 0 2 2 0 1 0-4 0z M7 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0z M11 18a2 2 0 1 0 4 0 2 2 0 1 0-4 0z"),
            Map.entry("calendario", "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M3 10h18 M8 3v4 M16 3v4"),
            Map.entry("buscar", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z M20.5 20.5L16 16"),
            Map.entry("reloj", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z M12 7v5l3 2"),
            Map.entry("empleados", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M4 21v-1a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v1"),
            Map.entry("bitacora", "M6 3h9l4 4v14H6z M15 3v4h4 M9 12h7 M9 16h7"),
            Map.entry("ver", "M2 12c2.5-4.5 6-7 10-7s7.5 2.5 10 7c-2.5 4.5-6 7-10 7s-7.5-2.5-10-7z M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0z"),
            Map.entry("ocultar", "M2 12c2.5-4.5 6-7 10-7s7.5 2.5 10 7c-2.5 4.5-6 7-10 7s-7.5-2.5-10-7z M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0z M4 20L20 4"),
            Map.entry("campana", "M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7z M10 20a2 2 0 0 0 4 0"),
            Map.entry("copia", "M4 4h12l4 4v12H4z M8 4v5h7V4 M8 20v-6h8v6"),
            Map.entry("carpeta", "M3 6a1 1 0 0 1 1-1h5l2 3h9a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z"),
            Map.entry("nube", "M7 19a5 5 0 0 1-.5-10A6 6 0 0 1 18 10a4.5 4.5 0 0 1 0 9 M12 20v-8 M9 15l3-3 3 3"),
            Map.entry("tema", "M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z"));

    private final SVGPath trazo = new SVGPath();
    private String nombre;

    public Icono() {
        getStyleClass().add("icono");
        trazo.getStyleClass().add("trazo");
        trazo.setManaged(false);
        getChildren().add(trazo);
        setMinSize(24, 24);
        setPrefSize(24, 24);
        setMaxSize(24, 24);
        setMouseTransparent(true);
    }

    public Icono(String nombre) {
        this();
        setNombre(nombre);
    }

    public String getNombre() {
        return nombre;
    }

    public final void setNombre(String nombre) {
        String contenido = TRAZOS.get(nombre);
        if (contenido == null) {
            throw new IllegalArgumentException("No existe el icono " + nombre);
        }
        this.nombre = nombre;
        trazo.setContent(contenido);
    }
}
