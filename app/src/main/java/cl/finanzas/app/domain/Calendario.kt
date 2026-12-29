package cl.finanzas.app.domain

import java.time.LocalDate
import java.time.YearMonth

enum class TipoEvento { PAGO, INGRESO_FIJO, DEUDA_DEBO, DEUDA_ME_DEBEN }

/** Algo que vence o llega en una fecha y todavía no está anotado. */
data class EventoCalendario(
    val fecha: LocalDate,
    val titulo: String,
    val monto: Long,
    val tipo: TipoEvento,
    val compromiso: Compromiso? = null,
    val deuda: Deuda? = null,
)

/** Pagos e ingresos fijos sin anotar que caen en [mes], y deudas pendientes que vencen en él. */
fun eventosDelMes(
    compromisos: List<Compromiso>,
    pagos: Collection<PagoHecho>,
    deudas: List<EstadoDeuda>,
    mes: YearMonth,
): List<EventoCalendario> {
    val hechos = pagos.groupBy({ it.compromisoId }, { it.periodo })
    val fijos = compromisos.flatMap { compromiso ->
        val inicio = YearMonth.from(compromiso.primerPago)
        val indice = mes.toEpochMonth() - inicio.toEpochMonth()
        val dentro = indice >= 0 && (compromiso.cuotas == null || indice < compromiso.cuotas)
        if (!dentro || mes in hechos[compromiso.id].orEmpty()) return@flatMap emptyList()
        val dia = minOf(compromiso.primerPago.dayOfMonth, mes.lengthOfMonth())
        listOf(
            EventoCalendario(
                mes.atDay(dia), compromiso.nombre, compromiso.monto,
                if (compromiso.tipo == Tipo.INGRESO) TipoEvento.INGRESO_FIJO else TipoEvento.PAGO,
                compromiso = compromiso,
            )
        )
    }
    val vencimientos = deudas.filter { !it.saldada && it.deuda.vence?.let(YearMonth::from) == mes }.map {
        EventoCalendario(
            it.deuda.vence!!, it.deuda.persona, it.pendiente,
            if (it.deuda.tipo == TipoDeuda.DEBO) TipoEvento.DEUDA_DEBO else TipoEvento.DEUDA_ME_DEBEN,
            deuda = it.deuda,
        )
    }
    return (fijos + vencimientos).sortedBy { it.fecha }
}

private fun YearMonth.toEpochMonth() = year * 12L + monthValue - 1

/** Las celdas del mes en semanas de lunes a domingo; null son los huecos antes del día 1 y después del último. */
fun semanasDelMes(mes: YearMonth): List<List<LocalDate?>> {
    val huecos = mes.atDay(1).dayOfWeek.value - 1
    val dias: List<LocalDate?> = List(huecos) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }
    return dias.chunked(7).map { semana -> semana + List(7 - semana.size) { null } }
}

/** "$96k", "$1,2M": para que el gasto de un día quepa en la celda del calendario. */
fun montoCorto(monto: Long): String = when {
    // Se trunca a un decimal: $1.250.000 es "$1,2M", nunca más de lo gastado.
    monto >= 1_000_000 -> (monto / 100_000).let { d -> "$" + (d / 10) + (if (d % 10 == 0L) "" else ",${d % 10}") + "M" }
    monto >= 1_000 -> "$" + (monto / 1_000) + "k"
    else -> "$$monto"
}
