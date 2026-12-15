# Arquitectura y diseño

## Clean Architecture
Las dependencias apuntan hacia el dominio:

- `dominio`: socios, gimnasios y sus reglas. No conoce SQLite ni JavaFX.
- `aplicacion`: lo que el sistema sabe hacer y los contratos de datos que necesita.
- `infraestructura`: cumple esos contratos. Hoy con SQLite; después también la API y las licencias.
- `presentacion`: ventanas y controladores de JavaFX.
- `Composicion`: el único lugar que conecta las capas.

`ArquitecturaTest` falla si una capa usa algo que no le corresponde.
Solo se crea una interfaz cuando separa capas; no una por cada clase.

## Vistas estilo Apple
Modo claro y oscuro, menú lateral, acento morado, tarjetas de color por función y formularios en hojas centradas.
Se usa Segoe UI porque la licencia de la tipografía de Apple no permite incluirla en apps para Windows.
Los colores y formas comunes están en `ui/estilos.css`.
