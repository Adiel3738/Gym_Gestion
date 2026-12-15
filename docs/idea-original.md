# PROYECTO INTEGRAL: SOFTWARE DE ADMINISTRACIÓN PARA GIMNASIOS

**Documento de planeación técnica, funcional y comercial**

**Estado:** Proyecto en fase de diseño y planeación.

**Objetivo:** Desarrollar un sistema profesional de administración de gimnasios para Windows, con funcionamiento sin internet, base de datos local, activación mediante licencia, sincronización opcional en la nube, reportes administrativos y herramientas de soporte.

**Importante:** Este documento describe lo que queremos construir. No significa que todas las funciones ya estén programadas. Los precios, las condiciones comerciales y algunas decisiones técnicas todavía están sujetos a revisión.

---

# 1. OBJETIVO GENERAL DEL SOFTWARE

Queremos desarrollar una aplicación de escritorio que permita administrar un gimnasio pequeño o mediano desde una computadora con Windows.

El programa debe facilitar el trabajo diario del dueño y de sus empleados, evitando que tengan que utilizar libretas, hojas de Excel o múltiples aplicaciones para llevar el control.

El sistema tendrá como funciones principales:

- Registrar socios.
- Administrar membresías.
- Registrar entradas o visitas.
- Controlar fechas de vencimiento.
- Registrar pagos y renovaciones.
- Consultar adeudos.
- Generar reportes.
- Administrar empleados y permisos.
- Crear respaldos.
- Trabajar sin conexión a internet.
- Sincronizar información con un servidor cuando exista conexión y el cliente tenga contratado ese servicio.

Queremos que sea un programa sencillo de manejar, visualmente moderno, rápido y compatible con computadoras de recursos relativamente modestos.

La característica central es que **el gimnasio debe poder seguir trabajando incluso cuando falle el internet**.

# 2. TECNOLOGÍAS QUE UTILIZAREMOS

## 2.1. Aplicación de escritorio

Se propone utilizar:

- Java como lenguaje principal.
- JavaFX para crear las ventanas.
- FXML para organizar las interfaces.
- CSS para los colores, botones y estilos.
- SQLite como base de datos local.
- JDBC para la comunicación con SQLite.
- jpackage para crear el instalador de Windows.

Utilizaríamos una estructura modular, separando la interfaz gráfica, la lógica del negocio, el acceso a los datos y la sincronización.

No queremos que una sola clase tenga todo el código.

## 2.2. Servidor

Ya contamos con un VPS que consideramos suficiente para comenzar.

En ese servidor queremos instalar:

- Spring Boot para desarrollar una API REST.
- MySQL para almacenar información central.
- Un sistema de validación de licencias.
- Un sistema de sincronización.
- Un panel web para consultar información.
- Servicios de respaldo y monitoreo.

La aplicación del cliente nunca debería conectarse directamente a MySQL mediante credenciales incorporadas en el instalador.

Toda comunicación con el servidor deberá pasar por la API y utilizar HTTPS.

## 2.3. Requisitos del equipo del cliente

Buscamos compatibilidad con equipos de características similares a:

- Windows 10 u 11 de 64 bits.
- Procesador Intel Core i3 de octava o novena generación.
- Entre 6 y 8 GB de RAM.
- Disco SSD recomendado.

No significa que ya esté garantizado su funcionamiento en todos esos equipos. Debemos comprobar el rendimiento mediante pruebas reales.

# 3. INSTALACIÓN DEL PROGRAMA

Queremos que el proceso de instalación sea tan sencillo como instalar un programa comercial de Windows.

## Paso 1. El cliente recibe el instalador

Nosotros generaríamos un archivo instalador, por ejemplo:

`GestionGym-Instalador.exe`

El mismo instalador podrá distribuirse entre diferentes gimnasios.

No necesitamos compilar un programa nuevo para cada cliente.

## Paso 2. El cliente ejecuta el instalador

El asistente mostrará:

1. Bienvenida.
2. Información general del programa.
3. Condiciones de uso y privacidad.
4. Carpeta de instalación.
5. Progreso de instalación.
6. Confirmación de instalación terminada.

El programa incorporará un entorno de ejecución Java compatible para que el cliente no tenga que instalar Java manualmente.

## Paso 3. Se crea un acceso directo

Al finalizar, aparecerá un acceso directo en el escritorio o en el menú Inicio.

El usuario podrá abrirlo como cualquier otro programa.

## Paso 4. Primer inicio

La primera vez que se ejecute, la aplicación comprobará:

- Que las carpetas necesarias existan.
- Que la base de datos local pueda crearse.
- Que el espacio de almacenamiento sea suficiente.
- Que las tablas y versiones de la base estén correctas.
- Si existe una licencia activada.
- Si es necesario mostrar el asistente inicial.

Si ocurre un error, el sistema debe mostrar un mensaje comprensible, registrar los detalles técnicos y evitar modificar parcialmente los datos.

# 4. ACTIVACIÓN DE LICENCIA SIMILAR A OFFICE

Queremos implementar un sistema de activación parecido al de Microsoft Office, pero con nuestra propia marca.

## 4.1. Pantalla de activación

Cuando el cliente abre el programa por primera vez, aparece una ventana profesional con:

**Bienvenido a Gestión Gym**

*Introduce tu clave de licencia para comenzar.*

Debajo habrá:

- Campo para la clave.
- Botón de activar.
- Información de conexión.
- Opción de solicitar asistencia.
- Aviso de privacidad.

Ejemplo ilustrativo de clave:

`GYM-7K92-AB34-XP81`

La estructura definitiva de las claves se diseñará considerando seguridad y facilidad de captura.

## 4.2. Generación de licencias

Nosotros tendremos un panel administrativo privado donde podremos:

- Generar licencias nuevas.
- Asignarlas a gimnasios.
- Establecer el número de equipos autorizados.
- Consultar activaciones.
- Registrar transferencias de equipo.
- Administrar las suscripciones mensuales.
- Suspender activaciones fraudulentas conforme a condiciones contractuales.
- Consultar el historial de movimientos de licencia.

No debe existir una contraseña maestra incorporada al instalador que permita activar cualquier copia.

## 4.3. Validación

Cuando el cliente escribe su licencia:

1. El programa envía una solicitud segura a nuestro VPS.
2. El servidor busca la licencia.
3. Comprueba que exista.
4. Comprueba que sea válida.
5. Comprueba que tenga equipos disponibles.
6. Registra la activación del dispositivo.
7. Devuelve una autorización digital verificable.
8. El programa guarda esa autorización de manera protegida.

Con esto, el cliente puede comenzar a utilizar el sistema.

## 4.4. Funcionamiento posterior

Una vez activada una licencia permanente, el programa debe seguir funcionando aunque no exista internet.

No queremos exigir una nueva activación cada semana o cada mes.

La licencia del software y la suscripción de los servicios en la nube serán conceptos distintos.

Si el dueño deja de pagar la mensualidad, debe conservar las funciones locales adquiridas.

## 4.5. Evitar copias no autorizadas

Si alguien copia el instalador y se lo manda a otro gimnasio, podrá instalarlo, pero necesitará una licencia válida.

Si intenta utilizar la licencia de otro cliente y ya no hay activaciones disponibles, el servidor deberá rechazar la nueva activación.

Sabemos que ningún sistema de licenciamiento es imposible de vulnerar, especialmente cuando funciona sin conexión permanente.

Buscamos dificultar las copias ilegítimas sin perjudicar al cliente que compró su licencia.

# 5. CONFIGURACIÓN INICIAL DEL GIMNASIO

Después de activar el programa, aparecerá un asistente para crear el gimnasio.

## Paso 1. Información del negocio

El administrador capturará:

- Nombre del gimnasio.
- Nombre del responsable.
- Número telefónico.
- Dirección, si desea registrarla.
- Horarios de atención.
- Logotipo.
- Moneda utilizada.
- Zona horaria.

## Paso 2. Creación del administrador

Se creará el primer usuario con permisos administrativos.

El sistema solicitará:

- Nombre.
- Usuario.
- Contraseña.
- Confirmación de contraseña.

Las contraseñas no deberán guardarse en texto plano.

## Paso 3. Configuración de membresías

El gimnasio podrá registrar los tipos de planes que ofrece.

Ejemplo:

| Membresía | Duración | Precio ilustrativo |
|---|---:|---:|
| Semanal | 7 días | $120 |
| Mensual básica | 30 días | $350 |
| Mensual completa | 30 días | $500 |
| Trimestral | 90 días | $1,200 |

Estos precios son únicamente ejemplos. Cada gimnasio establecerá sus propios importes.

## Paso 4. Configuración de usuarios

El dueño podrá agregar empleados y asignar permisos.

## Paso 5. Preparación del respaldo

Antes de utilizar el sistema con datos reales, deberá configurarse el respaldo local y realizar una primera prueba de recuperación.

Al terminar, el programa abrirá su pantalla principal.

# 6. INTERFAZ PRINCIPAL

Queremos un diseño moderno similar al de programas empresariales actuales.

La ventana principal tendrá una barra lateral con accesos a:

- Inicio.
- Socios.
- Membresías.
- Visitas.
- Pagos.
- Reportes.
- Empleados.
- Respaldos.
- Configuración.

El administrador verá un panel con indicadores como:

**Socios activos:** 85

**Membresías por vencer:** 12

**Visitas registradas hoy:** 47

**Ingresos cobrados hoy:** $2,850

**Pagos pendientes:** $1,200

Todos esos valores serían calculados con datos reales del gimnasio.

La pantalla deberá mostrar cuándo se actualizó la información y, si tiene servicios en la nube, cuándo se sincronizó por última vez.

El diseño se realizará en JavaFX, con colores profesionales y la posibilidad de personalizar ciertos elementos.

# 7. REGISTRO DE SOCIOS

Uno de los módulos principales será la administración de socios.

## 7.1. Alta de socio

Cuando llegue una persona nueva, el empleado podrá registrar:

- Identificador del socio, generado automáticamente.
- Nombre completo.
- Teléfono.
- Correo electrónico, opcional.
- Fecha de nacimiento, opcional y justificada.
- Fecha de inscripción.
- Estado del socio.
- Observaciones administrativas.
- Membresía contratada.

Solo debemos solicitar la información realmente necesaria para operar el servicio.

## 7.2. Búsqueda

El usuario podrá localizar socios por nombre, número de socio o teléfono.

Ejemplo:

El empleado escribe «Juan Pérez» y el programa muestra su ficha.

Al abrirla podrá consultar:

- Datos generales.
- Membresía vigente.
- Fecha de vencimiento.
- Historial de pagos.
- Historial de visitas.
- Renovaciones anteriores.

## 7.3. Edición

Podrá cambiar la información del socio respetando sus permisos.

Los cambios importantes deberán registrarse en una bitácora.

## 7.4. Baja de socio

Proponemos utilizar baja lógica, no eliminación inmediata.

Es decir, el socio puede marcarse como inactivo sin borrar sus pagos, visitas o historial.

Esto permitirá conservar la integridad de los reportes y cumplir las políticas de conservación que se establezcan.

# 8. ADMINISTRACIÓN DE MEMBRESÍAS

El gimnasio podrá crear sus propios planes.

Cada plan tendrá:

- Identificador.
- Nombre.
- Precio predeterminado.
- Duración.
- Descripción.
- Estado activo o inactivo.

Las membresías contratadas por los socios se almacenarán por separado del catálogo de planes.

Esto es importante porque cambiar el precio de un plan no debe modificar el importe histórico de una membresía ya vendida.

## 8.1. Nueva membresía

Ejemplo:

Juan Pérez contrata una membresía mensual de $350.

El empleado registra:

- Socio.
- Plan contratado.
- Fecha de inicio.
- Fecha de vencimiento.
- Precio aplicado.
- Estado.
- Usuario que realizó la operación.

El sistema calcula la fecha de vencimiento conforme a una regla que definiremos.

Debemos decidir expresamente si una membresía de 30 días incluye el día de inicio y en qué momento exacto deja de estar vigente.

## 8.2. Renovación

Cuando Juan regrese a renovar, el empleado seleccionará «Renovar membresía».

El programa deberá considerar si:

- La membresía anterior ya venció.
- Sigue activa.
- La nueva membresía debe empezar inmediatamente.
- Debe comenzar al terminar la anterior.

Estas reglas deben configurarse para evitar que una renovación haga perder días ya pagados.

## 8.3. Estados

Proponemos:

- Pendiente.
- Activa.
- Vencida.
- Suspendida.
- Cancelada.

Los estados y sus transiciones deberán definirse con precisión.

## 8.4. Avisos de vencimiento

El panel principal podrá mostrar membresías que vencerán pronto.

Por ejemplo, una lista de socios cuya membresía vence en los siguientes tres días.

En la primera versión estos avisos aparecerán dentro del programa. Las notificaciones automáticas por WhatsApp o correo se consideran funciones posteriores.

# 9. REGISTRO DE VISITAS AL GIMNASIO

Este módulo será importante porque permitirá saber cuántas veces asiste cada socio.

## 9.1. Registrar entrada

Cuando un socio llegue:

1. El empleado busca su nombre o número.
2. El programa muestra su membresía.
3. Comprueba si está activa.
4. Si está vigente, permite registrar una visita.
5. Guarda la fecha y hora.
6. Muestra una confirmación.

Ejemplo:

**Socio:** Juan Pérez

**Membresía:** Mensual

**Estado:** Activa

**Entrada:** 14/12/2026, 08:35

**Resultado:** Visita registrada.

## 9.2. Membresía vencida

Si Juan intenta ingresar con una membresía vencida, aparecerá una advertencia.

Ejemplo:

«La membresía de este socio venció. Consulte con el administrador.»

Debemos definir si el empleado podrá registrar una entrada excepcional y qué autorización necesitaría.

## 9.3. Evitar visitas duplicadas

Si el empleado presiona dos veces el botón «Registrar entrada», no queremos generar automáticamente dos visitas idénticas.

Podemos utilizar un identificador único por visita y una regla configurable sobre entradas repetidas en intervalos muy cortos.

La regla debe permitir casos legítimos, por ejemplo, si un socio sale y vuelve a entrar.

## 9.4. Historial

El programa mostrará:

- Visitas de hoy.
- Visitas de la semana.
- Visitas del mes.
- Visitas por socio.
- Visitas por tipo de membresía.
- Horarios de mayor asistencia.

No necesitamos un control de acceso electrónico en la primera versión. Más adelante podríamos evaluar lectores de códigos QR, códigos de barras u otros dispositivos.

# 10. PAGOS Y RENOVACIONES

El sistema deberá permitir registrar correctamente el dinero recibido.

## 10.1. Registro de pagos

Un pago tendrá:

- Identificador único.
- Socio.
- Membresía o concepto relacionado.
- Importe.
- Método de pago.
- Fecha y hora.
- Usuario que lo registró.
- Estado del movimiento.

Métodos propuestos:

- Efectivo.
- Transferencia.
- Tarjeta.
- Otro.

## 10.2. Pagos parciales

Queremos permitir pagos parciales cuando el negocio lo autorice.

Ejemplo:

Una membresía cuesta $500.

El socio paga $300 inicialmente.

El sistema registra:

- Total: $500.
- Abonado: $300.
- Pendiente: $200.

Días después paga los $200 restantes.

El saldo pasa a cero y ambos pagos permanecen en el historial.

## 10.3. Separación entre venta e ingreso

Es importante no confundir el valor de la membresía con el dinero realmente recibido.

Si vendemos una membresía de $500 y solamente recibimos $300, el reporte de ingresos cobrados debe mostrar $300.

Los $200 restantes aparecerán como cuenta pendiente.

## 10.4. Cancelaciones y devoluciones

No queremos borrar directamente un pago cuando haya un error.

Proponemos registrar anulaciones o movimientos compensatorios para conservar un historial verificable.

## 10.5. Auditoría

Si alguien modifica un precio, aplica un descuento o anula un movimiento, queremos guardar:

- Usuario.
- Fecha.
- Hora.
- Valor anterior.
- Valor nuevo.
- Motivo.

La autorización de descuentos y anulaciones debería depender del rol del empleado.

# 11. REPORTES DEL GIMNASIO

El administrador podrá consultar indicadores administrativos y operativos.

## 11.1. Reportes de ingresos

- Ingresos cobrados hoy.
- Ingresos semanales.
- Ingresos mensuales.
- Ingresos por tipo de membresía.
- Ingresos por método de pago.
- Ingresos registrados por empleado.

## 11.2. Reportes de socios

- Socios activos.
- Socios inactivos.
- Nuevos registros.
- Renovaciones.
- Socios con membresías vencidas.
- Socios próximos a vencer.

## 11.3. Reportes de asistencia

- Visitas por día.
- Visitas por semana.
- Visitas por mes.
- Socios con mayor asistencia.
- Visitas por plan.
- Horas de mayor afluencia.

## 11.4. Cuentas por cobrar

- Total pendiente.
- Adeudos por socio.
- Antigüedad de adeudos.
- Historial de abonos.

Los reportes deberán permitir seleccionar periodos y, en una etapa definida, exportar los resultados a PDF o CSV.

# 12. BASE DE DATOS LOCAL SQLITE

Cada computadora con una instalación autorizada tendrá su base de datos local.

La base deberá guardarse separada de los archivos ejecutables.

Ubicación propuesta para una instalación de un solo usuario de Windows:

`%LOCALAPPDATA%\GestionGym\datos\gimnasio.db`

Si varias cuentas del mismo Windows necesitan utilizar el sistema, evaluaremos una carpeta de datos por equipo, con permisos apropiados, o un servicio local.

No debemos guardar la base dentro de Program Files porque esa ubicación está destinada a los archivos del programa.

Tampoco debemos compartir directamente un archivo SQLite entre computadoras por una carpeta de red.

## 12.1. Tablas principales propuestas

**negocios**

- id_negocio (PK).
- nombre.
- telefono.
- configuracion.
- fecha_alta.
- estado.

**sucursales**

- id_sucursal (PK).
- id_negocio (FK).
- nombre.
- direccion.
- estado.

**usuarios**

- id_usuario (PK).
- id_negocio (FK).
- nombre.
- identificador_acceso.
- hash_contrasena.
- estado.

**roles**

- id_rol (PK).
- id_negocio (FK).
- nombre.

**permisos**

- id_permiso (PK).
- codigo.
- descripcion.

**usuarios_roles / roles_permisos**

Tablas para asignar roles y permisos específicos.

**socios**

- id_socio (PK).
- id_negocio (FK).
- nombre.
- telefono.
- correo.
- fecha_alta.
- estado.

**planes**

- id_plan (PK).
- id_negocio (FK).
- nombre.
- duracion_dias.
- precio.
- estado.

**membresias**

- id_membresia (PK).
- id_socio (FK).
- id_plan (FK).
- fecha_inicio.
- fecha_fin.
- precio_contratado.
- estado.

**visitas**

- id_visita (PK).
- id_socio (FK).
- id_membresia (FK).
- fecha_hora.
- id_usuario (FK).
- estado.

**cargos**

- id_cargo (PK).
- id_socio (FK).
- concepto.
- total.
- saldo.
- estado.

**pagos**

- id_pago (PK).
- id_cargo (FK).
- monto.
- metodo_pago.
- fecha_hora.
- id_usuario (FK).
- estado.

**auditoria**

- id_evento (PK).
- id_negocio.
- id_usuario.
- accion.
- entidad.
- identificador_registro.
- fecha_hora.
- detalles.

**cola_sincronizacion**

- id_evento (PK).
- id_negocio.
- entidad.
- identificador_registro.
- operacion.
- version.
- contenido.
- estado_envio.
- intentos.
- fecha_creacion.

Todos los nombres y campos son preliminares. Antes de programar debemos diseñar formalmente las relaciones, índices, restricciones y migraciones.

Los registros sincronizables utilizarán identificadores globales para evitar colisiones entre equipos.

Los importes monetarios deberán representarse con tipos numéricos exactos, evitando cálculos financieros con `float`.

# 13. FUNCIONAMIENTO SIN INTERNET

Este es uno de los requisitos más importantes.

Ejemplo:

Un gimnasio tiene instalada nuestra aplicación.

A las 9:00 de la mañana falla el internet.

Durante las siguientes horas registra:

- 15 visitas.
- 3 renovaciones.
- 2 socios nuevos.
- 4 pagos.

El programa debe continuar trabajando normalmente.

Los datos se guardarán en SQLite, junto con la información necesaria para sincronizarlos posteriormente.

La ausencia de internet no deberá impedir consultar socios existentes, registrar nuevas operaciones o generar reportes locales.

## 13.1. Cola persistente

Cada movimiento que deba enviarse al servidor generará un evento de sincronización.

Este evento debe guardarse en la misma transacción que la operación principal.

Por ejemplo, al registrar un pago:

1. Comienza la transacción local.
2. Guarda el pago.
3. Actualiza la información financiera correspondiente.
4. Crea el evento de sincronización.
5. Confirma toda la transacción.

Si falla cualquier parte antes de confirmar, no debe quedar un pago sin su evento pendiente.

## 13.2. Reconexión

Cuando vuelve internet:

1. El programa detecta conectividad con nuestra API.
2. Consulta los movimientos pendientes.
3. Los envía de forma segura.
4. El servidor verifica la licencia, identidad, negocio y permisos.
5. Comprueba si el identificador del evento ya fue procesado.
6. Aplica la operación si corresponde.
7. Devuelve una confirmación.
8. El programa marca el movimiento como sincronizado.
9. Descarga actualizaciones autorizadas de otros equipos.

## 13.3. Evitar movimientos duplicados

Si un pago se envía y el servidor lo guarda, pero se pierde la respuesta por un corte de conexión, el cliente podría intentar enviarlo nuevamente.

Por eso cada operación tendrá un identificador único.

El servidor deberá reconocer que ya procesó ese evento y evitar registrar dos veces el mismo pago.

La API debe implementar operaciones idempotentes y reglas de integridad en la base de datos.

## 13.4. Varias computadoras

Si un gimnasio tiene varias computadoras autorizadas, cada una podrá registrar movimientos locales.

Sin embargo, si ambas están desconectadas, no podremos garantizar que conozcan inmediatamente los cambios realizados en la otra.

Por ejemplo, dos empleados podrían renovar la misma membresía por separado.

Por ello debemos definir reglas para detectar duplicaciones, conflictos y cambios simultáneos.

La sincronización no debe limitarse a ordenar registros por fecha; debe comprobar su significado y consistencia.

# 14. NUESTRO VPS Y LA BASE CENTRAL

Nuestro VPS alojará la API y la base de datos central.

Queremos utilizar un esquema multicliente para que un solo servidor pueda atender a diferentes gimnasios.

Cada gimnasio tendrá un identificador único.

Ejemplo:

- Gimnasio Titan: negocio 001.
- Gimnasio Evolution: negocio 002.
- Gimnasio Power: negocio 003.

Aunque se utilice el mismo motor MySQL, sus datos deberán permanecer aislados.

El gimnasio Titan no podrá consultar información de Evolution.

La API aplicará la identificación del negocio y las comprobaciones de autorización en todas las operaciones.

No bastará con ocultar información en la pantalla.

La capacidad real del VPS se evaluará mediante mediciones de carga, consumo de memoria, uso de disco y crecimiento de datos.

# 15. PANEL WEB PARA EL DUEÑO

Los clientes con suscripción mensual podrán acceder a un panel web desde su celular.

La idea es que el dueño consulte su negocio aunque no esté físicamente en el gimnasio.

El panel mostrará:

- Socios activos.
- Membresías vigentes.
- Membresías por vencer.
- Nuevos socios.
- Visitas registradas.
- Ingresos cobrados.
- Adeudos pendientes.
- Última sincronización.

Inicialmente, este panel será de solo lectura.

Ejemplo:

El dueño está fuera del gimnasio y quiere saber cuánto dinero ingresó durante el día.

Abre su navegador, inicia sesión y consulta el reporte correspondiente.

El sistema mostrará claramente la fecha de la última sincronización para evitar que confunda información atrasada con datos en tiempo real.

# 16. SUSCRIPCIÓN MENSUAL Y FUNCIONES ADICIONALES

Queremos separar la compra permanente del software de los servicios que generan costos continuos.

**Licencia permanente:** permite utilizar las funciones locales del gimnasio.

**Suscripción mensual:** permite acceder a servicios adicionales de infraestructura y soporte.

Beneficios propuestos de la suscripción:

- Sincronización con nuestro VPS.
- Respaldos en la nube.
- Panel web desde el celular.
- Soporte remoto.
- Actualizaciones según la política comercial.
- Hasta tres visitas presenciales anuales dentro de una zona de cobertura definida.

Si el cliente cancela la mensualidad:

- Conserva su programa local.
- Conserva sus datos locales.
- Puede registrar socios.
- Puede administrar membresías.
- Puede registrar pagos y visitas.
- Puede generar reportes locales.
- Puede crear respaldos locales.

Lo que se suspendería serían los servicios adicionales contratados.

Debemos definir el proceso de exportación y el periodo de conservación de datos remotos antes de eliminarlos.

La propuesta inicial es permitir una retención temporal de hasta 90 días tras la cancelación, pero requiere validación contractual y legal.

# 17. PRECIOS COMERCIALES PROPUESTOS

Los precios que hemos contemplado son:

| Producto o servicio | Precio |
|---|---:|
| Licencia permanente, primera computadora | $3,490 MXN |
| Computadora adicional del mismo gimnasio | $1,100 MXN |
| Suscripción mensual | $349 MXN |
| Reinstalación o traslado asistido | $650 MXN |

Estos precios no son definitivos.

Debemos comprobar los costos reales de soporte, almacenamiento, impuestos, desplazamientos e infraestructura.

También debemos definir qué incluye exactamente la instalación inicial y si los importes incluyen IVA.

## 17.1. Computadoras adicionales

Si un gimnasio tiene dos recepcionistas utilizando equipos distintos, deberá adquirir la licencia correspondiente para cada computadora autorizada.

La suscripción en la nube se plantea por negocio y cubriría sus computadoras licenciadas, sujeta a límites razonables de uso que debemos definir.

## 17.2. Traslado de computadora

Si una computadora se descompone, el cliente podrá solicitar trasladar su licencia a otra.

No queremos obligarlo a comprar nuevamente la licencia principal por cambiar un equipo dañado.

Se desactivará la instalación anterior y se autorizará la nueva, mediante un procedimiento de recuperación.

La asistencia de reinstalación puede tener costo, dependiendo de la garantía, modalidad y causa del problema.

# 18. GARANTÍA DEL SOFTWARE

Queremos ofrecer una garantía comercial inicial de 90 días.

La idea es cubrir errores reproducibles atribuibles al software que afecten las funciones contratadas.

Por ejemplo:

- Un formulario que no guarda correctamente.
- Un cálculo incorrecto de saldos.
- Una función documentada que falla.
- Un error en una actualización.
- Un problema de integridad causado por un defecto de programación.

La garantía no debe confundirse con capacitación ilimitada, compra de hardware o desarrollo de nuevas funciones.

No obstante, sus condiciones definitivas deben respetar los derechos legales del consumidor y revisarse antes de la venta.

También debemos definir tiempos de atención, procedimientos para reportar fallas y responsabilidades cuando exista pérdida de información.

# 19. SOPORTE TÉCNICO

Quiero poder atender a los clientes sin trasladarme físicamente por cualquier error pequeño.

Proponemos ofrecer:

- Soporte por WhatsApp.
- Llamadas.
- Videollamadas.
- Asistencia remota autorizada.
- Visitas presenciales cuando corresponda.

El soporte remoto permitirá diagnosticar problemas comunes sin desplazamientos.

El acceso remoto deberá realizarse con conocimiento y autorización del cliente.

No queremos instalar accesos ocultos ni mecanismos que permitan entrar a su computadora sin permiso.

# 20. HERRAMIENTAS DE DIAGNÓSTICO

Dentro del sistema queremos incorporar una sección protegida para soporte.

Funciones propuestas:

- Consultar versión instalada.
- Revisar estado de licencia.
- Comprobar conexión con la API.
- Consultar sincronizaciones pendientes.
- Revisar registros de errores.
- Ejecutar pruebas de integridad de SQLite.
- Crear respaldos seguros.
- Exportar información de diagnóstico.
- Consultar el resultado de la última copia de seguridad.

El programa podrá generar un paquete de diagnóstico con información técnica.

No debería incluir contraseñas, claves privadas o datos personales innecesarios.

# 21. ¿DÓNDE QUEDARÁN LOS DATOS?

Separaremos el programa de sus archivos de datos.

Ejemplo de organización:

**Archivos del programa:**

`C:\Program Files\GestionGym\`

**Datos locales:**

`%LOCALAPPDATA%\GestionGym\datos\`

**Registros técnicos:**

`%LOCALAPPDATA%\GestionGym\logs\`

**Respaldos:**

Carpeta independiente y configurable, preferentemente con una copia fuera de la computadora.

Estas rutas son propuestas. La ubicación final dependerá del modelo de instalación y de los usuarios que necesiten acceder.

Esto permitirá actualizar el programa sin eliminar automáticamente los datos del gimnasio.

# 22. RESPALDOS LOCALES

Queremos que todos los clientes tengan respaldos locales, incluso sin suscripción.

La propuesta inicial consiste en conservar siete copias automáticas rotativas.

Sin embargo, debemos definir si serán siete copias diarias y qué ocurrirá cuando el equipo permanezca apagado varios días.

Cada copia debe tener:

- Fecha y hora.
- Identificador del gimnasio.
- Versión de la base de datos.
- Estado de verificación.
- Información necesaria para restaurarla.

La copia deberá realizarse utilizando mecanismos compatibles con SQLite.

No conviene copiar únicamente el archivo `.db` de forma indiscriminada mientras la base se encuentra abierta, especialmente si utiliza el modo WAL.

También queremos una función para exportar una copia cifrada a una memoria USB o a otro dispositivo.

# 23. RESPALDOS EXTERNOS Y EN LA NUBE

Los gimnasios con suscripción podrán disponer de respaldos remotos.

Queremos tres niveles de protección:

**Nivel 1: Base local.**

La computadora conserva los datos de trabajo.

**Nivel 2: Respaldos locales.**

Se generan copias recuperables independientes de la base activa.

**Nivel 3: Respaldos externos.**

Nuestro servidor guarda copias cifradas en un almacenamiento independiente del VPS.

La sincronización con el servidor no sustituye los respaldos.

Si un usuario elimina accidentalmente información y ese cambio se sincroniza, también podríamos necesitar un respaldo histórico para recuperarla.

Como propuesta inicial, queremos respaldos diarios del servidor con retención de 30 días.

Es necesario probar periódicamente las restauraciones y definir cuánto tiempo máximo de información podría perderse si ocurre un desastre.

# 24. QUÉ PASA SI FALLA EL PROGRAMA

## Caso A: Se cierra inesperadamente

El programa deberá registrar el error técnico.

Al abrir nuevamente, comprobará que los datos y transacciones estén consistentes.

## Caso B: Falla una actualización

Queremos conservar respaldos previos y contar con un procedimiento de recuperación.

Las migraciones de la base deberán probarse antes de instalar actualizaciones en clientes.

## Caso C: Se daña la base de datos

Se verificará su integridad y se intentará restaurar una copia válida.

No debemos modificar directamente la base original sin preservar una copia.

## Caso D: Se descompone la computadora

Se instala el programa en otro equipo autorizado.

Se recupera la información desde un respaldo externo, una copia local disponible o los datos ya sincronizados.

Si el disco se destruye y no existen copias externas ni información sincronizada, no podemos garantizar que los datos sean recuperables.

# 25. MEDIDAS DE SEGURIDAD

Queremos desarrollar seguridad desde el inicio.

## 25.1. Contraseñas

Las contraseñas de empleados deberán almacenarse utilizando mecanismos especializados de hash para contraseñas.

No queremos guardar contraseñas legibles en SQLite ni en MySQL.

## 25.2. Permisos

Proponemos los roles iniciales:

**Administrador:**

- Administra el gimnasio.
- Gestiona usuarios.
- Configura planes.
- Consulta todos los reportes.
- Autoriza descuentos y anulaciones.
- Administra respaldos y configuraciones.

**Empleado:**

- Registra socios.
- Consulta membresías.
- Registra entradas.
- Registra pagos autorizados.
- Consulta únicamente los reportes permitidos.

Los permisos deberán comprobarse en la lógica de la aplicación y en la API, no solamente ocultando botones.

## 25.3. Protección de SQLite

Queremos evaluar el uso de SQLCipher u otra solución adecuada para cifrar la base de datos local.

Debemos analizar cómo proteger las claves de cifrado sin impedir que el cliente legítimo recupere sus datos.

## 25.4. Protección del VPS

Proponemos:

- HTTPS.
- Firewall.
- Acceso administrativo restringido.
- Credenciales individuales.
- Actualizaciones de seguridad.
- Registro de accesos.
- Control de solicitudes.
- Copias de seguridad cifradas.
- Separación de permisos entre servicios.

## 25.5. Protección contra manipulación

El servidor no debe aceptar cualquier dato enviado por la computadora.

Debe validar operaciones, permisos, identificadores y reglas financieras.

También necesitamos decidir cómo detectar alteraciones locales, teniendo presente que ningún mecanismo puede garantizar integridad absoluta cuando una computadora permanece desconectada y está bajo control de un tercero.

## 25.6. Revisión de seguridad con IA

Queremos utilizar ChatGPT y Claude Code como herramientas de desarrollo y revisión.

Ambos podrían analizar:

- Consultas SQL.
- Permisos.
- Validaciones.
- Autenticación.
- Sincronización.
- Exposición de datos.
- Seguridad de licencias.
- Manejo de excepciones.

Pero el código también deberá someterse a pruebas automatizadas y, antes de una comercialización importante, a una evaluación de seguridad independiente.

# 26. PANEL ADMINISTRATIVO PARA NOSOTROS

Como desarrolladores y proveedores del programa, necesitaremos nuestro propio panel privado.

Desde ahí queremos:

- Dar de alta gimnasios clientes.
- Generar licencias.
- Consultar equipos activados.
- Autorizar equipos adicionales.
- Gestionar transferencias.
- Consultar suscripciones.
- Revisar estado de servicios cloud.
- Registrar solicitudes de soporte.
- Supervisar disponibilidad de nuestro servidor.

Ese panel no debe permitir consultar automáticamente los datos privados de los socios de todos los gimnasios.

La administración comercial de licencias debe estar separada de los datos operativos de cada negocio.

# 27. DOMINIO E INFRAESTRUCTURA

Contamos con un VPS y posiblemente podamos aprovechar un dominio administrado por un amigo bajo el proyecto Altamar.

Necesitamos verificar que podamos configurar subdominios para:

- API del programa.
- Panel web.
- Administración de licencias.

No necesitamos comprar inmediatamente otro dominio si el actual permite estas configuraciones.

La comunicación deberá usar HTTPS y certificados válidos para los servicios web.

Por ahora hemos decidido no contratar un certificado comercial de firma de código para el instalador de Windows.

Sabemos que esto puede provocar advertencias de seguridad al instalarlo y que no debemos intentar ocultarlas ni recomendar a los clientes desactivar sus protecciones.

# 28. ACTUALIZACIONES DEL PROGRAMA

Queremos que las actualizaciones del ejecutable sean independientes de la sincronización de los datos.

Una cosa es sincronizar visitas y pagos; otra distinta es actualizar la aplicación.

Propuesta:

1. El sistema consulta si existe una versión nueva.
2. Descarga el paquete autorizado.
3. Verifica su integridad y autenticidad.
4. Conserva la posibilidad de recuperación.
5. Cierra el programa de manera segura.
6. Instala la actualización.
7. Ejecuta migraciones controladas si son necesarias.
8. Abre la versión actualizada.

No queremos reemplazar archivos de forma insegura ni dañar la base local por una actualización incompleta.

# 29. RENDIMIENTO Y OPTIMIZACIÓN

Queremos que el software funcione de manera fluida en computadoras sencillas.

Propondremos:

- Consultas SQL con índices adecuados.
- Tablas con paginación.
- Búsquedas eficientes.
- Procesamiento en segundo plano para operaciones lentas, sin bloquear la interfaz.
- Reutilización razonable de recursos.
- Cachés únicamente donde aporten beneficio.
- Registros de errores controlados.

Utilizaremos estructuras de datos de Java cuando corresponda:

- `ArrayList` para colecciones en memoria.
- `HashMap` para búsquedas por identificador.
- Colas persistentes para sincronización.
- Otras estructuras según los requerimientos.

Las estructuras en memoria no sustituirán el almacenamiento persistente de operaciones críticas.

Los objetivos de consumo de RAM y velocidad deberán fijarse y comprobarse mediante pruebas reales.

# 30. PLAN DE DESARROLLO

Queremos desarrollar el proyecto por etapas, trabajando aproximadamente seis horas diarias.

## Fase 1. Preparación

- Crear repositorio Git.
- Configurar el entorno Java.
- Instalar JavaFX y dependencias.
- Definir estructura de carpetas.
- Crear proyecto inicial.
- Configurar SQLite.
- Diseñar migraciones.
- Preparar pruebas básicas.

## Fase 2. Interfaz inicial

- Pantalla de bienvenida.
- Inicio de sesión.
- Pantalla principal.
- Menús.
- Temas visuales.
- Gestión de errores.

## Fase 3. Módulos del gimnasio

- Socios.
- Planes.
- Membresías.
- Visitas.
- Cobros.
- Abonos.
- Reportes.
- Usuarios y permisos.

## Fase 4. Seguridad y respaldos locales

- Contraseñas.
- Permisos.
- Bitácora.
- Comprobaciones de integridad.
- Copias de seguridad.
- Recuperación de datos.

## Fase 5. Instalador y licencias

- Empaquetado de JavaFX.
- Creación del instalador.
- Activación de licencias.
- Autorización offline.
- Transferencia entre equipos.

## Fase 6. Servidor

- API Spring Boot.
- MySQL.
- Autenticación.
- Aislamiento de datos.
- Sincronización.
- Registro de errores.

## Fase 7. Panel web y suscripción

- Inicio de sesión web.
- Indicadores.
- Reportes de consulta.
- Estado de sincronización.
- Gestión de suscripciones.

## Fase 8. Pruebas

- Pruebas funcionales.
- Pruebas sin internet.
- Recuperación de conexión.
- Pagos duplicados.
- Restauración de respaldos.
- Reinstalación.
- Seguridad.
- Compatibilidad con computadoras modestas.

Una meta inicial de cuatro semanas puede servir para un prototipo local limitado, pero no debe tomarse como garantía para terminar el producto comercial completo.

# 31. PRUEBA REAL DEL SISTEMA

Antes de instalarlo en un gimnasio cliente, queremos realizar pruebas en nuestras propias computadoras.

Ejemplo:

**Computadora 1**

- Registramos 10 socios.
- Creamos cinco membresías.
- Registramos 20 visitas.
- Registramos pagos.

**Computadora 2**

- Instalamos otra licencia autorizada.
- Descargamos los datos sincronizados.
- Comprobamos que las operaciones coincidan.

Después desconectaremos ambos equipos de internet.

Registraremos movimientos distintos en cada uno.

Al recuperar la conexión, verificaremos que no existan duplicados, pérdidas ni saldos incorrectos.

También simularemos fallas del servidor, pérdida de respuestas, cierre inesperado del programa y restauración de datos.

No consideraremos terminada la sincronización únicamente porque funcione en una prueba sencilla.

# 32. CONDICIONES COMERCIALES QUE DEBEMOS TERMINAR DE DEFINIR

Antes de vender el sistema debemos preparar documentos claros que expliquen:

- Qué está comprando el gimnasio.
- Qué funciones pertenecen a la licencia permanente.
- Cuántas computadoras puede activar.
- Qué incluye la instalación inicial.
- Qué incluye la suscripción.
- Cuáles son sus límites.
- Cómo funciona la cancelación.
- Qué sucede con los datos almacenados en la nube.
- Qué cubre la garantía.
- Qué no cubre.
- Cómo se solicita soporte.
- Cuál es la zona de visitas presenciales.
- Qué costos adicionales pueden existir.
- Qué política se aplica a las actualizaciones.
- Cómo se trasladan licencias.
- Cómo se exportan y recuperan los datos.

También debemos preparar un aviso de privacidad y revisar las obligaciones aplicables en México.

No queremos publicar promesas comerciales antes de comprobar que podemos cumplirlas.

# 33. RESULTADO QUE QUEREMOS OBTENER

Al terminar el proyecto queremos poder entregar un producto donde el dueño del gimnasio únicamente tenga que:

1. Descargar el instalador.
2. Instalarlo.
3. Introducir su licencia.
4. Configurar su gimnasio.
5. Registrar a sus empleados.
6. Crear sus planes.
7. Registrar socios.
8. Registrar visitas.
9. Controlar pagos y membresías.
10. Consultar reportes.

Todo esto deberá funcionar localmente.

Si contrata la suscripción:

11. Activa la sincronización.
12. Consulta información desde su celular.
13. Dispone de los servicios de respaldo remoto.
14. Recibe soporte conforme al plan.

Si cancela la suscripción, conserva el funcionamiento de su programa local.

El objetivo es que el software sea fácil para el cliente y que nosotros podamos instalarlo, mantenerlo, actualizarlo y diagnosticar fallas sin depender de procedimientos improvisados.

---

# 34. EVALUACIÓN QUE QUIERO PEDIRLE A CLAUDE

Claude, necesito que revises todo este proyecto **exclusivamente desde la perspectiva del sistema de gimnasios**.

Actúa como arquitecto de software sénior, desarrollador Java, especialista en bases de datos y revisor de seguridad.

No quiero una respuesta complaciente. Quiero que detectes problemas reales y me digas cómo corregirlos antes de comenzar a programar.

Analiza especialmente:

1. Si la arquitectura JavaFX + SQLite + Spring Boot + MySQL es correcta.
2. Si el diseño de la base de datos está completo y bien normalizado.
3. Qué relaciones, restricciones e índices nos faltan.
4. Si la sincronización offline está bien planteada.
5. Cómo evitar duplicados de visitas, pagos y renovaciones.
6. Qué debe pasar cuando dos computadoras modifican el mismo socio o membresía.
7. Cómo implementar licencias permanentes con activación mediante clave.
8. Qué medidas de seguridad deben ser obligatorias desde la primera versión.
9. Cómo proteger la base local y los respaldos.
10. Cómo empaquetar correctamente una aplicación JavaFX para Windows.
11. Qué fallas podrían ocurrir durante actualizaciones y reinstalaciones.
12. Si nuestro VPS puede atender varias instalaciones sin cambios importantes de arquitectura.
13. Si el precio de $349 MXN mensuales resulta sostenible considerando respaldo, soporte y visitas.
14. Qué funciones conviene retirar del MVP para terminar antes.
15. Qué orden de desarrollo recomendarías.
16. Qué pruebas de integración, recuperación y seguridad deberíamos ejecutar.
17. Cuánto tiempo podría llevarnos un prototipo local, un piloto y una versión comercial estable.

Finalmente, quiero que me entregues:

- Una calificación de viabilidad de 1 a 10.
- Una calificación de complejidad técnica de 1 a 10.
- Los diez principales riesgos del proyecto.
- Un esquema mejorado de base de datos.
- Una arquitectura técnica recomendada.
- Un MVP realista.
- Un calendario por fases.
- Una lista de decisiones que debemos tomar antes de programar.

**Quiero construir un programa profesional para vender a gimnasios reales, no solamente un proyecto escolar.**

Por eso, si encuentras errores de diseño, contradicciones, funciones demasiado costosas o decisiones poco seguras, necesito que me lo expliques con ejemplos concretos y alternativas prácticas.