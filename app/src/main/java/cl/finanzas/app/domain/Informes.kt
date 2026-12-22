package cl.finanzas.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** Meses que muestra el informe, contando el elegido. */
const val MESES_INFORME = 6

data class ResumenMes(val mes: YearMonth, val resumen: Resumen)

fun List<Movimiento>.del(mes: YearMonth) = filter { YearMonth.from(it.fecha) == mes }

/** Un resumen por mes, del más antiguo al elegido, incluidos los meses sin movimientos. */
fun tendencia(historial: List<Movimiento>, hasta: YearMonth): List<ResumenMes> =
    (MESES_INFORME - 1 downTo 0).map { atras ->
        val mes = hasta.minusMonths(atras.toLong())
        ResumenMes(mes, resumir(historial.del(mes)))
    }

/**
 * Movimientos del mes anterior con que comparar. Si el mes está en curso se toma solo hasta el mismo
 * día, porque compararlo con un mes completo siempre parecería una baja.
 */
fun mesAnteriorComparable(historial: List<Movimiento>, mes: YearMonth, hoy: LocalDate): List<Movimiento> {
    val anterior = historial.del(mes.minusMonths(1))
    return if (mes == YearMonth.from(hoy)) anterior.filter { it.fecha.dayOfMonth <= hoy.dayOfMonth } else anterior
}

/** Cambio en porcentaje, o null si antes no había nada con qué comparar. */
fun variacion(actual: Long, anterior: Long): Int? =
    if (anterior == 0L) null else Math.round((actual - anterior) * 100.0 / anterior).toInt()

/** Qué parte del ingreso no se gastó, o null si no hubo ingresos. Puede ser negativa. */
fun tasaAhorro(resumen: Resumen): Int? =
    if (resumen.ingresos == 0L) null else Math.round(resumen.saldo * 100.0 / resumen.ingresos).toInt()

fun gastoDiario(resumen: Resumen, mes: YearMonth, hoy: LocalDate): Long {
    val dias = if (mes == YearMonth.from(hoy)) hoy.dayOfMonth else mes.lengthOfMonth()
    return resumen.gastos / dias
}

/** Busca en la descripción, la categoría y el nombre de la cuenta ([nombres] por id). */
fun filtrar(
    movimientos: List<Movimiento>, texto: String, tipo: Tipo?, nombres: Map<String, String> = emptyMap(),
): List<Movimiento> {
    val buscado = texto.trim().sinTildes()
    return movimientos.filter {
        (tipo == null || it.tipo == tipo) &&
            (buscado in it.descripcion.sinTildes() || buscado in it.categoria.etiqueta.sinTildes() ||
                buscado in nombres[it.cuentaId].orEmpty().sinTildes())
    }
}

private val TILDES = Regex("\\p{Mn}+")
private fun String.sinTildes() =
    java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD).replace(TILDES, "").lowercase()

/** Planilla separada por punto y coma, como la espera Excel en español. */
fun aCsv(movimientos: List<Movimiento>, transferencias: List<Transferencia>, cuentas: List<Cuenta>): String {
    val nombres = cuentas.associate { it.id to it.nombre }
    val filas = movimientos.map {
        val tipo = if (it.tipo == Tipo.INGRESO) "Ingreso" else "Gasto"
        val cuenta = celda(nombres[it.cuentaId].orEmpty())
        it.fecha to "$tipo;${it.categoria.etiqueta};$cuenta;${celda(it.descripcion)};${it.monto}"
    } + transferencias.map {
        it.fecha to "Transferencia;;${celda("${nombres[it.origenId]} → ${nombres[it.destinoId]}")};;${it.monto}"
    }
    return buildString {
        append('\uFEFF') // para que Excel reconozca las tildes
        append("Fecha;Tipo;Categoría;Cuenta;Descripción;Monto\r\n")
        filas.sortedBy { it.first }.forEach { (fecha, resto) -> append("$fecha;$resto\r\n") }
    }
}

private fun celda(texto: String): String {
    // Una planilla ejecutaría como fórmula un texto que empiece así.
    val seguro = if (texto.firstOrNull() in listOf('=', '+', '-', '@')) "'$texto" else texto
    return if (seguro.any { it in ";\"\r\n" }) "\"${seguro.replace("\"", "\"\"")}\"" else seguro
}
