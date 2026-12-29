package cl.finanzas.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cl.finanzas.app.FinanzasApp
import cl.finanzas.app.MainActivity
import cl.finanzas.app.R
import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.domain.ESPANOL
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.resumir
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle

/** Lo que muestra el widget. Se guarda en el teléfono para dibujarlo aunque no haya conexión. */
sealed interface EstadoWidget {
    data object SinSesion : EstadoWidget
    data class Datos(val mes: YearMonth, val ingresos: Long, val gastos: Long, val actualizado: LocalDateTime) : EstadoWidget {
        val saldo get() = ingresos - gastos
    }
}

/** El saldo del mes en curso, con lo que entró y salió. */
suspend fun datosWidget(repositorio: FinanzasRepository, ahora: LocalDateTime = LocalDateTime.now()): EstadoWidget.Datos {
    val mes = YearMonth.from(ahora)
    val resumen = resumir(repositorio.movimientos(mes.atDay(1), mes.atEndOfMonth()))
    return EstadoWidget.Datos(mes, resumen.ingresos, resumen.gastos, ahora)
}

/** Widget de la pantalla de inicio: saldo del mes y un acceso directo para anotar un gasto. */
class WidgetSaldo : AppWidgetProvider() {

    override fun onUpdate(contexto: Context, gestor: AppWidgetManager, ids: IntArray) {
        // Primero lo guardado, al instante; después los datos al día.
        dibujar(contexto)
        actualizar(contexto)
    }

    override fun onEnabled(contexto: Context) {
        val solicitud = PeriodicWorkRequestBuilder<ActualizarWidget>(Duration.ofHours(1))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        WorkManager.getInstance(contexto)
            .enqueueUniquePeriodicWork(PERIODICO, ExistingPeriodicWorkPolicy.KEEP, solicitud)
    }

    override fun onDisabled(contexto: Context) {
        WorkManager.getInstance(contexto).cancelUniqueWork(PERIODICO)
        guardar(contexto, EstadoWidget.SinSesion)
    }

    companion object {
        const val ACCION = "accion"
        const val NUEVO_GASTO = "nuevo_gasto"
        private const val PERIODICO = "widget-periodico"
        private const val AHORA = "widget-ahora"
        private const val ARCHIVO = "widget"

        /** Pide datos frescos. No hace nada si nadie tiene el widget puesto. */
        fun actualizar(contexto: Context) {
            if (ids(contexto).isEmpty()) return
            WorkManager.getInstance(contexto).enqueueUniqueWork(
                AHORA, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ActualizarWidget>().build(),
            )
        }

        /** Al cerrar sesión: se borran los montos guardados de inmediato, sin esperar a nadie. */
        fun cerrarSesion(contexto: Context) {
            guardar(contexto, EstadoWidget.SinSesion)
            dibujar(contexto)
        }

        fun guardar(contexto: Context, estado: EstadoWidget) {
            contexto.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit {
                clear()
                if (estado is EstadoWidget.Datos) {
                    putString("mes", estado.mes.toString())
                    putLong("ingresos", estado.ingresos)
                    putLong("gastos", estado.gastos)
                    putString("actualizado", estado.actualizado.toString())
                }
            }
        }

        fun leer(contexto: Context): EstadoWidget {
            val archivo = contexto.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
            val mes = archivo.getString("mes", null) ?: return EstadoWidget.SinSesion
            return EstadoWidget.Datos(
                YearMonth.parse(mes),
                archivo.getLong("ingresos", 0),
                archivo.getLong("gastos", 0),
                LocalDateTime.parse(archivo.getString("actualizado", null)),
            )
        }

        fun dibujar(contexto: Context) {
            val ids = ids(contexto)
            if (ids.isEmpty()) return
            val app = contexto.applicationContext as FinanzasApp
            // Con montos ocultos o la app protegida, el widget tampoco los muestra.
            val ocultar = app.preferencias.ocultarMontos || app.preferencias.bloqueo
            AppWidgetManager.getInstance(contexto).updateAppWidget(ids, vistas(contexto, leer(contexto), ocultar))
        }

        fun vistas(contexto: Context, estado: EstadoWidget, ocultar: Boolean, hoy: LocalDate = LocalDate.now()): RemoteViews =
            RemoteViews(contexto.packageName, R.layout.widget_saldo).apply {
                setOnClickPendingIntent(R.id.widget_raiz, abrirApp(contexto, null))
                setOnClickPendingIntent(R.id.widget_gasto, abrirApp(contexto, NUEVO_GASTO))
                when (estado) {
                    EstadoWidget.SinSesion -> {
                        setTextViewText(R.id.widget_titulo, "Mis Finanzas")
                        setTextViewText(R.id.widget_saldo, "Toca para entrar")
                        setViewVisibility(R.id.widget_cifras, View.GONE)
                        setViewVisibility(R.id.widget_gasto, View.GONE)
                    }
                    is EstadoWidget.Datos -> {
                        // Si cambió el mes y aún no hay datos nuevos, no se muestran los del mes pasado como actuales.
                        val vigente = estado.mes == YearMonth.from(hoy)
                        val monto = { valor: Long -> if (ocultar) "$ ••••" else pesos(valor) }
                        val nombreMes = estado.mes.month.getDisplayName(TextStyle.FULL_STANDALONE, ESPANOL)
                        setTextViewText(R.id.widget_titulo, "Saldo de $nombreMes")
                        setTextViewText(R.id.widget_saldo, if (vigente) monto(estado.saldo) else "Actualizando…")
                        setViewVisibility(R.id.widget_cifras, if (vigente) View.VISIBLE else View.GONE)
                        setViewVisibility(R.id.widget_gasto, View.VISIBLE)
                        setTextViewText(R.id.widget_ingresos, monto(estado.ingresos))
                        setTextViewText(R.id.widget_gastos, monto(estado.gastos))
                    }
                }
            }

        private fun abrirApp(contexto: Context, accion: String?): PendingIntent = PendingIntent.getActivity(
            contexto,
            if (accion == null) 10 else 11,
            Intent(contexto, MainActivity::class.java)
                .putExtra(ACCION, accion)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun ids(contexto: Context): IntArray = AppWidgetManager.getInstance(contexto)
            .getAppWidgetIds(ComponentName(contexto, WidgetSaldo::class.java))
    }
}

/** Trae el saldo del mes y redibuja el widget. Sin conexión deja lo último que se supo. */
class ActualizarWidget(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val app = applicationContext as FinanzasApp
        if (!app.configurada) return Result.success()
        return try {
            app.supabase.auth.awaitInitialization()
            val estado = if (app.supabase.auth.currentSessionOrNull() == null) {
                EstadoWidget.SinSesion
            } else {
                datosWidget(app.repositorio)
            }
            WidgetSaldo.guardar(app, estado)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        } finally {
            WidgetSaldo.dibujar(app)
        }
    }
}
