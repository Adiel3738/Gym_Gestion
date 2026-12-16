# Usuarios y permisos

| Acción | Administrador | Empleado |
|---|:---:|:---:|
| Buscar, registrar y editar socios | Sí | Sí |
| Dar de baja o reactivar socios | Sí | No |
| Importar una lista de socios | Sí | No |
| Eliminar a todos los socios, con contraseña | Sí | No |
| Cobrar membresías | Sí | Sí |
| Registrar entradas y cobrar visitas sueltas | Sí | Sí |
| Anular la visita de un socio, con motivo | Sí | No |
| Crear planes y cambiar precios, también el de la visita suelta | Sí | No |
| Ver cobros e ingresos, y cancelar cobros | Sí | No |
| Ver reportes | Sí | No |
| Administrar cuentas | Sí | No |
| Ver la bitácora | Sí | No |
| Ver, configurar y restaurar respaldos | Sí | No |

- Los permisos se revisan en `aplicacion`, en cada operación; ocultar botones es solo una ayuda visual.
- Contraseñas y códigos de recuperación se guardan con Argon2id, nunca legibles.
- Cinco intentos fallidos bloquean la cuenta un minuto.
- El primer administrador recibe un código de recuperación de un solo uso.
- Siempre queda al menos un administrador activo con código de recuperación. Cada administrador genera el suyo en su menú.
- El permiso se revisa otra vez dentro de la transacción que guarda el cambio.
- Si alguien pierde el acceso con la sesión abierta, vuelve a la pantalla de entrada y se descarta lo cargado.
- Cada cambio y su renglón en la bitácora se guardan en la misma transacción.

## Límites conocidos

La primera vez que se abre esta versión, quien esté frente al equipo crea la cuenta de administrador. El dueño debe
hacerlo personalmente al instalar o actualizar. Se cerrará con la activación de licencia.

La base aún no está cifrada. Quien controle Windows puede copiarla o modificarla por fuera.
