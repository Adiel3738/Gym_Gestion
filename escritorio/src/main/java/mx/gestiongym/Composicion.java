package mx.gestiongym;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import mx.gestiongym.aplicacion.NegocioServicio;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.NegocioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.SocioRepositorioSqlite;

/** Único lugar donde se conectan las capas entre sí. */
public final class Composicion {

    private Composicion() {
    }

    public static Servicios abrir(Path carpeta) throws IOException, SQLException {
        BaseDatos base = new BaseDatos(carpeta);
        base.actualizar();
        var socios = new SocioRepositorioSqlite(base);
        return new Servicios(new NegocioServicio(new NegocioRepositorioSqlite(base)),
                negocio -> new SocioServicio(socios, negocio.id()));
    }
}
