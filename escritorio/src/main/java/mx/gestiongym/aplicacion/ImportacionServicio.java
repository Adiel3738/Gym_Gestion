package mx.gestiongym.aplicacion;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mx.gestiongym.aplicacion.VistaPrevia.Estado;
import mx.gestiongym.aplicacion.VistaPrevia.Renglon;
import mx.gestiongym.dominio.DatosSocio;
import mx.gestiongym.dominio.Permiso;
import mx.gestiongym.dominio.Socio;
import mx.gestiongym.dominio.Texto;
import mx.gestiongym.dominio.Usuario;
import mx.gestiongym.dominio.ValidacionException;

/** Pasa al programa a los socios que el gimnasio ya tenía. Primero se revisa; nada se guarda hasta confirmar. */
public class ImportacionServicio {

    static final int LIMITE = 5000;

    private final SocioRepositorio socios;
    private final LectorArchivo lector;
    private final Sesion sesion;
    private final Clock reloj;

    public ImportacionServicio(SocioRepositorio socios, LectorArchivo lector, Sesion sesion, Clock reloj) {
        this.socios = socios;
        this.lector = lector;
        this.sesion = sesion;
        this.reloj = reloj;
    }

    public LectorArchivo.Contenido leerArchivo(Path archivo) {
        sesion.exigir(Permiso.IMPORTAR_SOCIOS);
        return lector.leer(archivo);
    }

    public VistaPrevia revisar(String texto) {
        sesion.exigir(Permiso.IMPORTAR_SOCIOS);
        var leidos = ListaSocios.leer(texto == null ? "" : texto, LocalDate.now(reloj));
        if (leidos.isEmpty()) {
            throw new ValidacionException("No hay socios en la lista. Pega un socio por renglón o elige un archivo de Excel.");
        }
        if (leidos.size() > LIMITE) {
            throw new ValidacionException("La lista tiene más de " + LIMITE + " socios. Impórtala en partes.");
        }
        List<Socio> existentes = socios.buscar(sesion.idNegocio(), "", true, Integer.MAX_VALUE);
        return new VistaPrevia(new Revision(existentes, leidos).renglones(), existentes);
    }

    /** Guarda todo o nada. Devuelve cuántos socios se agregaron. */
    public int importar(VistaPrevia vista) {
        Usuario actor = sesion.exigir(Permiso.IMPORTAR_SOCIOS);
        List<SocioImportado> nuevos = vista.porImportar();
        if (nuevos.isEmpty()) {
            throw new ValidacionException("No hay socios listos para importar.");
        }
        if (!socios.importar(sesion.idNegocio(), nuevos, vista.existentes(), new Movimiento(actor.id(),
                Permiso.IMPORTAR_SOCIOS, "Socios importados", nuevos.size() == 1 ? "1 socio" : nuevos.size() + " socios"))) {
            throw new ValidacionException("No se importó nada: los socios cambiaron mientras revisabas. "
                    + "Vuelve a la lista y revísala otra vez.");
        }
        return nuevos.size();
    }

    /** Compara la lista con los socios registrados y consigo misma, y reparte los números. */
    private static final class Revision {

        private final List<ListaSocios.Leido> leidos;
        /** Teléfonos de quienes tienen cada nombre; vacío si no dieron uno. */
        private final Map<String, List<String>> telefonosPorNombre = new HashMap<>();
        private final Map<String, String> nombrePorTelefono = new HashMap<>();
        private final Set<Integer> ocupados = new HashSet<>();
        private int siguiente = 1;

        Revision(List<Socio> existentes, List<ListaSocios.Leido> leidos) {
            this.leidos = leidos;
            for (Socio s : existentes) {
                recordar(s.nombre(), s.telefono());
                ocupados.add(s.numero());
                siguiente = Math.max(siguiente, s.numero() + 1);
            }
            // Los números nuevos van después de todos los conocidos, para no quitarle el suyo a nadie de la lista.
            for (var l : leidos) {
                siguiente = l.numero == null ? siguiente : Math.max(siguiente, l.numero + 1);
            }
        }

        List<Renglon> renglones() {
            return leidos.stream().map(this::revisar).toList();
        }

        private Renglon revisar(ListaSocios.Leido l) {
            DatosSocio datos = null;
            if (l.error == null) {
                try {
                    datos = new DatosSocio(l.nombre, l.telefono, l.correo, String.join(". ", l.notas));
                } catch (ValidacionException e) {
                    l.error = e.getMessage();
                }
            }
            if (datos == null) {
                return new Renglon(l.linea, Estado.CORREGIR, l.nombre, l.telefono, l.vence, l.error, null);
            }
            if (repetido(datos)) {
                return new Renglon(l.linea, Estado.REPETIDO, datos.nombre(), datos.telefono(), l.vence,
                        "Ya está registrado o aparece antes en la lista", null);
            }
            String otro = nombrePorTelefono.get(clave(datos.telefono()));
            if (otro != null) {
                l.avisos.add("Mismo teléfono que " + otro + "; entrarán con su número");
            }
            if (l.numero != null && ocupados.contains(l.numero)) {
                l.avisos.add("El número " + l.numero + " ya está ocupado; se le asignará otro");
                l.numero = null;
            }
            int numero = l.numero != null ? l.numero : siguiente++;
            ocupados.add(numero);
            recordar(datos.nombre(), datos.telefono());
            return new Renglon(l.linea, l.avisos.isEmpty() ? Estado.LISTO : Estado.REVISAR, datos.nombre(),
                    datos.telefono(), l.vence, String.join(". ", l.avisos), new SocioImportado(numero, datos, l.vence));
        }

        /** Mismo nombre y mismo teléfono, o mismo nombre y a uno de los dos le falta el teléfono. */
        private boolean repetido(DatosSocio d) {
            String telefono = clave(d.telefono());
            return telefonosPorNombre.getOrDefault(Texto.normalizar(d.nombre()), List.of()).stream()
                    .anyMatch(t -> t.isEmpty() || telefono.isEmpty() || t.equals(telefono));
        }

        private void recordar(String nombre, String telefono) {
            String clave = clave(telefono);
            telefonosPorNombre.computeIfAbsent(Texto.normalizar(nombre), n -> new ArrayList<>()).add(clave);
            if (!clave.isEmpty()) {
                nombrePorTelefono.putIfAbsent(clave, nombre);
            }
        }

        /** Los últimos 10 dígitos, para igualar teléfonos con y sin lada de país. */
        private static String clave(String telefono) {
            String digitos = Texto.soloDigitos(telefono);
            return digitos.substring(Math.max(0, digitos.length() - 10));
        }
    }
}
