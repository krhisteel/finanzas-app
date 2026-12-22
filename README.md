# Mis Finanzas

App Android para llevar tus finanzas personales, en Kotlin y Jetpack Compose. Los datos se guardan en Supabase, con una cuenta por persona.

- **Inicio:** saldo del mes, pagos por vencer, presupuestos al límite y en qué gastaste.
- **Registro:** ingresos y gastos por categoría.
- **Límites:** presupuesto mensual por categoría, con aviso al llegar al 80% y al superarlo.
- **Metas:** ahorro con monto objetivo y fecha opcional. Abonar o retirar no cambia el saldo del mes.
- **Pagos:** pagos fijos y compras en cuotas. Marcar uno como pagado anota el gasto. Un aviso diario recuerda lo vencido y lo que vence en 3 días.

## Ponerla en marcha

1. Solo si usas un proyecto de Supabase nuevo (en `finanzas-personales` ya está hecho): abre **SQL Editor** y ejecuta `supabase/migrations/20261222000000_esquema_inicial.sql`.
2. Copia las dos líneas de `local.properties.example` en `local.properties` y complétalas con la URL y la llave publicable del proyecto.
3. Abre la carpeta en Android Studio y ejecuta la app (Android 8.0 o superior).

Supabase pide confirmar el correo al crear una cuenta. El enlace abre por defecto `localhost`, que no carga en el teléfono, pero la cuenta queda confirmada igual: vuelve a la app y entra.

## Seguridad

- Las políticas RLS de la base de datos hacen que cada cuenta vea solo sus filas.
- `local.properties` no se sube a Git. Usa solo la llave publicable, nunca la secreta.

## Código

| Carpeta | Contenido |
|---|---|
| `domain/` | Modelos y cálculos, sin dependencias de Android |
| `data/` | Lectura y escritura en Supabase |
| `ui/` | Pantallas, formularios y ViewModels |
| `recordatorios/` | Aviso diario de pagos |

Pruebas: `./gradlew testDebugUnitTest`

## Pendiente

- Necesita internet: no guarda datos sin conexión.
- No incluye recuperación de contraseña.
