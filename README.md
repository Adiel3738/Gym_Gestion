# Gestión Gym

Aplicación de escritorio para la recepción de un gimnasio. Permite registrar socios, encontrarlos por nombre, número o teléfono y mantener al día sus datos. Funciona sin conexión a internet y guarda la información en el equipo con SQLite.

## Qué puedes hacer hoy

- **Registrar y editar socios.** Da de alta a un socio y corrige sus datos desde el directorio. Si dos personas intentan editar el mismo registro, la aplicación detecta el conflicto.
- **Gestionar bajas y reactivaciones.** Da de baja a un socio conservando su ficha. Activa el filtro de inactivos para encontrarlo y reactivarlo.
- **Consultar el panel de inicio.** Revisa los socios activos, las altas de la semana y la actividad reciente. Usa `Ctrl + K` para ir al buscador.

Membresías, visitas, pagos y reportes forman parte del plan de desarrollo. Puedes consultar los módulos terminados y los próximos pasos en el [registro de avance](docs/avance.md).

## Ejecutar en Windows

Necesitas **JDK 25**. En NetBeans, abre la carpeta [escritorio](escritorio/) como proyecto Maven y pulsa **F6**. En el primer inicio, escribe el nombre del gimnasio. Desde el panel de inicio, elige **Registrar socio** para crear la primera ficha.

Si tienes Maven disponible en PowerShell, también puedes iniciar la aplicación desde la raíz del repositorio con estos comandos.

```powershell
cd escritorio
mvn compile javafx:run
```

Con la configuración de desarrollo, la base se guarda en `escritorio/datos-desarrollo/gimnasio.db`. Antes de aplicar una migración pendiente a una base ya inicializada, la aplicación crea una copia en la subcarpeta `respaldos/` y verifica su integridad.

## Desarrollo y pruebas

Desde `escritorio/`, ejecuta `mvn test` para comprobar las reglas de socios, la persistencia en SQLite, la separación entre capas y el flujo de las pantallas JavaFX.

La aplicación sigue **Clean Architecture**. Las reglas de negocio viven en el dominio, los casos de uso en aplicación, el acceso a SQLite en infraestructura y las vistas JavaFX en presentación. [Arquitectura y diseño](docs/arquitectura.md) explica cómo se conectan las capas.

La carpeta [servidor](servidor/) está reservada para la futura API. Las [decisiones pendientes](docs/decisiones.md) recogen las reglas de membresías y acceso que faltan por definir.
