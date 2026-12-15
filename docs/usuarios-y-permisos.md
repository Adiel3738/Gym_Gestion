# Usuarios y permisos

| Acción | Administrador | Empleado |
|---|:---:|:---:|
| Buscar, registrar y editar socios | Sí | Sí |
| Dar de baja o reactivar socios | Sí | No |
| Administrar cuentas | Sí | No |
| Ver la bitácora | Sí | No |

- Los permisos se revisan en `aplicacion`, en cada operación; ocultar botones es solo una ayuda visual.
- Contraseñas y códigos de recuperación se guardan con Argon2id, nunca legibles.
- Cinco intentos fallidos bloquean la cuenta un minuto.
- El primer administrador recibe un código de recuperación de un solo uso.
- Siempre queda al menos un administrador activo.
- Cada cambio y su renglón en la bitácora se guardan en la misma transacción.

Límite conocido: la base aún no está cifrada. Quien controle Windows puede copiarla o modificarla por fuera.
