package mx.gestiongym.presentacion;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import mx.gestiongym.aplicacion.ResumenSocios;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Socio;

public class InicioController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Vistas.MEXICO);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d MMM yyyy", Vistas.MEXICO);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("hh:mm a", Vistas.MEXICO);

    private final PrincipalController principal;
    private final Negocio negocio;
    private final SocioServicio servicio;

    @FXML private Label saludo;
    @FXML private Label resumen;
    @FXML private Label fecha;
    @FXML private Label sociosActivos;
    @FXML private Label altasSemana;
    @FXML private VBox actividad;

    InicioController(PrincipalController principal, Negocio negocio, SocioServicio servicio) {
        this.principal = principal;
        this.negocio = negocio;
        this.servicio = servicio;
    }

    void actualizar() {
        int hora = LocalTime.now().getHour();
        saludo.setText(hora < 12 ? "¡Buenos días!" : hora < 19 ? "¡Buenas tardes!" : "¡Buenas noches!");
        resumen.setText("Aquí tienes el resumen de " + negocio.nombre() + ".");
        fecha.setText("Hoy, " + FECHA.format(LocalDate.now()));
        Tareas.ejecutar(servicio::resumen, this::mostrar, error -> {
            sociosActivos.setText("—");
            altasSemana.setText("No disponible");
            actividad.getChildren().setAll(nota(error));
        });
    }

    private void mostrar(ResumenSocios r) {
        sociosActivos.setText(String.format(Vistas.MEXICO, "%,d", r.activos()));
        altasSemana.setText(r.altasDeLaSemana() == 0 ? "Sin altas esta semana"
                : "+" + r.altasDeLaSemana() + " esta semana");
        actividad.getChildren().clear();
        if (r.recientes().isEmpty()) {
            actividad.getChildren().add(nota("Aquí aparecerán los socios que registres."));
        }
        r.recientes().forEach(s -> actividad.getChildren().add(movimiento(s)));
    }

    private static HBox movimiento(Socio socio) {
        StackPane icono = new StackPane(new Icono("socio-nuevo"));
        icono.getStyleClass().addAll("ficha-icono", "azul");
        var alta = socio.creado().atZone(ZoneId.systemDefault());
        String cuando = alta.toLocalDate().equals(LocalDate.now()) ? HORA.format(alta) : DIA.format(alta);
        Label titulo = new Label("Nuevo socio");
        titulo.getStyleClass().add("fuerte");
        Label detalle = new Label(socio.nombre() + " · " + cuando);
        detalle.getStyleClass().add("secundario");
        HBox fila = new HBox(icono, new VBox(titulo, detalle));
        fila.getStyleClass().add("movimiento");
        return fila;
    }

    private static Label nota(String texto) {
        Label nota = new Label(texto);
        nota.setWrapText(true);
        nota.getStyleClass().add("secundario");
        return nota;
    }

    @FXML
    private void registrarSocio() {
        principal.abrirFormulario(null);
    }

    @FXML
    private void verSocios() {
        principal.mostrarSocios();
    }
}
