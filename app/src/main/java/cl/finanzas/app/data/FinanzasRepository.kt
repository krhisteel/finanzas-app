package cl.finanzas.app.data

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import java.time.YearMonth

/** Los "guardar" crean o actualizan según el id: repetir uno tras un corte de red no duplica. */
interface FinanzasRepository {
    suspend fun movimientos(mes: YearMonth): List<Movimiento>
    suspend fun guardarMovimiento(movimiento: Movimiento)
    suspend fun borrarMovimiento(id: String)

    suspend fun presupuestos(): List<Presupuesto>
    suspend fun guardarPresupuesto(presupuesto: Presupuesto)
    suspend fun borrarPresupuesto(categoria: Categoria)

    suspend fun metas(): List<Meta>
    /** Guarda los datos de la meta sin tocar lo ahorrado, que solo cambia con [abonarMeta]. */
    suspend fun guardarMeta(meta: Meta)
    suspend fun abonarMeta(id: String, monto: Long)
    suspend fun borrarMeta(id: String)

    suspend fun compromisos(): List<Compromiso>
    suspend fun guardarCompromiso(compromiso: Compromiso)
    suspend fun borrarCompromiso(id: String)
    suspend fun pagos(): List<PagoHecho>
}
