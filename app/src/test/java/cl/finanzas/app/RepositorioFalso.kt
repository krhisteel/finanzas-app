package cl.finanzas.app

import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.domain.*
import java.time.LocalDate

class RepositorioFalso : FinanzasRepository {
    val movimientos = mutableListOf<Movimiento>()
    val presupuestos = mutableListOf<Presupuesto>()
    val metas = mutableListOf<Meta>()
    val compromisos = mutableListOf<Compromiso>()
    val cuentas = mutableListOf<Cuenta>()
    val transferencias = mutableListOf<Transferencia>()
    val categorias = mutableListOf<Categoria>()
    val deudas = mutableListOf<Deuda>()
    val abonosDeuda = mutableListOf<AbonoDeuda>()
    var falla: Exception? = null
    var fallarAlGuardar = false

    private fun <T> responder(valor: () -> T): T = falla?.let { throw it } ?: valor()

    override suspend fun movimientos(desde: LocalDate, hasta: LocalDate) =
        responder { movimientos.filter { it.fecha in desde..hasta } }
    override suspend fun guardarMovimiento(movimiento: Movimiento) = responder {
        if (fallarAlGuardar) throw java.io.IOException("sin conexión")
        movimientos.removeAll { it.id == movimiento.id }
        movimientos += movimiento
    }
    override suspend fun borrarMovimiento(id: String) = responder { movimientos.removeAll { it.id == id }; Unit }
    override suspend fun cuentas() = responder {
        cuentas.map { c ->
            val movido = movimientos.filter { it.cuentaId == c.id }
                .sumOf { if (it.tipo == Tipo.INGRESO) it.monto else -it.monto }
            val transferido = transferencias.sumOf {
                if (it.destinoId == c.id) it.monto else if (it.origenId == c.id) -it.monto else 0
            }
            c.copy(saldo = c.saldoInicial + movido + transferido)
        }
    }
    override suspend fun guardarCuenta(cuenta: Cuenta) = responder {
        cuentas.removeAll { it.id == cuenta.id }
        cuentas += cuenta
    }
    override suspend fun borrarCuenta(id: String) = responder { cuentas.removeAll { it.id == id }; Unit }
    override suspend fun contarSinCuenta() = responder { movimientos.count { it.cuentaId == null }.toLong() }
    override suspend fun asignarSinCuenta(cuentaId: String) =
        responder { movimientos.replaceAll { if (it.cuentaId == null) it.copy(cuentaId = cuentaId) else it } }
    override suspend fun transferencias(desde: LocalDate, hasta: LocalDate) =
        responder { transferencias.filter { it.fecha in desde..hasta } }
    override suspend fun guardarTransferencia(transferencia: Transferencia) = responder {
        transferencias.removeAll { it.id == transferencia.id }
        transferencias += transferencia
    }
    override suspend fun borrarTransferencia(id: String) =
        responder { transferencias.removeAll { it.id == id }; Unit }
    override suspend fun presupuestos() = responder { presupuestos.toList() }
    override suspend fun guardarPresupuesto(presupuesto: Presupuesto) = responder { presupuestos += presupuesto }
    override suspend fun borrarPresupuesto(categoria: Categoria) =
        responder { presupuestos.removeAll { it.categoria == categoria }; Unit }
    override suspend fun metas() = responder { metas.toList() }
    override suspend fun guardarMeta(meta: Meta) = responder { metas += meta }
    override suspend fun abonarMeta(id: String, monto: Long) = responder { }
    override suspend fun borrarMeta(id: String) = responder { metas.removeAll { it.id == id }; Unit }
    override suspend fun compromisos() = responder { compromisos.toList() }
    override suspend fun guardarCompromiso(compromiso: Compromiso) = responder {
        compromisos.removeAll { it.id == compromiso.id }
        compromisos += compromiso
    }
    override suspend fun borrarCompromiso(id: String) = responder { compromisos.removeAll { it.id == id }; Unit }
    override suspend fun pagos() = responder {
        movimientos.filter { it.compromisoId != null }.map { PagoHecho(it.compromisoId!!, it.periodo!!) }
    }
    override suspend fun categorias() = responder { categorias.toList() }
    override suspend fun guardarCategoria(categoria: Categoria) = responder {
        categorias.removeAll { it.clave == categoria.clave }
        categorias += categoria
    }
    override suspend fun deudas() = responder { deudas.toList() }
    override suspend fun guardarDeuda(deuda: Deuda) = responder {
        deudas.removeAll { it.id == deuda.id }
        deudas += deuda
    }
    override suspend fun borrarDeuda(id: String) = responder {
        deudas.removeAll { it.id == id }
        abonosDeuda.removeAll { it.deudaId == id }
        Unit
    }
    override suspend fun abonosDeuda() = responder { abonosDeuda.toList() }
    override suspend fun guardarAbonoDeuda(abono: AbonoDeuda) = responder {
        abonosDeuda.removeAll { it.id == abono.id }
        abonosDeuda += abono
    }
    override suspend fun borrarAbonoDeuda(id: String) = responder { abonosDeuda.removeAll { it.id == id }; Unit }
}
