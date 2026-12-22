package cl.finanzas.app

import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.domain.*
import java.time.YearMonth

class RepositorioFalso : FinanzasRepository {
    val movimientos = mutableListOf<Movimiento>()
    val presupuestos = mutableListOf<Presupuesto>()
    val metas = mutableListOf<Meta>()
    val compromisos = mutableListOf<Compromiso>()
    var falla: Exception? = null

    private fun <T> responder(valor: () -> T): T = falla?.let { throw it } ?: valor()

    override suspend fun movimientos(mes: YearMonth) =
        responder { movimientos.filter { YearMonth.from(it.fecha) == mes } }
    override suspend fun guardarMovimiento(movimiento: Movimiento) = responder {
        movimientos.removeAll { it.id == movimiento.id }
        movimientos += movimiento
    }
    override suspend fun borrarMovimiento(id: String) = responder { movimientos.removeAll { it.id == id }; Unit }
    override suspend fun presupuestos() = responder { presupuestos.toList() }
    override suspend fun guardarPresupuesto(presupuesto: Presupuesto) = responder { presupuestos += presupuesto }
    override suspend fun borrarPresupuesto(categoria: Categoria) =
        responder { presupuestos.removeAll { it.categoria == categoria }; Unit }
    override suspend fun metas() = responder { metas.toList() }
    override suspend fun guardarMeta(meta: Meta) = responder { metas += meta }
    override suspend fun abonarMeta(id: String, monto: Long) = responder { }
    override suspend fun borrarMeta(id: String) = responder { metas.removeAll { it.id == id }; Unit }
    override suspend fun compromisos() = responder { compromisos.toList() }
    override suspend fun guardarCompromiso(compromiso: Compromiso) = responder { compromisos += compromiso }
    override suspend fun borrarCompromiso(id: String) = responder { compromisos.removeAll { it.id == id }; Unit }
    override suspend fun pagos() = responder {
        movimientos.filter { it.compromisoId != null }.map { PagoHecho(it.compromisoId!!, it.periodo!!) }
    }
}
