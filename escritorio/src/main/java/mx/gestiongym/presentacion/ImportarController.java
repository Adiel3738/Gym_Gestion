package mx.gestiongym.presentacion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import mx.gestiongym.aplicacion.ImportacionServicio;
import mx.gestiongym.aplicacion.VistaPrevia;
import mx.gestiongym.aplicacion.VistaPrevia.Estado;
import mx.gestiongym.aplicacion.VistaPrevia.Renglon;
import mx.gestiongym.dominio.ValidacionException;

/** Dos pasos: pegar la lista o elegir un Excel, y revisar cómo quedará antes de guardar. */
public class ImportarController {

    private final ImportacionServicio servicio;
    private final Consumer<Integer> alImportar;
    private final Runnable alCancelar;
    private VistaPrevia vista;

    @FXML private Label explicacion;
    @FXML private Node pasoLista;
    @FXML private Node pasoRevision;
    @FXML private Button elegir;
    @FXML private Button plantilla;
    @FXML private Label archivo;
    @FXML private TextArea lista;
    @FXML private Label resumen;
    @FXML private TableView<Renglon> renglones;
    @FXML private TableColumn<Renglon, Number> colLinea;
    @FXML private TableColumn<Renglon, String> colEstado;
    @FXML private TableColumn<Renglon, String> colNombre;
    @FXML private TableColumn<Renglon, String> colTelefono;
    @FXML private TableColumn<Renglon, String> colVence;
    @FXML private TableColumn<Renglon, String> colNota;
    @FXML private Label errorImportar;
    @FXML private Button cancelarImportar;
    @FXML private Button volver;
    @FXML private Button continuarImportar;

    ImportarController(ImportacionServicio servicio, Consumer<Integer> alImportar, Runnable alCancelar) {
        this.servicio = servicio;
        this.alImportar = alImportar;
        this.alCancelar = alCancelar;
    }

    @FXML
    private void initialize() {
        lista.setPromptText("""
                Ejemplo:
                Ana López 55 1234 5678 vence 20/12/2026
                Luis Pérez 5587654321 15 de enero""");
        colLinea.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().linea()));
        colEstado.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().estado().toString()));
        colEstado.setCellFactory(c -> Vistas.celda(Vistas::estado, false));
        colNombre.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nombre()));
        colTelefono.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().telefono()));
        colVence.setCellValueFactory(f -> new ReadOnlyStringWrapper(
                f.getValue().vigenteHasta() == null ? "—" : Vistas.FECHA.format(f.getValue().vigenteHasta())));
        colNota.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().nota()));
        colNota.setCellFactory(c -> new TableCell<>() {
            private final Label texto = new Label();

            {
                texto.setWrapText(true);
                texto.setMinHeight(Region.USE_PREF_SIZE);
                // El renglón crece para que la nota se lea completa.
                texto.prefWidthProperty().bind(colNota.widthProperty().subtract(24));
            }

            @Override
            protected void updateItem(String nota, boolean sinDatos) {
                super.updateItem(nota, sinDatos);
                boolean vacia = sinDatos || nota == null || nota.isEmpty();
                texto.setText(vacia ? null : nota);
                setGraphic(vacia ? null : texto);
                // La celda mide su altura sin saber el ancho; aquí sí se conoce.
                setPrefHeight(vacia ? 52 : Math.max(52, texto.prefHeight(colNota.getWidth() - 24) + 16));
            }
        });
        mostrarLista();
    }

    @FXML
    private void mostrarLista() {
        vista = null;
        cambiarPaso(false);
        explicacion.setText("Elige tu Excel o pega la lista copiada de WhatsApp, con un socio por renglón. "
                + "Solo el nombre es obligatorio; agrega el teléfono y hasta qué día ya pagó si los tienes.");
        continuarImportar.setText("Revisar lista");
    }

    private void cambiarPaso(boolean revision) {
        errorImportar.setText("");
        pasoLista.setVisible(!revision);
        pasoRevision.setVisible(revision);
        volver.setVisible(revision);
        volver.setManaged(revision);
        continuarImportar.setDisable(false);
    }

    @FXML
    private void elegirArchivo() {
        FileChooser archivos = new FileChooser();
        archivos.setTitle("Elegir la lista de socios");
        archivos.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Excel, CSV o texto", "*.xlsx", "*.xlsm", "*.xls", "*.csv", "*.txt"));
        var elegido = archivos.showOpenDialog(lista.getScene().getWindow());
        if (elegido != null) {
            abrir(elegido.toPath());
        }
    }

    void abrir(Path ruta) {
        ejecutar(() -> servicio.leerArchivo(ruta), contenido -> {
            lista.setText(contenido.texto());
            archivo.setText(ruta.getFileName() + (contenido.hoja() == null ? "" : " · hoja «" + contenido.hoja() + "»"));
            revisar();
        });
    }

    @FXML
    private void guardarPlantilla() {
        FileChooser archivos = new FileChooser();
        archivos.setTitle("Guardar plantilla");
        archivos.setInitialFileName("Lista de socios.xlsx");
        archivos.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel", "*.xlsx"));
        var destino = archivos.showSaveDialog(lista.getScene().getWindow());
        if (destino != null) {
            ejecutar(() -> {
                try (var origen = ImportarController.class.getResourceAsStream("/plantilla-socios.xlsx")) {
                    Files.copy(origen, destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    throw new ValidacionException("No se pudo guardar ahí. Cierra el archivo si está abierto o elige otra carpeta.");
                }
                return destino.getName();
            }, nombre -> archivo.setText("Plantilla guardada: " + nombre));
        }
    }

    @FXML
    private void continuar() {
        if (vista == null) {
            revisar();
        } else {
            VistaPrevia revisada = vista;
            ejecutar(() -> servicio.importar(revisada), alImportar);
        }
    }

    private void revisar() {
        String texto = lista.getText();
        ejecutar(() -> servicio.revisar(texto), this::mostrarRevision);
    }

    private void mostrarRevision(VistaPrevia nueva) {
        vista = nueva;
        int listos = vista.porImportar().size();
        // Primero lo que necesita atención.
        renglones.getItems().setAll(vista.renglones().stream()
                .sorted(Comparator.comparing(Renglon::estado).reversed()).toList());
        long vigentes = vista.porImportar().stream().filter(s -> s.vigenteHasta() != null).count();
        resumen.setText("Se importarán " + listos + " de " + vista.renglones().size() + ". Con fecha de pago: " + vigentes
                + " · Por revisar: " + contar(Estado.REVISAR) + " · Repetidos: " + contar(Estado.REPETIDO)
                + " · Por corregir: " + contar(Estado.CORREGIR));
        cambiarPaso(true);
        explicacion.setText("Todavía no se guarda nada. Los repetidos y los que dicen «Corregir» no se importarán; "
                + "puedes volver a la lista para arreglarlos. Las fechas de pago no se suman a tus ingresos.");
        continuarImportar.setText(listos == 1 ? "Importar 1 socio" : "Importar " + listos + " socios");
        continuarImportar.setDisable(listos == 0);
    }

    private long contar(Estado estado) {
        return vista.renglones().stream().filter(r -> r.estado() == estado).count();
    }

    /** Bloquea los botones mientras trabaja, para no importar dos veces con doble clic. */
    private <T> void ejecutar(Callable<T> trabajo, Consumer<T> alTerminar) {
        ocupado(true);
        errorImportar.setText("");
        Tareas.ejecutar(trabajo, resultado -> {
            ocupado(false);
            alTerminar.accept(resultado);
        }, error -> {
            ocupado(false);
            errorImportar.setText(error);
        });
    }

    private void ocupado(boolean si) {
        for (Node control : new Node[] {elegir, plantilla, lista, cancelarImportar, volver, continuarImportar}) {
            control.setDisable(si);
        }
    }

    @FXML
    private void cancelar() {
        alCancelar.run();
    }
}
