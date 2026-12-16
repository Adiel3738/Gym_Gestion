# Respaldos

## En el equipo
- Cada registro se guarda al momento en `gimnasio.db`.
- Cada minuto, si hubo cambios, se renueva la copia del día: `respaldos/gimnasio-diario-AAAA-MM-DD.db`. También al cerrar.
  Con bases muy grandes se espacia más.
- Cada copia se revisa antes de reemplazar la anterior. Se conservan los últimos 7 días **con uso**, no siete días de calendario.
- Están en el mismo disco: protegen de errores y archivos dañados, no de perder la computadora. Para eso es la otra carpeta.

## En Google Drive o una USB
1. Para usar Drive, instala [Google Drive para computadoras](https://www.google.com/drive/download/) y entra con la
   cuenta del gimnasio. Aparecerá una unidad con la carpeta *Mi unidad*. OneDrive también funciona.
2. En **Configuración → Respaldos → En Google Drive o una USB**, pulsa **Elegir carpeta**.

- Ahí se crea una carpeta con el nombre del gimnasio y las copias de los últimos 7 días con uso.
- Si hay cambios se renueva cada 30 minutos, al cerrar el programa y con **Copiar ahora**. Drive la sube por su cuenta: la
  app solo confirma que quedó en la carpeta, no que terminó de subirse a internet.
- Si no se conecta la USB, se sigue intentando. Tras un día sin copia aparece un aviso en la campana.
- La copia no está cifrada: contiene los datos de los socios. No compartas esa carpeta.

## En la web
- Se configura en **Configuración → Respaldos**, solo con una cuenta de administrador.
- Cada 5 minutos se sube lo pendiente. Sin internet se sigue trabajando y se sube al regresar la conexión.
- Antes de configurarla, los registros ya se acumulan en la cola; al conectarla se sube todo.
- Si cambia la dirección del servidor, se vuelve a enviar todo.
- Tras un día sin poder subir, o si falla la copia local, aparece un aviso en la campana.

## Restaurar
- **En la misma computadora:** Configuración → Respaldos → **Restaurar**. Elige una copia de la lista o búscala en Drive o
  en la USB, revisa el gimnasio, los socios y el último movimiento, y confirma con tu contraseña.
- **En una computadora nueva:** instala el programa y, en la primera pantalla, pulsa **¿Ya usabas el programa? Recupera
  tu respaldo**. Después vuelve a elegir la carpeta de Drive o la USB.

Antes de restaurar se guarda una copia `gimnasio-antes-de-restaurar-….db`, así que se puede regresar. El archivo elegido no
se modifica. Si es de una versión anterior, se actualiza solo; si es de una más nueva, primero hay que actualizar el programa.

Al terminar se entra con las cuentas y contraseñas que tenía esa copia. Lo registrado después ya no aparece en el equipo.
Con la web configurada se vuelve a subir todo, pero lo posterior que ya había recibido sigue en el servidor.

## Límites conocidos
- Todavía no hay restauración automática desde la web ni sincronización entre varias computadoras.
- La clave web se guarda sin cifrar en `gimnasio.db`. Solo permite enviar registros, no consultarlos. Si se pierde el
  equipo, revócala en el servidor.
