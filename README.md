# Gestión Gym

Sistema de gestión para gimnasios desarrollado en Java y JavaFX, con control de socios, membresías, asistencias, pagos y reportes. Incluye base de datos SQLite, funcionamiento sin internet y sincronización opcional con la nube.

- `escritorio/`: aplicación de Windows (Java 25, JavaFX, SQLite). Se abre en NetBeans.
- `servidor/`: API y base central (Spring Boot, MySQL). Aún no tiene código.
- `docs/`: idea original, arquitectura, decisiones pendientes y avance.

## Ver la aplicación
NetBeans: File > Open Project > `escritorio`, y luego Run (F6).

La base de desarrollo queda en `escritorio/datos-desarrollo/gimnasio.db`.
Las contraseñas y llaves del VPS nunca se guardan en esta carpeta.
