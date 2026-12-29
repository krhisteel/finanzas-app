package cl.finanzas.app.domain

import java.time.LocalDate
import java.time.YearMonth

data class LineaCategoria(val categoria: Categoria, val monto: Long, val porcentaje: Int, val cambio: Int?)
data class LineaCuenta(val nombre: String, val saldo: Long)

/** Todo lo que va en el informe PDF de un mes, ya calculado. */
data class InformeMensual(
    val mes: YearMonth,
    val generado: LocalDate,
    val resumen: Resumen,
    val gastosMesAnterior: Long,
    val tasaAhorro: Int?,
    val gastoDiario: Long,
    val categorias: List<LineaCategoria>,
    val presupuestos: List<UsoPresupuesto>,
    val cuentas: List<LineaCuenta>,
    val deudas: List<EstadoDeuda>,
    val movimientos: List<Movimiento>,
    val nombresCuentas: Map<String, String> = emptyMap(),
) {
    val cambioGastos get() = variacion(resumen.gastos, gastosMesAnterior)
    val nombreArchivo get() = "Informe ${mes.titulo()}.pdf"
}

fun informeMensual(
    mes: YearMonth,
    hoy: LocalDate,
    historial: List<Movimiento>,
    presupuestos: List<Presupuesto>,
    cuentas: List<Cuenta>,
    deudas: List<EstadoDeuda>,
): InformeMensual {
    val movimientos = historial.del(mes)
    val resumen = resumir(movimientos)
    val anteriores = mesAnteriorComparable(historial, mes, hoy)
    val previos = gastosPorCategoria(anteriores).toMap()
    return InformeMensual(
        mes = mes,
        generado = hoy,
        resumen = resumen,
        gastosMesAnterior = resumir(anteriores).gastos,
        tasaAhorro = tasaAhorro(resumen),
        gastoDiario = gastoDiario(resumen, mes, hoy),
        categorias = gastosPorCategoria(movimientos).map { (categoria, monto) ->
            LineaCategoria(
                categoria, monto,
                if (resumen.gastos == 0L) 0 else Math.round(monto * 100.0 / resumen.gastos).toInt(),
                variacion(monto, previos[categoria] ?: 0),
            )
        },
        presupuestos = usoPresupuestos(presupuestos, movimientos),
        cuentas = cuentas.filter { !it.archivada }.map { LineaCuenta(it.nombre, it.saldo) },
        deudas = deudas.filter { !it.saldada },
        movimientos = movimientos.sortedWith(compareBy({ it.fecha }, { it.tipo != Tipo.INGRESO })),
        nombresCuentas = cuentas.associate { it.id to it.nombre },
    )
}
