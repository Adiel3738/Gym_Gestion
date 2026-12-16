# Avance

## Etapa 1: base del proyecto
- [x] Estructura de carpetas y repositorio Git
- [x] Base SQLite con migraciones
- [x] Pruebas automáticas
- [x] Clean Architecture y vistas estilo Apple

## Etapa 2: socios
- [x] Nombre del gimnasio en el primer inicio
- [x] Alta, búsqueda, edición, baja lógica y reactivación
- [x] Bitácora de cambios

## Revisión conjunta
- [x] Diseño de referencia con panel de inicio y modo oscuro
- [x] Ediciones simultáneas, respaldo previo a migrar y registro de errores

## Etapa 3: usuarios y acceso
- [x] Administrador y empleado, contraseñas protegidas y permisos
- [x] Recuperación de la cuenta del administrador y bloqueo por intentos
- [x] Administración de cuentas y consulta de la bitácora

## Reportes y configuración del puesto
- [x] Reporte de altas por periodo para administradores, con el estado actual de los socios registrados.
- [x] Configuración de apariencia por usuario de Windows y cambio de contraseña de la cuenta activa.

## Etapa 4: planes y membresías
- [x] Planes con precio y duración
- [x] Cobro de membresías en efectivo o transferencia, con folio
- [x] Estado «Vigente» o «No pagado» y aviso de próximos vencimientos
- [x] Consulta y cancelación de cobros con motivo

## Etapa 5: visitas e inicio
- [x] Entrada de socios, una por día, buscando por nombre, número o teléfono; sin pagar no se registra
- [x] Visitas sueltas con precio, cobro y folio
- [x] Inicio con visitas e ingresos de hoy, gráfica de la semana y actividad reciente
- [x] Anulación de visitas equivocadas, con motivo y solo por el administrador

## Etapa 6: interfaz completa
- [x] Reportes de ingresos, asistencia y altas por periodo
- [x] Configuración con cuenta, apariencia y datos del programa
- [x] Campana con las membresías por vencer

## Etapa 7: respaldos
- [x] Copia local automática, verificada, de los últimos 7 días con uso
- [x] Otra copia en Google Drive, OneDrive o una USB
- [x] Restauración desde Configuración o al instalar en otra computadora
- [x] Cola de registros por subir, guardada junto con cada cambio
- [x] API y base MySQL que reciben los registros de cada gimnasio
- [ ] Instalación en el VPS con HTTPS
- [ ] Respaldo del propio VPS

## Perfil del gimnasio

- [x] Configuración inicial de nombre, teléfono, dirección y logo.
- [x] Edición por un administrador con confirmación de contraseña y registro en la bitácora.
- [x] El nombre y el logo del gimnasio identifican el menú, el acceso y la ventana; el nombre del programa no aparece.
- [x] El perfil también se incluye en el respaldo web.

## Importación de socios
- [x] Lista desde Excel, CSV o texto pegado, con revisión antes de guardar
- [x] Conserva hasta cuándo pagó cada socio, sin contarlo como ingreso ni como alta nueva
- [x] Copia de la base antes de importar; se guardan todos o ninguno
- [x] Aviso de nombres con acentos dañados
- [x] Eliminación de todos los socios con contraseña y copia previa, conservando los cobros

## Instalador
- [x] Instalador de Windows con su propio Java

## Siguiente
- [ ] Impresión de tickets
- [ ] Consulta web y restauración desde el servidor
