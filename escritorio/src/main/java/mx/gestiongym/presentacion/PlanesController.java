package mx.gestiongym.presentacion;

import java.util.concurrent.Callable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import mx.gestiongym.aplicacion.PlanServicio;
import mx.gestiongym.dominio.DatosPlan;
import mx.gestiongym.dominio.Dinero;
import mx.gestiongym.dominio.Duracion;
import mx.gestiongym.dominio.Plan;

public class PlanesController {

    private final PrincipalController principal;
    private final PlanServicio servicio;

    @FXML private TableView<Plan> tablaPlanes;
    @FXML private TableColumn<Plan, String> colNombre;
    @FXML private TableColumn<Plan, String> colPrecio;
    @FXML private TableColumn<Plan, String> colDuracion;
    @FXML private TableColumn<Plan, String> colEstado;
    @FXML private Label mensajePlanes;
    @FXML private Button editarPlan;
    @FXML private Button estadoPlan;

    PlanesController(PrincipalController principal, PlanServicio servicio) {
        this.principal = principal;
        this.servicio = servicio;
    }

    @FXML
    private void initialize() {
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colPrecio.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().precio().toString()));
        colDuracion.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().duracion().toString()));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().activo() ? "Activo" : "Inactivo"));
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        var elegido = tablaPlanes.getSelectionModel().selectedItemProperty();
        editarPlan.disableProperty().bind(elegido.isNull());
        estadoPlan.disableProperty().bind(elegido.isNull());
        estadoPlan.textProperty().bind(Bindings.createStringBinding(
                () -> elegido.get() == null || elegido.get().activo() ? "Desactivar" : "Reactivar", elegido));
    }

    void actualizar(String mensaje) {
        mensajePlanes.setText(mensaje);
        Tareas.ejecutar(servicio::listar, tablaPlanes.getItems()::setAll, mensajePlanes::setText);
    }

    @FXML
    private void nuevoPlan() {
        abrir(null);
    }

    @FXML
    private void editar() {
        abrir(tablaPlanes.getSelectionModel().getSelectedItem());
    }

    private void abrir(Plan plan) {
        Hoja hoja = new Hoja(plan == null ? "Nuevo plan" : "Editar plan",
                plan == null ? null : "Las membresías ya pagadas conservan su precio y sus fechas.");
        var nombre = hoja.texto("nombrePlan", "Nombre, por ejemplo Mensual", plan == null ? "" : plan.nombre());
        var precio = hoja.texto("precioPlan", "Precio en pesos", plan == null ? "" : plan.precio().toString());
        var duracion = hoja.opcion("duracionPlan", "Duración", Duracion.values(),
                plan == null ? Duracion.UN_MES : plan.duracion());
        hoja.acciones(plan == null ? "Crear plan" : "Guardar", () -> {
            String n = nombre.getText();
            String p = precio.getText();
            Duracion d = duracion.getValue();
            return guardar(() -> {
                DatosPlan datos = new DatosPlan(n, Dinero.leer(p), d);
                if (plan == null) {
                    servicio.crear(datos);
                } else {
                    servicio.editar(plan, datos);
                }
            });
        }, listo -> terminar(plan == null ? "Plan creado." : "Cambios guardados."), "Cancelar", () -> terminar(""));
        principal.abrirHoja(hoja);
    }

    private static Callable<Void> guardar(Runnable accion) {
        return () -> {
            accion.run();
            return null;
        };
    }

    private void terminar(String mensaje) {
        principal.cerrarHoja();
        actualizar(mensaje);
    }

    @FXML
    private void cambiarEstado() {
        Plan plan = tablaPlanes.getSelectionModel().getSelectedItem();
        Tareas.ejecutar(guardar(() -> servicio.cambiarEstado(plan, !plan.activo())),
                listo -> actualizar(plan.activo() ? "«" + plan.nombre() + "» ya no se ofrecerá al cobrar."
                        : "«" + plan.nombre() + "» está disponible de nuevo."), this::actualizar);
    }
}
