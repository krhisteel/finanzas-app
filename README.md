# Mis Finanzas

App Android para llevar tus finanzas personales, en Kotlin y Jetpack Compose. Los datos se guardan en Supabase, con una cuenta por persona.

- **Inicio:** saldo del mes comparado con el anterior, pagos por vencer, presupuestos al límite y últimos movimientos.
- **Mis cuentas:** saldo de tu efectivo, bancos, ahorros y tarjetas de crédito, con transferencias que no cuentan como ingreso ni gasto.
- **Registro:** ingresos y gastos por categoría, con búsqueda y filtros.
- **Informes:** ingresos y gastos de los últimos 6 meses, gasto diario, tasa de ahorro y gastos por categoría.
- **Plan:** presupuestos mensuales, con aviso al llegar al 80% y al superarlos, y metas de ahorro. Abonar o retirar no cambia el saldo del mes.
- **Pagos:** pagos fijos y compras en cuotas. Marcar uno como pagado anota el gasto. Un aviso diario recuerda lo vencido y lo que vence en 3 días.
- **Cuenta y ajustes:** ocultar montos, bloquear la app con huella o PIN, tema claro u oscuro, exportar a CSV y cambiar la contraseña.

## Ponerla en marcha

1. Solo si usas un proyecto de Supabase nuevo (en `finanzas-personales` ya está hecho): abre **SQL Editor** y ejecuta, en orden, los archivos de `supabase/migrations/`.
2. Copia las dos líneas de `local.properties.example` en `local.properties` y complétalas con la URL y la llave publicable del proyecto.
3. Abre la carpeta en Android Studio y ejecuta la app (Android 8.0 o superior).

Supabase pide confirmar el correo al crear una cuenta. El enlace abre por defecto `localhost`, que no carga en el teléfono, pero la cuenta queda confirmada igual: vuelve a la app y entra.

## Seguridad

- Las políticas RLS de la base de datos hacen que cada cuenta vea solo sus filas.
- Con el bloqueo activo, la app vuelve a pedir la huella o el PIN tras 30 segundos fuera de ella, y no permite capturas de pantalla.
- `local.properties` no se sube a Git. Usa solo la llave publicable, nunca la secreta.

## Código

| Carpeta | Contenido |
|---|---|
| `domain/` | Modelos y cálculos, sin dependencias de Android |
| `data/` | Lectura y escritura en Supabase |
| `ui/` | Pantallas, formularios y ViewModels |
| `recordatorios/` | Aviso diario de pagos |

Pruebas: `./gradlew testDebugUnitTest`

La tipografía es Manrope, con licencia SIL Open Font (`licencias/Manrope-OFL.txt`).

## Pendiente

- Necesita internet: no guarda datos sin conexión.
- No incluye recuperación de contraseña.
