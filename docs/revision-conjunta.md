# Revisión conjunta de Codex y Claude

## Se conservó de Codex
Tarjeta única con tabla y acciones, símbolo de la app, bienvenida más clara y textos para lectores de pantalla.

## Se cambió
Volvió el menú lateral y se aplicó el diseño de referencia del proyecto, con modo claro y oscuro.

## Fallas de fondo corregidas, cada una con prueba
- Una edición con datos viejos ya no borra los cambios de otra persona (migración V3).
- Se crea y verifica un respaldo antes de actualizar una base existente.
- Los errores se guardan en `logs`, dentro de la carpeta de datos.

## Criterio del panel
Solo muestra datos reales. Lo que depende de módulos sin terminar dice "Próximamente".
Las notificaciones y el usuario de la barra superior se agregarán con el acceso de usuarios.
