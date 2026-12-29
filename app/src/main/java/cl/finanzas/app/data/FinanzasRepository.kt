package cl.finanzas.app.data

import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.Transferencia
import java.time.LocalDate

/** Los "guardar" crean o actualizan según el id: repetir uno tras un corte de red no duplica. */
interface FinanzasRepository {
    /** Movimientos entre dos fechas, ambas incluidas, del más nuevo al más antiguo. */
    suspend fun movimientos(desde: LocalDate, hasta: LocalDate): List<Movimiento>
    suspend fun guardarMovimiento(movimiento: Movimiento)
    suspend fun borrarMovimiento(id: String)

    suspend fun cuentas(): List<Cuenta>
    suspend fun guardarCuenta(cuenta: Cuenta)
    /** Falla si la cuenta tiene movimientos o transferencias: en ese caso se archiva. */
    suspend fun borrarCuenta(id: String)
    suspend fun contarSinCuenta(): Long
    suspend fun asignarSinCuenta(cuentaId: String)

    suspend fun transferencias(desde: LocalDate, hasta: LocalDate): List<Transferencia>
    suspend fun guardarTransferencia(transferencia: Transferencia)
    suspend fun borrarTransferencia(id: String)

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

    /** Las categorías propias, incluidas las archivadas. */
    suspend fun categorias(): List<Categoria>
    suspend fun guardarCategoria(categoria: Categoria)

    suspend fun deudas(): List<Deuda>
    suspend fun guardarDeuda(deuda: Deuda)
    /** Borra también sus pagos. */
    suspend fun borrarDeuda(id: String)
    suspend fun abonosDeuda(): List<AbonoDeuda>
    suspend fun guardarAbonoDeuda(abono: AbonoDeuda)
    suspend fun borrarAbonoDeuda(id: String)
}
