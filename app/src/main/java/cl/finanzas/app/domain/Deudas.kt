package cl.finanzas.app.domain

import java.io.Serializable
import java.time.LocalDate

enum class TipoDeuda { DEBO, ME_DEBEN }

/** Plata que la persona debe a alguien o que alguien le debe. Con [cuentaId], el préstamo movió esa cuenta. */
data class Deuda(
    val id: String,
    val tipo: TipoDeuda,
    val persona: String,
    val monto: Long,
    val fecha: LocalDate,
    val vence: LocalDate? = null,
    val nota: String = "",
    val cuentaId: String? = null,
) : Serializable

/** Un pago parcial o total de una deuda. */
data class AbonoDeuda(
    val id: String,
    val deudaId: String,
    val monto: Long,
    val fecha: LocalDate,
    val cuentaId: String? = null,
) : Serializable

data class EstadoDeuda(val deuda: Deuda, val pagado: Long, val abonos: List<AbonoDeuda>) {
    val pendiente get() = (deuda.monto - pagado).coerceAtLeast(0)
    val saldada get() = pendiente == 0L
    val avance get() = (pagado.toFloat() / deuda.monto).coerceIn(0f, 1f)
    fun vencida(hoy: LocalDate) = !saldada && deuda.vence?.isBefore(hoy) == true
}

data class ResumenDeudas(val debo: Long, val meDeben: Long) {
    val hay get() = debo > 0 || meDeben > 0
}

/** Cada deuda con lo pagado. Primero las pendientes (las que vencen antes arriba), al final las saldadas. */
fun estadoDeudas(deudas: List<Deuda>, abonos: List<AbonoDeuda>): List<EstadoDeuda> {
    val porDeuda = abonos.groupBy { it.deudaId }
    return deudas.map { deuda ->
        val propios = porDeuda[deuda.id].orEmpty().sortedByDescending { it.fecha }
        EstadoDeuda(deuda, propios.sumOf { it.monto }, propios)
    }.sortedWith(compareBy({ it.saldada }, { it.deuda.vence ?: LocalDate.MAX }, { it.deuda.fecha }))
}

fun resumirDeudas(estados: List<EstadoDeuda>) = ResumenDeudas(
    debo = estados.filter { it.deuda.tipo == TipoDeuda.DEBO }.sumOf { it.pendiente },
    meDeben = estados.filter { it.deuda.tipo == TipoDeuda.ME_DEBEN }.sumOf { it.pendiente },
)
