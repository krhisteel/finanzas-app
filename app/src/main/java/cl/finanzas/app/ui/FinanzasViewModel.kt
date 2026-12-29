package cl.finanzas.app.ui

import cl.finanzas.app.domain.movimientoDeIngreso
import cl.finanzas.app.domain.ingresosPorAnotar
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.data.mensajeDeError
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.estadoDeudas
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.EstadoPresupuesto
import cl.finanzas.app.domain.MESES_INFORME
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.Transferencia
import cl.finanzas.app.domain.aCsv
import cl.finanzas.app.domain.del
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.usoPresupuestos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class FinanzasEstado(
    val mes: YearMonth = YearMonth.now(),
    val hoy: LocalDate = LocalDate.now(),
    /** Movimientos de los últimos [MESES_INFORME] meses, contando [mes]. */
    val historial: List<Movimiento> = emptyList(),
    val cuentas: List<Cuenta> = emptyList(),
    /** De los mismos meses que [historial]. */
    val transferencias: List<Transferencia> = emptyList(),
    /** Cuántos movimientos, de cualquier fecha, no tienen cuenta. */
    val sinCuenta: Long = 0,
    val presupuestos: List<Presupuesto> = emptyList(),
    val metas: List<Meta> = emptyList(),
    val compromisos: List<Compromiso> = emptyList(),
    val pagos: List<PagoHecho> = emptyList(),
    /** Las categorías que creó la persona, incluidas las archivadas. */
    val categoriasPropias: List<Categoria> = emptyList(),
    val deudas: List<Deuda> = emptyList(),
    val abonosDeuda: List<AbonoDeuda> = emptyList(),
    val cargando: Boolean = true,
    val errorCarga: String? = null,
    val guardando: Boolean = false,
    /** Error de la última operación; se muestra dentro del formulario abierto. */
    val errorOperacion: String? = null,
    /** Aviso breve al pie de la pantalla. */
    val mensaje: String? = null,
) {
    val movimientos by lazy { historial.del(mes) }
    val cuentasActivas by lazy { cuentas.filter { !it.archivada } }
    val nombresCuentas by lazy { cuentas.associate { it.id to it.nombre } }

    /** Cada deuda con lo pagado y lo que falta. */
    val estadoDeudas by lazy { estadoDeudas(deudas, abonosDeuda) }

    /** Las categorías para elegir en un formulario de ese tipo. */
    fun categorias(tipo: Tipo) = Categoria.de(tipo, categoriasPropias)
}

/** Lo que las pantallas pueden pedir. [alTerminar] solo se llama si la operación resultó. */
interface Acciones {
    fun cambiarMes(mes: YearMonth)
    fun recargar()
    fun limpiarError()
    fun mensajeVisto()
    fun guardarMovimiento(movimiento: Movimiento, alTerminar: () -> Unit)
    fun borrarMovimiento(id: String, alTerminar: () -> Unit)
    fun guardarCuenta(cuenta: Cuenta, alTerminar: () -> Unit)
    fun borrarCuenta(id: String, alTerminar: () -> Unit)
    fun asignarSinCuenta(cuentaId: String, alTerminar: () -> Unit)
    fun guardarTransferencia(transferencia: Transferencia, alTerminar: () -> Unit)
    fun borrarTransferencia(id: String, alTerminar: () -> Unit)
    fun guardarPresupuesto(presupuesto: Presupuesto, alTerminar: () -> Unit)
    fun borrarPresupuesto(categoria: Categoria, alTerminar: () -> Unit)
    fun guardarCategoria(categoria: Categoria, alTerminar: () -> Unit)
    fun guardarDeuda(deuda: Deuda, alTerminar: () -> Unit)
    fun borrarDeuda(id: String, alTerminar: () -> Unit)
    fun guardarAbonoDeuda(abono: AbonoDeuda, alTerminar: () -> Unit)
    fun borrarAbonoDeuda(id: String, alTerminar: () -> Unit)
    fun guardarMeta(meta: Meta, alTerminar: () -> Unit)
    fun abonarMeta(id: String, monto: Long, alTerminar: () -> Unit)
    fun borrarMeta(id: String, alTerminar: () -> Unit)
    fun guardarCompromiso(compromiso: Compromiso, alTerminar: () -> Unit)
    fun borrarCompromiso(id: String, alTerminar: () -> Unit)
    fun pagar(pago: ProximoPago, cuentaId: String?, alTerminar: () -> Unit)
    /** Entrega a [escribir] todos los movimientos de la cuenta como planilla CSV. */
    fun exportar(escribir: suspend (String) -> Unit)
}

class FinanzasViewModel(private val repo: FinanzasRepository) : ViewModel(), Acciones {

    private val _estado = MutableStateFlow(FinanzasEstado())
    val estado = _estado.asStateFlow()
    private var carga: Job? = null

    override fun cambiarMes(mes: YearMonth) {
        _estado.update { it.copy(mes = mes) }
        recargar()
    }

    override fun recargar() {
        carga?.cancel()
        carga = viewModelScope.launch { cargar() }
    }

    private suspend fun cargar() {
        _estado.update { it.copy(cargando = true, errorCarga = null, hoy = LocalDate.now()) }
        try {
            coroutineScope {
                val mes = _estado.value.mes
                val desde = mes.minusMonths(MESES_INFORME - 1L).atDay(1)
                val historial = async { repo.movimientos(desde, mes.atEndOfMonth()) }
                val transferencias = async { repo.transferencias(desde, mes.atEndOfMonth()) }
                val cuentas = async { repo.cuentas() }
                val sinCuenta = async { repo.contarSinCuenta() }
                val presupuestos = async { repo.presupuestos() }
                val metas = async { repo.metas() }
                val compromisos = async { repo.compromisos() }
                val pagos = async { repo.pagos() }
                val categorias = async { repo.categorias() }
                val deudas = async { repo.deudas() }
                val abonosDeuda = async { repo.abonosDeuda() }
                // Las categorías propias llegan solo con su id: aquí se completan con nombre, ícono y color.
                val porClave = categorias.await().associateBy { it.clave }
                val completar = { c: Categoria -> porClave[c.clave] ?: c }
                val nuevo = FinanzasEstado(
                    historial = historial.await().map { it.copy(categoria = completar(it.categoria)) },
                    transferencias = transferencias.await(),
                    cuentas = cuentas.await(),
                    sinCuenta = sinCuenta.await(),
                    presupuestos = presupuestos.await().map { it.copy(categoria = completar(it.categoria)) },
                    metas = metas.await(),
                    compromisos = compromisos.await().map { it.copy(categoria = completar(it.categoria)) },
                    pagos = pagos.await(),
                    categoriasPropias = porClave.values.toList(),
                    deudas = deudas.await(),
                    abonosDeuda = abonosDeuda.await(),
                )
                _estado.update {
                    it.copy(
                        historial = nuevo.historial,
                        transferencias = nuevo.transferencias,
                        cuentas = nuevo.cuentas,
                        sinCuenta = nuevo.sinCuenta,
                        presupuestos = nuevo.presupuestos,
                        metas = nuevo.metas,
                        compromisos = nuevo.compromisos,
                        pagos = nuevo.pagos,
                        categoriasPropias = nuevo.categoriasPropias,
                        deudas = nuevo.deudas,
                        abonosDeuda = nuevo.abonosDeuda,
                        cargando = false,
                    )
                }
            }
            // Los ingresos fijos cuya fecha llegó se anotan solos; después se recarga para verlos.
            val pendientes = ingresosPorAnotar(_estado.value.compromisos, _estado.value.pagos, _estado.value.hoy)
            if (pendientes.isNotEmpty() && anotarIngresos(pendientes)) cargar()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _estado.update { it.copy(cargando = false, errorCarga = mensajeDeError(e)) }
        }
    }

    /** Devuelve si se pudo anotar. Si falla (sin conexión), se reintenta en la próxima carga. */
    private suspend fun anotarIngresos(pendientes: List<ProximoPago>): Boolean = try {
        pendientes.forEach { repo.guardarMovimiento(movimientoDeIngreso(it)) }
        val mensaje = pendientes.singleOrNull()?.let { "Se anotó solo tu ingreso: ${it.compromiso.nombre}, ${pesos(it.compromiso.monto)}" }
            ?: "Se anotaron solos ${pendientes.size} ingresos fijos"
        _estado.update { it.copy(mensaje = mensaje) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    override fun limpiarError() = _estado.update { it.copy(errorOperacion = null) }
    override fun mensajeVisto() = _estado.update { it.copy(mensaje = null) }

    override fun guardarMovimiento(movimiento: Movimiento, alTerminar: () -> Unit) =
        ejecutar(alTerminar, despues = { avisarPresupuesto(movimiento) }) { repo.guardarMovimiento(movimiento) }

    override fun borrarMovimiento(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarMovimiento(id) }

    override fun guardarCuenta(cuenta: Cuenta, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarCuenta(cuenta) }

    override fun borrarCuenta(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarCuenta(id) }

    override fun asignarSinCuenta(cuentaId: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.asignarSinCuenta(cuentaId) }

    override fun guardarTransferencia(transferencia: Transferencia, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarTransferencia(transferencia) }

    override fun borrarTransferencia(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarTransferencia(id) }

    override fun guardarPresupuesto(presupuesto: Presupuesto, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarPresupuesto(presupuesto) }

    override fun borrarPresupuesto(categoria: Categoria, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarPresupuesto(categoria) }

    override fun guardarCategoria(categoria: Categoria, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarCategoria(categoria) }

    override fun guardarDeuda(deuda: Deuda, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarDeuda(deuda) }

    override fun borrarDeuda(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarDeuda(id) }

    override fun guardarAbonoDeuda(abono: AbonoDeuda, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarAbonoDeuda(abono) }

    override fun borrarAbonoDeuda(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarAbonoDeuda(id) }

    override fun guardarMeta(meta: Meta, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarMeta(meta) }

    override fun abonarMeta(id: String, monto: Long, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.abonarMeta(id, monto) }

    override fun borrarMeta(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarMeta(id) }

    override fun guardarCompromiso(compromiso: Compromiso, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarCompromiso(compromiso) }

    override fun borrarCompromiso(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarCompromiso(id) }

    /** Pagar un compromiso es registrar un gasto de hoy enlazado a él. */
    override fun pagar(pago: ProximoPago, cuentaId: String?, alTerminar: () -> Unit) {
        val gasto = Movimiento(
            id = UUID.randomUUID().toString(),
            tipo = Tipo.GASTO,
            monto = pago.compromiso.monto,
            categoria = pago.compromiso.categoria,
            descripcion = pago.compromiso.nombre,
            fecha = LocalDate.now(),
            compromisoId = pago.compromiso.id,
            periodo = pago.periodo,
            cuentaId = cuentaId,
        )
        guardarMovimiento(gasto, alTerminar)
    }

    override fun exportar(escribir: suspend (String) -> Unit) {
        viewModelScope.launch {
            val mensaje = try {
                val desde = LocalDate.of(1900, 1, 1)
                val hasta = LocalDate.of(2999, 12, 31)
                val todos = repo.movimientos(desde, hasta)
                escribir(aCsv(todos, repo.transferencias(desde, hasta), repo.cuentas()))
                if (todos.size == 1) "Se exportó 1 movimiento" else "Se exportaron ${todos.size} movimientos"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "No se pudo exportar. ${mensajeDeError(e)}"
            }
            _estado.update { it.copy(mensaje = mensaje) }
        }
    }

    private fun ejecutar(alTerminar: () -> Unit, despues: () -> Unit = {}, accion: suspend () -> Unit) {
        if (_estado.value.guardando) return // evita duplicar con un doble toque
        _estado.update { it.copy(guardando = true, errorOperacion = null) }
        viewModelScope.launch {
            try {
                accion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { it.copy(guardando = false, errorOperacion = mensajeDeError(e)) }
                return@launch
            }
            _estado.update { it.copy(guardando = false) }
            alTerminar()
            recargar()
            carga?.join()
            if (_estado.value.errorCarga == null) despues()
        }
    }

    private fun avisarPresupuesto(movimiento: Movimiento) {
        val actual = _estado.value
        if (movimiento.tipo != Tipo.GASTO || YearMonth.from(movimiento.fecha) != actual.mes) return
        val uso = usoPresupuestos(actual.presupuestos, actual.movimientos)
            .find { it.presupuesto.categoria == movimiento.categoria } ?: return
        val nombre = movimiento.categoria.etiqueta
        val mensaje = when (uso.estado) {
            EstadoPresupuesto.SUPERADO -> "Superaste el presupuesto de $nombre por ${pesos(-uso.disponible)}"
            EstadoPresupuesto.CERCA -> "Te quedan ${pesos(uso.disponible)} en $nombre este mes"
            EstadoPresupuesto.BIEN -> return
        }
        _estado.update { it.copy(mensaje = mensaje) }
    }
}
