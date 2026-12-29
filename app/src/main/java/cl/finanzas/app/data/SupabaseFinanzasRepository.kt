package cl.finanzas.app.data

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.TipoDeuda
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.TipoCuenta
import cl.finanzas.app.domain.Transferencia
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.YearMonth

/**
 * Lee y escribe en Supabase. No filtra por usuario: de eso se encargan las políticas RLS
 * de la base de datos, y user_id se completa allá con la cuenta de la sesión.
 */
class SupabaseFinanzasRepository(private val supabase: SupabaseClient) : FinanzasRepository {

    override suspend fun movimientos(desde: LocalDate, hasta: LocalDate): List<Movimiento> = todas { primera, ultima ->
        supabase.from("movimientos").select {
            filter {
                // Sin "and", el segundo filtro sobre la misma columna se pierde.
                and {
                    gte("fecha", desde.toString())
                    lte("fecha", hasta.toString())
                }
            }
            order("fecha", Order.DESCENDING)
            order("creado_en", Order.DESCENDING)
            order("id", Order.ASCENDING)
            range(primera, ultima)
        }.decodeList<MovimientoFila>()
    }.map { it.aDominio() }

    override suspend fun guardarMovimiento(movimiento: Movimiento) {
        supabase.from("movimientos").upsert(MovimientoFila(movimiento))
    }

    override suspend fun borrarMovimiento(id: String) = borrar("movimientos", "id", id)

    override suspend fun cuentas(): List<Cuenta> =
        supabase.from("cuentas_con_saldo").select { order("creado_en", Order.ASCENDING) }
            .decodeList<CuentaFila>().map { fila ->
                val tipo = TipoCuenta.entries.find { it.name.lowercase() == fila.tipo } ?: TipoCuenta.BANCO
                Cuenta(fila.id, fila.nombre, tipo, fila.saldoInicial, fila.saldo, fila.archivada)
            }

    override suspend fun guardarCuenta(cuenta: Cuenta) {
        supabase.from("cuentas").upsert(
            with(cuenta) { CuentaDatosFila(id, nombre, tipo.name.lowercase(), saldoInicial, archivada) }
        )
    }

    override suspend fun borrarCuenta(id: String) = borrar("cuentas", "id", id)

    override suspend fun contarSinCuenta(): Long =
        supabase.from("movimientos").select(Columns.list("id")) {
            count(Count.EXACT)
            filter { exact("cuenta_id", null) }
            limit(1)
        }.countOrNull() ?: 0

    override suspend fun asignarSinCuenta(cuentaId: String) {
        supabase.from("movimientos").update(buildJsonObject { put("cuenta_id", cuentaId) }) {
            filter { exact("cuenta_id", null) }
        }
    }

    override suspend fun transferencias(desde: LocalDate, hasta: LocalDate): List<Transferencia> =
        todas { primera, ultima ->
            supabase.from("transferencias").select {
                filter {
                    and {
                        gte("fecha", desde.toString())
                        lte("fecha", hasta.toString())
                    }
                }
                order("fecha", Order.DESCENDING)
                order("creado_en", Order.DESCENDING)
                order("id", Order.ASCENDING)
                range(primera, ultima)
            }.decodeList<TransferenciaFila>()
        }.map { Transferencia(it.id, it.origenId, it.destinoId, it.monto, LocalDate.parse(it.fecha)) }

    override suspend fun guardarTransferencia(transferencia: Transferencia) {
        supabase.from("transferencias").upsert(
            with(transferencia) { TransferenciaFila(id, origenId, destinoId, monto, fecha.toString()) }
        )
    }

    override suspend fun borrarTransferencia(id: String) = borrar("transferencias", "id", id)

    override suspend fun presupuestos(): List<Presupuesto> =
        supabase.from("presupuestos").select().decodeList<PresupuestoFila>()
            .map { Presupuesto(categoria(it.categoria, Tipo.GASTO), it.limite) }

    override suspend fun guardarPresupuesto(presupuesto: Presupuesto) {
        supabase.from("presupuestos")
            .upsert(PresupuestoFila(presupuesto.categoria.clave, presupuesto.limite)) {
                onConflict = "user_id,categoria"
            }
    }

    override suspend fun borrarPresupuesto(categoria: Categoria) =
        borrar("presupuestos", "categoria", categoria.clave)

    override suspend fun metas(): List<Meta> =
        supabase.from("metas").select { order("creado_en", Order.ASCENDING) }
            .decodeList<MetaFila>()
            .map { Meta(it.id, it.nombre, it.objetivo, it.ahorrado, it.fechaLimite?.let(LocalDate::parse)) }

    override suspend fun guardarMeta(meta: Meta) {
        supabase.from("metas")
            .upsert(MetaDatosFila(meta.id, meta.nombre, meta.objetivo, meta.fechaLimite?.toString()))
    }

    override suspend fun abonarMeta(id: String, monto: Long) {
        supabase.postgrest.rpc("abonar_meta", buildJsonObject {
            put("p_meta", id)
            put("p_monto", monto)
        })
    }

    override suspend fun borrarMeta(id: String) = borrar("metas", "id", id)

    override suspend fun compromisos(): List<Compromiso> =
        supabase.from("compromisos").select().decodeList<CompromisoFila>().map {
            val tipo = if (it.tipo == "ingreso") Tipo.INGRESO else Tipo.GASTO
            Compromiso(
                it.id, it.nombre, it.monto, categoria(it.categoria, tipo),
                LocalDate.parse(it.primerPago), it.cuotas, tipo, it.cuentaId,
            )
        }

    override suspend fun guardarCompromiso(compromiso: Compromiso) {
        supabase.from("compromisos").upsert(
            with(compromiso) {
                CompromisoFila(id, nombre, monto, categoria.clave, primerPago.toString(), cuotas, tipo.name.lowercase(), cuentaId)
            }
        )
    }

    override suspend fun borrarCompromiso(id: String) = borrar("compromisos", "id", id)

    override suspend fun categorias(): List<Categoria> =
        supabase.from("categorias").select { order("creado_en", Order.ASCENDING) }.decodeList<CategoriaFila>().map {
            Categoria(it.id, it.nombre, if (it.tipo == "ingreso") Tipo.INGRESO else Tipo.GASTO, it.icono, it.color, it.archivada)
        }

    override suspend fun guardarCategoria(categoria: Categoria) {
        supabase.from("categorias").upsert(
            with(categoria) {
                CategoriaFila(clave, etiqueta.trim(), tipo.name.lowercase(), icono ?: "etiqueta", color ?: "rosa", archivada)
            }
        )
    }

    override suspend fun deudas(): List<Deuda> =
        supabase.from("deudas").select { order("fecha", Order.ASCENDING) }.decodeList<DeudaFila>().map {
            Deuda(
                it.id, if (it.tipo == "debo") TipoDeuda.DEBO else TipoDeuda.ME_DEBEN, it.persona, it.monto,
                LocalDate.parse(it.fecha), it.vence?.let(LocalDate::parse), it.nota, it.cuentaId,
            )
        }

    override suspend fun guardarDeuda(deuda: Deuda) {
        supabase.from("deudas").upsert(
            with(deuda) {
                DeudaFila(
                    id, tipo.name.lowercase(), persona.trim(), monto, fecha.toString(), vence?.toString(), nota.trim(), cuentaId,
                )
            }
        )
    }

    override suspend fun borrarDeuda(id: String) = borrar("deudas", "id", id)

    override suspend fun abonosDeuda(): List<AbonoDeuda> = todas { desde, hasta ->
        supabase.from("abonos_deuda").select {
            order("id", Order.ASCENDING)
            range(desde, hasta)
        }.decodeList<AbonoDeudaFila>()
    }.map { AbonoDeuda(it.id, it.deudaId, it.monto, LocalDate.parse(it.fecha), it.cuentaId) }

    override suspend fun guardarAbonoDeuda(abono: AbonoDeuda) {
        supabase.from("abonos_deuda").upsert(
            with(abono) { AbonoDeudaFila(id, deudaId, monto, fecha.toString(), cuentaId) }
        )
    }

    override suspend fun borrarAbonoDeuda(id: String) = borrar("abonos_deuda", "id", id)

    override suspend fun pagos(): List<PagoHecho> = todas { desde, hasta ->
        supabase.from("movimientos").select(Columns.list("compromiso_id", "periodo")) {
            filter { gte("compromiso_id", UUID_MINIMO) } // descarta los que no pagan un compromiso
            order("id", Order.ASCENDING)
            range(desde, hasta)
        }.decodeList<PagoFila>()
    }.map { PagoHecho(it.compromisoId, YearMonth.from(LocalDate.parse(it.periodo))) }

    private suspend fun borrar(tabla: String, columna: String, valor: String) {
        supabase.from(tabla).delete { filter { eq(columna, valor) } }
    }

    /** Supabase entrega como máximo 1000 filas por consulta: pide páginas hasta terminar. */
    private suspend fun <T> todas(pagina: suspend (Long, Long) -> List<T>): List<T> {
        val resultado = mutableListOf<T>()
        do {
            val desde = resultado.size.toLong()
            val filas = pagina(desde, desde + FILAS_POR_PAGINA - 1)
            resultado += filas
        } while (filas.size == FILAS_POR_PAGINA)
        return resultado
    }

    private companion object {
        const val FILAS_POR_PAGINA = 1000
        const val UUID_MINIMO = "00000000-0000-0000-0000-000000000000"
    }
}

/** Una categoría que esta versión no conoce se muestra como "Otros" en vez de hacer fallar la carga. */
private fun categoria(clave: String, tipo: Tipo): Categoria = Categoria.desde(clave, tipo)

// Filas tal como están en la base. Sin valores por defecto, para que los null también se envíen.

@Serializable
private data class MovimientoFila(
    val id: String,
    val tipo: String,
    val monto: Long,
    val categoria: String,
    val descripcion: String,
    val fecha: String,
    @SerialName("compromiso_id") val compromisoId: String?,
    val periodo: String?,
    @SerialName("cuenta_id") val cuentaId: String?,
) {
    constructor(m: Movimiento) : this(
        m.id, m.tipo.name.lowercase(), m.monto, m.categoria.clave, m.descripcion, m.fecha.toString(),
        m.compromisoId, m.periodo?.atDay(1)?.toString(), m.cuentaId,
    )

    fun aDominio(): Movimiento {
        val tipo = if (tipo == "ingreso") Tipo.INGRESO else Tipo.GASTO
        return Movimiento(
            id, tipo, monto, categoria(categoria, tipo), descripcion, LocalDate.parse(fecha),
            compromisoId, periodo?.let { YearMonth.from(LocalDate.parse(it)) }, cuentaId,
        )
    }
}

@Serializable
private data class CuentaFila(
    val id: String,
    val nombre: String,
    val tipo: String,
    @SerialName("saldo_inicial") val saldoInicial: Long,
    val saldo: Long,
    val archivada: Boolean,
)

@Serializable
private data class CuentaDatosFila(
    val id: String,
    val nombre: String,
    val tipo: String,
    @SerialName("saldo_inicial") val saldoInicial: Long,
    val archivada: Boolean,
)

@Serializable
private data class TransferenciaFila(
    val id: String,
    @SerialName("origen_id") val origenId: String,
    @SerialName("destino_id") val destinoId: String,
    val monto: Long,
    val fecha: String,
)

@Serializable
private data class PresupuestoFila(val categoria: String, val limite: Long)

@Serializable
private data class MetaFila(
    val id: String,
    val nombre: String,
    val objetivo: Long,
    val ahorrado: Long,
    @SerialName("fecha_limite") val fechaLimite: String?,
)

@Serializable
private data class MetaDatosFila(
    val id: String,
    val nombre: String,
    val objetivo: Long,
    @SerialName("fecha_limite") val fechaLimite: String?,
)

@Serializable
private data class CompromisoFila(
    val id: String,
    val nombre: String,
    val monto: Long,
    val categoria: String,
    @SerialName("primer_pago") val primerPago: String,
    val cuotas: Int?,
    val tipo: String,
    @SerialName("cuenta_id") val cuentaId: String?,
)

@Serializable
private data class CategoriaFila(
    val id: String,
    val nombre: String,
    val tipo: String,
    val icono: String,
    val color: String,
    val archivada: Boolean,
)

@Serializable
private data class DeudaFila(
    val id: String,
    val tipo: String,
    val persona: String,
    val monto: Long,
    val fecha: String,
    val vence: String?,
    val nota: String,
    @SerialName("cuenta_id") val cuentaId: String?,
)

@Serializable
private data class AbonoDeudaFila(
    val id: String,
    @SerialName("deuda_id") val deudaId: String,
    val monto: Long,
    val fecha: String,
    @SerialName("cuenta_id") val cuentaId: String?,
)

@Serializable
private data class PagoFila(@SerialName("compromiso_id") val compromisoId: String, val periodo: String)
