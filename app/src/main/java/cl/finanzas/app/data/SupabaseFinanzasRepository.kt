package cl.finanzas.app.data

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.Tipo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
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

    override suspend fun movimientos(mes: YearMonth): List<Movimiento> = todas { desde, hasta ->
        supabase.from("movimientos").select {
            filter {
                // Sin "and", el segundo filtro sobre la misma columna se pierde.
                and {
                    gte("fecha", mes.atDay(1).toString())
                    lte("fecha", mes.atEndOfMonth().toString())
                }
            }
            order("fecha", Order.DESCENDING)
            order("creado_en", Order.DESCENDING)
            order("id", Order.ASCENDING)
            range(desde, hasta)
        }.decodeList<MovimientoFila>()
    }.map { it.aDominio() }

    override suspend fun guardarMovimiento(movimiento: Movimiento) {
        supabase.from("movimientos").upsert(MovimientoFila(movimiento))
    }

    override suspend fun borrarMovimiento(id: String) = borrar("movimientos", "id", id)

    override suspend fun presupuestos(): List<Presupuesto> =
        supabase.from("presupuestos").select().decodeList<PresupuestoFila>()
            .map { Presupuesto(categoria(it.categoria, Tipo.GASTO), it.limite) }

    override suspend fun guardarPresupuesto(presupuesto: Presupuesto) {
        supabase.from("presupuestos")
            .upsert(PresupuestoFila(presupuesto.categoria.name, presupuesto.limite)) {
                onConflict = "user_id,categoria"
            }
    }

    override suspend fun borrarPresupuesto(categoria: Categoria) =
        borrar("presupuestos", "categoria", categoria.name)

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
            Compromiso(
                it.id, it.nombre, it.monto, categoria(it.categoria, Tipo.GASTO),
                LocalDate.parse(it.primerPago), it.cuotas,
            )
        }

    override suspend fun guardarCompromiso(compromiso: Compromiso) {
        supabase.from("compromisos").upsert(
            with(compromiso) {
                CompromisoFila(id, nombre, monto, categoria.name, primerPago.toString(), cuotas)
            }
        )
    }

    override suspend fun borrarCompromiso(id: String) = borrar("compromisos", "id", id)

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
private fun categoria(nombre: String, tipo: Tipo): Categoria =
    Categoria.entries.find { it.name == nombre }
        ?: if (tipo == Tipo.GASTO) Categoria.OTROS_GASTOS else Categoria.OTROS_INGRESOS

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
) {
    constructor(m: Movimiento) : this(
        m.id, m.tipo.name.lowercase(), m.monto, m.categoria.name, m.descripcion, m.fecha.toString(),
        m.compromisoId, m.periodo?.atDay(1)?.toString(),
    )

    fun aDominio(): Movimiento {
        val tipo = if (tipo == "ingreso") Tipo.INGRESO else Tipo.GASTO
        return Movimiento(
            id, tipo, monto, categoria(categoria, tipo), descripcion, LocalDate.parse(fecha),
            compromisoId, periodo?.let { YearMonth.from(LocalDate.parse(it)) },
        )
    }
}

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
)

@Serializable
private data class PagoFila(@SerialName("compromiso_id") val compromisoId: String, val periodo: String)
