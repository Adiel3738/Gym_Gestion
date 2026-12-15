# Respaldos

## En el equipo
- Cada registro se guarda al momento en `gimnasio.db`.
- Cada minuto, si hubo cambios, se renueva la copia del día: `respaldos/gimnasio-diario-AAAA-MM-DD.db`. También al cerrar.
  Con bases muy grandes se espacia más.
- Cada copia se revisa antes de reemplazar la anterior. Se conservan los últimos 7 días **con uso**, no siete días de calendario.
- Están en el mismo disco: protegen de errores y archivos dañados, no de perder la computadora. Para eso es la web.

## En la web
- Se configura en **Configuración → Respaldos**, solo con una cuenta de administrador.
- Cada 5 minutos se sube lo pendiente. Sin internet se sigue trabajando y se sube al regresar la conexión.
- Antes de configurarla, los registros ya se acumulan en la cola; al conectarla se sube todo.
- Si cambia la dirección del servidor, se vuelve a enviar todo.
- Tras un día sin poder subir, o si falla la copia local, aparece un aviso en la campana.

## Restaurar una copia local
1. Cierra Gestión Gym.
2. En la carpeta de datos, mueve a otro lugar `gimnasio.db`, `gimnasio.db-wal` y `gimnasio.db-shm`. No los borres.
3. Copia el respaldo elegido a la carpeta de datos con el nombre `gimnasio.db` y abre el programa.

Lo registrado después de esa copia no estará en el equipo. Si la web ya lo había recibido, sigue en el servidor.

## Límites conocidos
- Todavía no hay restauración automática desde la web ni sincronización entre varias computadoras.
- La clave web se guarda sin cifrar en `gimnasio.db`. Solo permite enviar registros, no consultarlos. Si se pierde el
  equipo, revócala en el servidor.
