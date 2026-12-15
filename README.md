# Gestión Gym

Aplicación de escritorio para la recepción de un gimnasio. Permite registrar socios, encontrarlos por nombre, número o teléfono y mantener al día sus datos. Funciona sin conexión a internet y guarda la información en el equipo con SQLite.

## Qué puedes hacer hoy

- **Registrar y editar socios.** Da de alta a un socio y corrige sus datos desde el directorio. Si dos personas intentan editar el mismo registro, la aplicación detecta el conflicto.
- **Importar a los socios que ya tiene el gimnasio.** Lee un Excel o una lista pegada de WhatsApp y muestra el resultado antes de guardar. [Guía](docs/importar-socios.md).
- **Gestionar bajas y reactivaciones.** Da de baja a un socio conservando su ficha. Activa el filtro de inactivos para encontrarlo y reactivarlo.
- **Consultar el panel de inicio.** Revisa los socios activos, las altas de la semana y la actividad reciente. Usa `Ctrl + K` para ir al buscador.

- **Atender la recepción.** Configura planes, cobra membresías, registra visitas y revisa pagos y vencimientos.
- **Consultar reportes y respaldos.** Los administradores pueden revisar ingresos y asistencia, editar el perfil del gimnasio y configurar el respaldo web.

Los próximos pasos están en el [registro de avance](docs/avance.md).

## Ejecutar en Windows

Necesitas **JDK 25**. En NetBeans, abre la carpeta [escritorio](escritorio/) como proyecto Maven y pulsa **F6**. En el primer inicio, configura el perfil del gimnasio y crea la cuenta de administrador. Desde el panel de inicio, elige **Registrar socio** para crear la primera ficha.

Si tienes Maven disponible en PowerShell, también puedes iniciar la aplicación desde la raíz del repositorio con estos comandos.

```powershell
cd escritorio
mvn compile javafx:run
```

Con la configuración de desarrollo, la base se guarda en `escritorio/datos-desarrollo/gimnasio.db`. Antes de aplicar una migración pendiente a una base ya inicializada, la aplicación crea una copia en la subcarpeta `respaldos/` y verifica su integridad.

## Instalador

[Instalador de Windows](docs/instalador.md) explica cómo crear el archivo que recibe cada gimnasio y qué deja en su equipo.

## Desarrollo y pruebas

Desde `escritorio/`, ejecuta `mvn test` para comprobar las reglas de socios, la persistencia en SQLite, la separación entre capas y el flujo de las pantallas JavaFX.

La aplicación sigue **Clean Architecture**. Las reglas de negocio viven en el dominio, los casos de uso en aplicación, el acceso a SQLite en infraestructura y las vistas JavaFX en presentación. [Arquitectura y diseño](docs/arquitectura.md) explica cómo se conectan las capas.

La carpeta [servidor](servidor/) contiene la API que recibe el respaldo web. [Respaldos](docs/respaldos.md) explica las copias y cómo restaurarlas. Las [decisiones pendientes](docs/decisiones.md) recogen las reglas de membresías y acceso que faltan por definir.
