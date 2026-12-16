package mx.gestiongym;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.ZoneId;
import java.util.function.Function;
import mx.gestiongym.aplicacion.AccesoServicio;
import mx.gestiongym.aplicacion.BitacoraServicio;
import mx.gestiongym.aplicacion.CobroServicio;
import mx.gestiongym.aplicacion.ImportacionServicio;
import mx.gestiongym.aplicacion.NegocioServicio;
import mx.gestiongym.aplicacion.PerfilGimnasioServicio;
import mx.gestiongym.aplicacion.PlanServicio;
import mx.gestiongym.aplicacion.ReporteServicio;
import mx.gestiongym.aplicacion.RespaldoServicio;
import mx.gestiongym.aplicacion.Respaldos;
import mx.gestiongym.aplicacion.Servicios;
import mx.gestiongym.aplicacion.Sesion;
import mx.gestiongym.aplicacion.SocioServicio;
import mx.gestiongym.aplicacion.UsuarioServicio;
import mx.gestiongym.aplicacion.VisitaServicio;
import mx.gestiongym.dominio.Negocio;
import mx.gestiongym.infraestructura.LectorExcel;
import mx.gestiongym.infraestructura.seguridad.CifradorArgon2;
import mx.gestiongym.infraestructura.sqlite.BaseDatos;
import mx.gestiongym.infraestructura.sqlite.BitacoraRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.CobroRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.NegocioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.PlanRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.ReporteRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.RespaldoRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.SocioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.UsuarioRepositorioSqlite;
import mx.gestiongym.infraestructura.sqlite.VisitaRepositorioSqlite;
import mx.gestiongym.infraestructura.web.ServidorWebHttp;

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
        var planes = new PlanRepositorioSqlite(base);
        var cobros = new CobroRepositorioSqlite(base);
        var visitas = new VisitaRepositorioSqlite(base);
        var reportes = new ReporteRepositorioSqlite(base);
        var cifrador = new CifradorArgon2();
        Function<Negocio, AccesoServicio> accesoDe =
                negocio -> new AccesoServicio(usuarios, cifrador, Clock.systemUTC(), negocio.id());
        var negocios = new NegocioRepositorioSqlite(base);
        var copias = new RespaldoRepositorioSqlite(base);
        var respaldos = new Respaldos(negocios, copias, new ServidorWebHttp(), Clock.systemDefaultZone());
        return new Servicios(new NegocioServicio(negocios), accesoDe, (negocio, autenticado) -> {
            var sesion = new Sesion(usuarios, negocio.id(), autenticado);
            var acceso = accesoDe.apply(negocio);
            var socioServicio = new SocioServicio(socios, sesion, acceso);
            return new Servicios.DeSesion(sesion, acceso, socioServicio,
                    new UsuarioServicio(usuarios, cifrador, sesion), new BitacoraServicio(bitacora, sesion),
                    new PlanServicio(planes, sesion),
                    new CobroServicio(cobros, planes, sesion, Clock.systemDefaultZone()),
                    new VisitaServicio(visitas, sesion, Clock.systemDefaultZone()),
                    new ReporteServicio(socioServicio, reportes, sesion, ZoneId.systemDefault()),
                    new RespaldoServicio(copias, respaldos, sesion, acceso),
                    new PerfilGimnasioServicio(negocios, sesion, acceso),
                    new ImportacionServicio(socios, new LectorExcel(), sesion, Clock.systemDefaultZone()));
        }, respaldos);
    }
}
