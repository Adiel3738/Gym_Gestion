# Importar a los socios que ya tiene el gimnasio

En **Socios → Importar socios**, con una cuenta de administrador:

1. Elige el Excel (`.xlsx` o `.csv`) o pega la lista copiada de WhatsApp.
2. Pulsa **Revisar lista**. Todavía no se guarda nada.
3. Corrige lo necesario con **Volver a la lista** y pulsa **Importar**.

## Cómo debe venir la lista
Solo el nombre es obligatorio.

**Excel:** una fila con títulos y un socio por fila. Se lee la primera hoja con datos. Reconoce títulos comunes: *Nombre,
Apellidos, Teléfono* o *Celular, Correo, Pagado hasta* o *Vencimiento, Número, Plan* y *Observaciones*. Las demás columnas
se guardan en observaciones. **Guardar plantilla** crea un Excel con los títulos listos.

**WhatsApp:** un socio por renglón, por ejemplo `Ana López 55 1234 5678 vence 20/12/2026`. El teléfono o la fecha también
pueden ir en el renglón siguiente. Sin año, se usa la fecha más cercana.

Las fechas se leen como día/mes/año y deben ser **hasta cuándo está pagado**, no el día en que pagó.

## Estados de la revisión
| Estado | Se importa | Significado |
|---|---|---|
| Listo | Sí | Sin dudas |
| Revisar | Sí | Conviene confirmar lo que dice la nota |
| Repetido | No | Ya está registrado o aparece antes en la lista |
| Corregir | No | Falta el nombre o la fecha no se entiende |

## Qué pasa con los pagos
Con fecha vigente, el socio puede entrar ese mismo día. Al renovar, la membresía empieza donde termina lo que ya pagó.
La fecha importada no crea un cobro: no suma ingresos ni altas nuevas. El plan queda en observaciones.

Antes de guardar se crea una copia `gimnasio-antes-de-importar-….db` en la carpeta de respaldos. Se guardan todos los
socios o ninguno. El límite es de 5,000 por lista.
