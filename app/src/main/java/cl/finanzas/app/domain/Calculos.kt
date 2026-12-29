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
    compromisos.filter { it.tipo == Tipo.GASTO }.mapNotNull { proximoPago(it, pagos) }.sortedBy { it.vence }

/** La próxima vez que llega cada ingreso fijo que aún no termina. */
fun proximosIngresos(compromisos: List<Compromiso>, pagos: Collection<PagoHecho>): List<ProximoPago> =
    compromisos.filter { it.tipo == Tipo.INGRESO }.mapNotNull { proximoPago(it, pagos) }.sortedBy { it.vence }

/** Los meses de ingresos fijos cuya fecha ya llegó y todavía no están anotados. */
fun ingresosPorAnotar(compromisos: List<Compromiso>, pagos: Collection<PagoHecho>, hoy: LocalDate): List<ProximoPago> =
    compromisos.filter { it.tipo == Tipo.INGRESO }.flatMap { ingreso ->
        val anotados = pagos.filter { it.compromisoId == ingreso.id }.map { it.periodo }.toSet()
        val inicio = YearMonth.from(ingreso.primerPago)
        generateSequence(0) { it + 1 }
            .takeWhile { ingreso.cuotas == null || it < ingreso.cuotas }
            .map { indice ->
                val periodo = inicio.plusMonths(indice.toLong())
                ProximoPago(ingreso, periodo, periodo.atDay(minOf(ingreso.primerPago.dayOfMonth, periodo.lengthOfMonth())), indice + 1)
            }
            .takeWhile { !it.vence.isAfter(hoy) }
            .filter { it.periodo !in anotados }
            .toList()
    }.sortedBy { it.vence }

/** El movimiento de un ingreso fijo. Su id sale del ingreso y el mes, así anotarlo dos veces no lo duplica. */
fun movimientoDeIngreso(pendiente: ProximoPago): Movimiento = with(pendiente.compromiso) {
    Movimiento(
        id = java.util.UUID.nameUUIDFromBytes("$id/${pendiente.periodo}".toByteArray()).toString(),
        tipo = Tipo.INGRESO,
        monto = monto,
        categoria = categoria,
        descripcion = nombre,
        fecha = pendiente.vence,
        compromisoId = id,
        periodo = pendiente.periodo,
        cuentaId = cuentaId,
    )
}
