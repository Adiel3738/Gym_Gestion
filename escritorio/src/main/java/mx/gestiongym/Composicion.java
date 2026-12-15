package mx.gestiongym;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.function.Function;
import mx.gestiongym.aplicacion.AccesoServicio;
import mx.gestiongym.aplicacion.BitacoraServicio;
import mx.gestiongym.aplicacion.NegocioServicio;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.aplicacion.Sesion;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.aplicacion.UsuarioServicio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.infraestructura.seguridad.CifradorArgon2;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.BitacoraRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.NegocioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.SocioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.UsuarioRepositorioSqlite;

/** Único lugar donde se conectan las capas entre sí. */
public final class Composicion {

    private Composicion() {
    }

    public static Servicios abrir(Path carpeta) throws IOException, SQLException {
        BaseDatos base = new BaseDatos(carpeta);
        base.actualizar();
        var socios = new SocioRepositorioSqlite(base);
        var usuarios = new UsuarioRepositorioSqlite(base);
        var bitacora = new BitacoraRepositorioSqlite(base);
        var cifrador = new CifradorArgon2();
        Function<Negocio, AccesoServicio> accesoDe =
                negocio -> new AccesoServicio(usuarios, cifrador, Clock.systemUTC(), negocio.id());
        return new Servicios(new NegocioServicio(new NegocioRepositorioSqlite(base)), accesoDe, (negocio, autenticado) -> {
            var sesion = new Sesion(usuarios, negocio.id(), autenticado.usuario().id());
            return new Servicios.DeSesion(autenticado, accesoDe.apply(negocio), new SocioServicio(socios, sesion),
                    new UsuarioServicio(usuarios, cifrador, sesion), new BitacoraServicio(bitacora, sesion));
        });
    }
}
