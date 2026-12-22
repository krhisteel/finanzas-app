package cl.finanzas.app.domain

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class Resumen(val ingresos: Long, val gastos: Long) {
    val saldo get() = ingresos - gastos
}

fun resumir(movimientos: List<Movimiento>) = Resumen(
    ingresos = movimientos.filter { it.tipo == Tipo.INGRESO }.sumOf { it.monto },
    gastos = movimientos.filter { it.tipo == Tipo.GASTO }.sumOf { it.monto },
)

/** Gasto por categoría, de mayor a menor. */
fun gastosPorCategoria(movimientos: List<Movimiento>): List<Pair<Categoria, Long>> =
    movimientos.filter { it.tipo == Tipo.GASTO }
        .groupBy { it.categoria }
        .map { (categoria, lista) -> categoria to lista.sumOf { it.monto } }
        .sortedByDescending { it.second }

enum class EstadoPresupuesto { BIEN, CERCA, SUPERADO }

data class UsoPresupuesto(val presupuesto: Presupuesto, val gastado: Long) {
    val disponible get() = presupuesto.limite - gastado
    val fraccion get() = gastado.toFloat() / presupuesto.limite
    val estado
        get() = when {
            gastado > presupuesto.limite -> EstadoPresupuesto.SUPERADO
            gastado * 100 >= presupuesto.limite * PORCENTAJE_AVISO -> EstadoPresupuesto.CERCA
            else -> EstadoPresupuesto.BIEN
        }

    companion object {
        const val PORCENTAJE_AVISO = 80
    }
}

fun usoPresupuestos(presupuestos: List<Presupuesto>, movimientos: List<Movimiento>): List<UsoPresupuesto> {
    val gastado = gastosPorCategoria(movimientos).toMap()
    return presupuestos
        .map { UsoPresupuesto(it, gastado[it.categoria] ?: 0) }
        .sortedByDescending { it.fraccion }
}

/** Cuánto ahorrar por mes para llegar a tiempo, o null si no hay plazo, ya venció o ya se cumplió. */
fun ahorroMensualNecesario(meta: Meta, hoy: LocalDate): Long? {
    val falta = meta.objetivo - meta.ahorrado
    val limite = meta.fechaLimite ?: return null
    if (falta <= 0 || limite.isBefore(hoy)) return null
    val meses = ChronoUnit.MONTHS.between(YearMonth.from(hoy), YearMonth.from(limite)).coerceAtLeast(1)
    return (falta + meses - 1) / meses // redondeo hacia arriba
}

const val DIAS_AVISO = 3L

enum class EstadoPago { VENCIDO, PROXIMO, FUTURO }

data class ProximoPago(
    val compromiso: Compromiso,
    val periodo: YearMonth,
    val vence: LocalDate,
    val numeroCuota: Int,
) : Serializable {
    fun estado(hoy: LocalDate) = when {
        vence.isBefore(hoy) -> EstadoPago.VENCIDO
        !vence.isAfter(hoy.plusDays(DIAS_AVISO)) -> EstadoPago.PROXIMO
        else -> EstadoPago.FUTURO
    }
}

/** El mes impago más antiguo del compromiso, o null si ya se pagaron todas las cuotas. */
fun proximoPago(compromiso: Compromiso, pagos: Collection<PagoHecho>): ProximoPago? {
    val pagados = pagos.filter { it.compromisoId == compromiso.id }.map { it.periodo }.toSet()
    val inicio = YearMonth.from(compromiso.primerPago)
    var indice = 0
    while (compromiso.cuotas == null || indice < compromiso.cuotas) {
        val periodo = inicio.plusMonths(indice.toLong())
        if (periodo !in pagados) {
            // Un pago del día 31 vence el último día en los meses más cortos.
            val dia = minOf(compromiso.primerPago.dayOfMonth, periodo.lengthOfMonth())
            return ProximoPago(compromiso, periodo, periodo.atDay(dia), indice + 1)
        }
        indice++
    }
    return null
}

fun proximosPagos(compromisos: List<Compromiso>, pagos: Collection<PagoHecho>): List<ProximoPago> =
    compromisos.mapNotNull { proximoPago(it, pagos) }.sortedBy { it.vence }
