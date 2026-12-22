package cl.finanzas.app.domain

import java.io.Serializable
import java.time.LocalDate

enum class TipoCuenta(val etiqueta: String) {
    EFECTIVO("Efectivo"),
    BANCO("Banco"),
    AHORRO("Ahorro"),
    CREDITO("Tarjeta de crédito"),
}

/** Un lugar donde hay dinero. En una tarjeta de crédito, el saldo negativo es lo que se debe. */
data class Cuenta(
    val id: String,
    val nombre: String,
    val tipo: TipoCuenta,
    val saldoInicial: Long,
    val saldo: Long,
    val archivada: Boolean = false,
) : Serializable {
    /** La misma cuenta, con el saldo de partida corregido para que hoy tenga [nuevo]. */
    fun conSaldo(nuevo: Long) = copy(saldoInicial = saldoInicial + nuevo - saldo, saldo = nuevo)
}

/** Mover dinero entre cuentas propias no es un ingreso ni un gasto. */
data class Transferencia(
    val id: String,
    val origenId: String,
    val destinoId: String,
    val monto: Long,
    val fecha: LocalDate,
) : Serializable

data class Patrimonio(val disponible: Long, val deuda: Long)

/** Dinero propio y deuda de tarjetas. Una tarjeta con saldo a favor cuenta como disponible. */
fun patrimonio(cuentas: List<Cuenta>): Patrimonio {
    val activas = cuentas.filter { !it.archivada }
    val (deudas, resto) = activas.partition { it.tipo == TipoCuenta.CREDITO && it.saldo < 0 }
    return Patrimonio(disponible = resto.sumOf { it.saldo }, deuda = -deudas.sumOf { it.saldo })
}

/** La última cuenta usada, que suele ser la que se quiere usar de nuevo. */
fun cuentaSugerida(cuentas: List<Cuenta>, historial: List<Movimiento>): Cuenta? {
    val activas = cuentas.filter { !it.archivada }.associateBy { it.id }
    return historial.firstNotNullOfOrNull { activas[it.cuentaId] } ?: activas.values.firstOrNull()
}
