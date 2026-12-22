package cl.finanzas.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.data.mensajeDeError
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.EstadoPresupuesto
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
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
    val movimientos: List<Movimiento> = emptyList(),
    val presupuestos: List<Presupuesto> = emptyList(),
    val metas: List<Meta> = emptyList(),
    val compromisos: List<Compromiso> = emptyList(),
    val pagos: List<PagoHecho> = emptyList(),
    val cargando: Boolean = true,
    val errorCarga: String? = null,
    val guardando: Boolean = false,
    /** Error de la última operación; se muestra dentro del formulario abierto. */
    val errorOperacion: String? = null,
    /** Aviso breve al pie de la pantalla. */
    val mensaje: String? = null,
)

/** Lo que las pantallas pueden pedir. [alTerminar] solo se llama si la operación resultó. */
interface Acciones {
    fun cambiarMes(mes: YearMonth)
    fun recargar()
    fun limpiarError()
    fun mensajeVisto()
    fun guardarMovimiento(movimiento: Movimiento, alTerminar: () -> Unit)
    fun borrarMovimiento(id: String, alTerminar: () -> Unit)
    fun guardarPresupuesto(presupuesto: Presupuesto, alTerminar: () -> Unit)
    fun borrarPresupuesto(categoria: Categoria, alTerminar: () -> Unit)
    fun guardarMeta(meta: Meta, alTerminar: () -> Unit)
    fun abonarMeta(id: String, monto: Long, alTerminar: () -> Unit)
    fun borrarMeta(id: String, alTerminar: () -> Unit)
    fun guardarCompromiso(compromiso: Compromiso, alTerminar: () -> Unit)
    fun borrarCompromiso(id: String, alTerminar: () -> Unit)
    fun pagar(pago: ProximoPago, alTerminar: () -> Unit)
}

class FinanzasViewModel(private val repo: FinanzasRepository) : ViewModel(), Acciones {

    private val _estado = MutableStateFlow(FinanzasEstado())
    val estado = _estado.asStateFlow()
    private var carga: Job? = null

    override fun cambiarMes(mes: YearMonth) {
        // Se vacía la lista para no mostrar los datos de un mes bajo el título de otro.
        _estado.update { it.copy(mes = mes, movimientos = emptyList()) }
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
                val movimientos = async { repo.movimientos(_estado.value.mes) }
                val presupuestos = async { repo.presupuestos() }
                val metas = async { repo.metas() }
                val compromisos = async { repo.compromisos() }
                val pagos = async { repo.pagos() }
                val nuevo = FinanzasEstado(
                    movimientos = movimientos.await(),
                    presupuestos = presupuestos.await(),
                    metas = metas.await(),
                    compromisos = compromisos.await(),
                    pagos = pagos.await(),
                )
                _estado.update {
                    it.copy(
                        movimientos = nuevo.movimientos,
                        presupuestos = nuevo.presupuestos,
                        metas = nuevo.metas,
                        compromisos = nuevo.compromisos,
                        pagos = nuevo.pagos,
                        cargando = false,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _estado.update { it.copy(cargando = false, errorCarga = mensajeDeError(e)) }
        }
    }

    override fun limpiarError() = _estado.update { it.copy(errorOperacion = null) }
    override fun mensajeVisto() = _estado.update { it.copy(mensaje = null) }

    override fun guardarMovimiento(movimiento: Movimiento, alTerminar: () -> Unit) =
        ejecutar(alTerminar, despues = { avisarPresupuesto(movimiento) }) { repo.guardarMovimiento(movimiento) }

    override fun borrarMovimiento(id: String, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarMovimiento(id) }

    override fun guardarPresupuesto(presupuesto: Presupuesto, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.guardarPresupuesto(presupuesto) }

    override fun borrarPresupuesto(categoria: Categoria, alTerminar: () -> Unit) =
        ejecutar(alTerminar) { repo.borrarPresupuesto(categoria) }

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
    override fun pagar(pago: ProximoPago, alTerminar: () -> Unit) {
        val gasto = Movimiento(
            id = UUID.randomUUID().toString(),
            tipo = Tipo.GASTO,
            monto = pago.compromiso.monto,
            categoria = pago.compromiso.categoria,
            descripcion = pago.compromiso.nombre,
            fecha = LocalDate.now(),
            compromisoId = pago.compromiso.id,
            periodo = pago.periodo,
        )
        guardarMovimiento(gasto, alTerminar)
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
