# Instalador de Windows

El cliente solo abre `Instalar Mi Gimnasio X.Y.Z.exe`. No necesita Java, MySQL ni configurar nada: la base se crea sola al
abrir el programa por primera vez.

## Qué queda en el equipo
| Ubicación | Contenido |
|---|---|
| `C:\Program Files\Mi Gimnasio` | El programa y su propio Java |
| `C:\ProgramData\GestionGym\datos` | Base, respaldos, errores y `icono.ico` |

Los datos van aparte porque Windows no deja escribir en *Archivos de programa*. Así se conservan al actualizar o
desinstalar, y todas las cuentas de Windows del equipo usan la misma base.

Los accesos directos toman su imagen de `icono.ico`. Empieza con la pesa y el programa la cambia por el logo del gimnasio,
avisando a Windows. El escritorio cambia en ese momento; la barra de tareas, al volver a abrir el programa.

## Crear el instalador
Necesita JDK 25, Maven e [Inno Setup 6](https://jrsoftware.org/isinfo.php). Desde `escritorio/empaquetado`:

```powershell
.\empaquetar.ps1
```

Ejecuta todas las pruebas y deja el instalador en `escritorio/target/instalador`. Con `-SoloPrograma` crea el programa
sin instalador. `-Maven` e `-Inno` indican dónde están esas herramientas si no se encuentran.

## Publicar una versión nueva
1. Sube la versión en `escritorio/pom.xml`.
2. Crea el instalador y ejecútalo sobre la versión anterior. Los datos se conservan y se respaldan antes de actualizar la base.

No cambies `AppId` en `instalador.iss`: Windows lo usa para reconocer que es el mismo programa.

## Límites conocidos
El instalador no tiene firma digital. Windows puede mostrar «Windows protegió su PC»; el nombre del editor saldrá como
desconocido. Para evitarlo hace falta comprar un certificado de firma de código.
