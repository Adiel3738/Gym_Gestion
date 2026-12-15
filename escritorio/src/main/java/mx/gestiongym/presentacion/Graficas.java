package mx.gestiongym.presentacion;

import java.util.Collections;
import java.util.List;
import java.util.function.LongFunction;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import mx.gestiongym.aplicacion.Reporte.Parte;

/** Gráficas sencillas que siempre muestran también la cifra. */
final class Graficas {

    private static final double ALTO = 90;

    private Graficas() {
    }

    /** Una columna por valor, proporcional al mayor. El destacado resalta su etiqueta; con -1 no hay ninguno. */
    static void columnas(HBox grafica, List<String> etiquetas, List<Integer> valores, int destacado) {
        int mayor = Math.max(1, Collections.max(valores));
        grafica.getChildren().clear();
        for (int i = 0; i < valores.size(); i++) {
            int valor = valores.get(i);
            Label cantidad = new Label(String.valueOf(valor));
            cantidad.getStyleClass().add("fuerte");
            Region barra = new Region();
            barra.getStyleClass().add("barra-dia");
            double alto = valor == 0 ? 3 : Math.max(6, ALTO * valor / mayor);
            barra.setMinHeight(alto);
            barra.setMaxHeight(alto);
            Label etiqueta = new Label(etiquetas.get(i));
            etiqueta.getStyleClass().add(i == destacado ? "fuerte" : "secundario");
            VBox columna = new VBox(cantidad, barra, etiqueta);
            columna.getStyleClass().add("columna-dia");
            HBox.setHgrow(columna, Priority.ALWAYS);
            grafica.getChildren().add(columna);
        }
    }

    /** Un renglón por parte: nombre, cifra y barra proporcional a la mayor. */
    static void renglones(Pane destino, List<Parte> partes, LongFunction<String> cifra, String siVacia) {
        destino.getChildren().clear();
        if (partes.isEmpty()) {
            Label nota = new Label(siVacia);
            nota.setWrapText(true);
            nota.getStyleClass().add("secundario");
            destino.getChildren().add(nota);
        }
        for (Parte parte : partes) {
            Label nombre = new Label(parte.nombre());
            nombre.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(nombre, Priority.ALWAYS);
            Label valor = new Label(cifra.apply(parte.valor()));
            valor.setMinWidth(Region.USE_PREF_SIZE);
            valor.getStyleClass().add("fuerte");
            HBox textos = new HBox(nombre, valor);
            textos.getStyleClass().add("fila");
            ProgressBar barra = new ProgressBar((double) parte.valor() / partes.getFirst().valor());
            barra.setMaxWidth(Double.MAX_VALUE);
            barra.setAccessibleText(parte.nombre() + ": " + valor.getText());
            destino.getChildren().add(new VBox(5, textos, barra));
        }
    }
}
