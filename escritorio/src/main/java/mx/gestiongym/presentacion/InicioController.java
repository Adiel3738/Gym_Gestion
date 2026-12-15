package mx.gestiongym.presentacion;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import mx.gestiongym.aplicacion.Cobro;
import mx.gestiongym.aplicacion.Ingresos;
import mx.gestiongym.aplicacion.ResumenSocios;
import mx.gestiongym.aplicacion.ResumenVisitas;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.aplicacion.Visita;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;

public class InicioController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Vistas.MEXICO);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d MMM yyyy", Vistas.MEXICO)
            .withZone(ZoneId.systemDefault());
    private static final List<String> DIAS = List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom");

    private static final int VISIBLES = 3;
    private static final double ALTO_GRAFICA = 90;

    /** Los cobros quedan vacíos y los ingresos en null si la persona no puede ver el dinero. */
    private record Datos(ResumenSocios socios, ResumenVisitas resumenVisitas, List<Visita> visitas,
                         List<Cobro> cobros, Ingresos ingresos) {
    }

    private record Suceso(Instant fecha, String icono, String color, String titulo, String detalle) {
    }

    private final PrincipalController principal;
    private final Negocio negocio;
    private final Servicios.DeSesion sesion;

    @FXML private Label saludo;
    @FXML private Label resumen;
    @FXML private Label fecha;
    @FXML private Label sociosActivos;
    @FXML private Label altasSemana;
    @FXML private VBox actividad;
    @FXML private Label porVencer;
    @FXML private VBox vencimientos;
    @FXML private Label visitasHoy;
    @FXML private Label visitasAyer;
    @FXML private Label ingresosHoy;
    @FXML private Label ingresosAyer;
    @FXML private HBox grafica;

    InicioController(PrincipalController principal, Negocio negocio, Servicios.DeSesion sesion) {
        this.principal = principal;
        this.negocio = negocio;
        this.sesion = sesion;
    }

    void actualizar() {
        int hora = LocalTime.now().getHour();
        saludo.setText(hora < 12 ? "¡Buenos días!" : hora < 19 ? "¡Buenas tardes!" : "¡Buenas noches!");
        resumen.setText("Aquí tienes el resumen de " + negocio.nombre() + ".");
        fecha.setText("Hoy, " + FECHA.format(LocalDate.now()));
        Tareas.ejecutar(this::leer, this::mostrar, error -> {
            for (Label cifra : List.of(sociosActivos, porVencer, visitasHoy, ingresosHoy)) {
                cifra.setText("—");
            }
            altasSemana.setText("No disponible");
            visitasAyer.setText("");
            ingresosAyer.setText("");
            grafica.getChildren().setAll(nota(error));
            actividad.getChildren().setAll(nota(error));
            vencimientos.getChildren().setAll(nota(error));
        });
    }

    private Datos leer() {
        boolean verDinero = sesion.usuario().rol().puede(Permiso.GESTIONAR_PAGOS);
        return new Datos(sesion.socios().resumen(), sesion.visitas().resumen(), sesion.visitas().deHoy(),
                verDinero ? sesion.cobros().recientes() : List.of(), verDinero ? sesion.cobros().ingresos() : null);
    }

    private void mostrar(Datos d) {
        ResumenSocios r = d.socios();
        sociosActivos.setText(String.format(Vistas.MEXICO, "%,d", r.activos()));
        altasSemana.setText(r.altasDeLaSemana() == 0 ? "Sin altas esta semana"
                : "+" + r.altasDeLaSemana() + " esta semana");
        porVencer.setText(String.valueOf(r.porVencer().size()));
        vencimientos.getChildren().setAll(r.porVencer().stream().limit(VISIBLES).map(InicioController::vencimiento).toList());
        if (r.porVencer().isEmpty()) {
            vencimientos.getChildren().add(nota("Nadie vence en los próximos " + SocioServicio.DIAS_POR_VENCER + " días."));
        } else if (r.porVencer().size() > VISIBLES) {
            vencimientos.getChildren().add(nota("Y " + (r.porVencer().size() - VISIBLES) + " más."));
        }
        visitasHoy.setText(String.valueOf(d.resumenVisitas().hoy()));
        visitasAyer.setText("Ayer: " + d.resumenVisitas().ayer());
        ingresosHoy.setText(d.ingresos() == null ? "—" : d.ingresos().hoy().toString());
        ingresosAyer.setText(d.ingresos() == null ? "Solo administrador" : "Ayer: " + d.ingresos().ayer());
        dibujar(d.resumenVisitas().semana());
        mostrarActividad(d);
    }

    /** Una barra por día, proporcional al día con más visitas. */
    private void dibujar(List<Integer> semana) {
        int mayor = Math.max(1, Collections.max(semana));
        DayOfWeek hoy = LocalDate.now().getDayOfWeek();
        grafica.getChildren().clear();
        for (DayOfWeek dia : DayOfWeek.values()) {
            int visitas = semana.get(dia.ordinal());
            Label cantidad = new Label(String.valueOf(visitas));
            cantidad.getStyleClass().add("fuerte");
            Region barra = new Region();
            barra.getStyleClass().add("barra-dia");
            double alto = visitas == 0 ? 3 : Math.max(6, ALTO_GRAFICA * visitas / mayor);
            barra.setMinHeight(alto);
            barra.setMaxHeight(alto);
            Label nombre = new Label(DIAS.get(dia.ordinal()));
            nombre.getStyleClass().add(dia == hoy ? "fuerte" : "secundario");
            VBox columna = new VBox(cantidad, barra, nombre);
            columna.getStyleClass().add("columna-dia");
            HBox.setHgrow(columna, Priority.ALWAYS);
            grafica.getChildren().add(columna);
        }
    }

    private void mostrarActividad(Datos d) {
        List<Suceso> sucesos = new ArrayList<>();
        d.visitas().stream().limit(VISIBLES).forEach(v -> sucesos.add(new Suceso(v.fecha(), "visitas", "verde",
                v.suelta() ? "Visita suelta" : "Entrada registrada", v.nombre())));
        d.cobros().stream().filter(c -> !c.cancelado()).limit(VISIBLES).forEach(c -> sucesos.add(new Suceso(c.fecha(),
                "membresias", "morado", "Pago registrado", c.socio() + " · " + c.total())));
        d.socios().recientes().forEach(s -> sucesos.add(new Suceso(s.creado(), "socio-nuevo", "azul", "Nuevo socio",
                s.nombre())));
        sucesos.sort(Comparator.comparing(Suceso::fecha).reversed());
        actividad.getChildren().setAll(sucesos.stream().limit(VISIBLES).map(InicioController::renglon).toList());
        if (sucesos.isEmpty()) {
            actividad.getChildren().add(nota("Aquí aparecerán las entradas, los pagos y los socios nuevos."));
        }
    }

    private static HBox renglon(Suceso s) {
        boolean deHoy = LocalDate.ofInstant(s.fecha(), ZoneId.systemDefault()).equals(LocalDate.now());
        StackPane icono = new StackPane(new Icono(s.icono()));
        icono.getStyleClass().addAll("ficha-icono", s.color());
        Label titulo = new Label(s.titulo());
        titulo.getStyleClass().add("fuerte");
        Label detalle = new Label(s.detalle() + " · " + (deHoy ? Vistas.HORA : DIA).format(s.fecha()));
        detalle.getStyleClass().add("secundario");
        HBox renglon = new HBox(icono, new VBox(titulo, detalle));
        renglon.getStyleClass().add("movimiento");
        return renglon;
    }

    private static HBox vencimiento(Socio socio) {
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), socio.pagadoHasta());
        Label nombre = new Label(socio.nombre());
        nombre.getStyleClass().add("fuerte");
        nombre.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(nombre, Priority.ALWAYS);
        Label vence = new Label(Vistas.FECHA.format(socio.pagadoHasta()));
        vence.setMinWidth(Region.USE_PREF_SIZE);
        vence.getStyleClass().add("secundario");
        Label falta = new Label(dias <= 0 ? "Hoy" : dias == 1 ? "Mañana" : dias + " días");
        falta.setMinWidth(Region.USE_PREF_SIZE);
        falta.getStyleClass().addAll("pastilla", "ambar");
        HBox renglon = new HBox(Vistas.avatar(socio.nombre()), nombre, vence, falta);
        renglon.getStyleClass().addAll("movimiento", "vencimiento");
        return renglon;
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
    private void cobrarMembresia() {
        principal.elegirSocioParaCobrar();
    }

    @FXML
    private void registrarEntrada() {
        principal.mostrarVisitas();
    }

    @FXML
    private void verSocios() {
        principal.mostrarSocios();
    }
}
