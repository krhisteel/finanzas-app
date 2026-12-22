package cl.finanzas.app.recordatorios

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cl.finanzas.app.FinanzasApp
import cl.finanzas.app.MainActivity
import cl.finanzas.app.R
import cl.finanzas.app.domain.EstadoPago
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.proximosPagos
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Una vez al día avisa de los pagos vencidos o que vencen en los próximos días. */
class RecordatorioWorker(contexto: Context, parametros: WorkerParameters) :
    CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val app = applicationContext as FinanzasApp
        if (!app.configurada) return Result.success()
        return try {
            app.supabase.auth.awaitInitialization()
            if (app.supabase.auth.currentSessionOrNull() == null) return Result.success()
            val hoy = LocalDate.now()
            val pagos = proximosPagos(app.repositorio.compromisos(), app.repositorio.pagos())
                .filter { it.estado(hoy) != EstadoPago.FUTURO }
            if (pagos.isNotEmpty()) notificar(pagos, hoy)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }

    private fun notificar(pagos: List<ProximoPago>, hoy: LocalDate) {
        val permitido = ContextCompat.checkSelfPermission(
            applicationContext, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!permitido && android.os.Build.VERSION.SDK_INT >= 33) return

        val gestor = NotificationManagerCompat.from(applicationContext)
        gestor.createNotificationChannel(
            NotificationChannel(CANAL, "Pagos por vencer", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val estilo = NotificationCompat.InboxStyle()
        pagos.forEach { estilo.addLine(textoRecordatorio(it, hoy)) }
        val abrir = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        gestor.notify(
            ID_AVISO,
            NotificationCompat.Builder(applicationContext, CANAL)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle(if (pagos.size == 1) "Tienes un pago pendiente" else "Tienes ${pagos.size} pagos pendientes")
                .setContentText(textoRecordatorio(pagos.first(), hoy))
                .setStyle(estilo)
                .setContentIntent(abrir)
                .setAutoCancel(true)
                // En la pantalla bloqueada no se muestran nombres ni montos.
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build(),
        )
    }

    companion object {
        private const val CANAL = "pagos"
        private const val ID_AVISO = 1
        private const val TRABAJO = "recordatorio-pagos"
        private val HORA = LocalTime.of(9, 0)

        /** Lo programa cerca de las 9:00; Android puede correrlo un poco para ahorrar batería. */
        fun programar(contexto: Context) {
            val ahora = LocalDateTime.now()
            var primera = ahora.with(HORA)
            if (!primera.isAfter(ahora)) primera = primera.plusDays(1)
            val solicitud = PeriodicWorkRequestBuilder<RecordatorioWorker>(Duration.ofDays(1))
                .setInitialDelay(Duration.between(ahora, primera))
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            WorkManager.getInstance(contexto)
                .enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.KEEP, solicitud)
        }

        fun cancelar(contexto: Context) {
            WorkManager.getInstance(contexto).cancelUniqueWork(TRABAJO)
            NotificationManagerCompat.from(contexto).cancel(ID_AVISO)
        }
    }
}

internal fun textoRecordatorio(pago: ProximoPago, hoy: LocalDate): String {
    val cuando = when {
        pago.vence.isBefore(hoy) -> "venció el ${pago.vence.corta()}"
        pago.vence == hoy -> "vence hoy"
        pago.vence == hoy.plusDays(1) -> "vence mañana"
        else -> "vence el ${pago.vence.corta()}"
    }
    return "${pago.compromiso.nombre} (${pesos(pago.compromiso.monto)}) $cuando"
}
