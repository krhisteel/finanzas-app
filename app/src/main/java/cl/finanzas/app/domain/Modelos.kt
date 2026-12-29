package cl.finanzas.app.domain

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth

enum class Tipo { INGRESO, GASTO }

/**
 * Categoría de un movimiento. Las predefinidas vienen con la app; las propias las crea cada persona.
 * [clave] es lo que se guarda en la base: el nombre en mayúsculas para las predefinidas (no renombrar)
 * y el id para las propias. Dos categorías son iguales si tienen la misma clave.
 */
class Categoria(
    val clave: String,
    val etiqueta: String,
    val tipo: Tipo,
    /** Solo en las propias: el ícono y el color elegidos, por nombre. */
    val icono: String? = null,
    val color: String? = null,
    val archivada: Boolean = false,
) : Serializable {
    val propia get() = clave !in PREDEFINIDAS_POR_CLAVE

    fun copy(etiqueta: String = this.etiqueta, icono: String? = this.icono, color: String? = this.color, archivada: Boolean = this.archivada) =
        Categoria(clave, etiqueta, tipo, icono, color, archivada)

    override fun equals(other: Any?) = other is Categoria && other.clave == clave
    override fun hashCode() = clave.hashCode()
    override fun toString() = etiqueta

    companion object {
        val ALIMENTACION = Categoria("ALIMENTACION", "Alimentación", Tipo.GASTO)
        val VIVIENDA = Categoria("VIVIENDA", "Vivienda", Tipo.GASTO)
        val CUENTAS = Categoria("CUENTAS", "Cuentas básicas", Tipo.GASTO)
        val TRANSPORTE = Categoria("TRANSPORTE", "Transporte", Tipo.GASTO)
        val SALUD = Categoria("SALUD", "Salud", Tipo.GASTO)
        val EDUCACION = Categoria("EDUCACION", "Educación", Tipo.GASTO)
        val OCIO = Categoria("OCIO", "Ocio", Tipo.GASTO)
        val ROPA = Categoria("ROPA", "Ropa", Tipo.GASTO)
        val SUSCRIPCIONES = Categoria("SUSCRIPCIONES", "Suscripciones", Tipo.GASTO)
        val OTROS_GASTOS = Categoria("OTROS_GASTOS", "Otros gastos", Tipo.GASTO)
        val SUELDO = Categoria("SUELDO", "Sueldo", Tipo.INGRESO)
        val HONORARIOS = Categoria("HONORARIOS", "Honorarios", Tipo.INGRESO)
        val BECAS = Categoria("BECAS", "Becas y beneficios", Tipo.INGRESO)
        val VENTAS = Categoria("VENTAS", "Ventas", Tipo.INGRESO)
        val OTROS_INGRESOS = Categoria("OTROS_INGRESOS", "Otros ingresos", Tipo.INGRESO)

        val predefinidas = listOf(
            ALIMENTACION, VIVIENDA, CUENTAS, TRANSPORTE, SALUD, EDUCACION, OCIO, ROPA, SUSCRIPCIONES, OTROS_GASTOS,
            SUELDO, HONORARIOS, BECAS, VENTAS, OTROS_INGRESOS,
        )
        val entries get() = predefinidas

        fun otras(tipo: Tipo) = if (tipo == Tipo.GASTO) OTROS_GASTOS else OTROS_INGRESOS

        /** Las que se ofrecen para elegir: predefinidas, luego las propias activas y al final "Otros". */
        fun de(tipo: Tipo, propias: List<Categoria> = emptyList()): List<Categoria> {
            val otras = otras(tipo)
            return predefinidas.filter { it.tipo == tipo && it != otras } +
                propias.filter { it.tipo == tipo && !it.archivada }.sortedBy { it.etiqueta.lowercase() } +
                otras
        }

        /** Para una clave guardada: la predefinida, o una propia que se completa al cargar las categorías. */
        fun desde(clave: String, tipo: Tipo): Categoria =
            PREDEFINIDAS_POR_CLAVE[clave] ?: if (ES_ID.matches(clave)) Categoria(clave, "Otra categoría", tipo) else otras(tipo)
    }
}

private val PREDEFINIDAS_POR_CLAVE by lazy { Categoria.predefinidas.associateBy { it.clave } }
private val ES_ID = Regex("[0-9a-fA-F-]{36}")

// Son Serializable para que un formulario abierto sobreviva a un giro de pantalla.

data class Movimiento(
    val id: String,
    val tipo: Tipo,
    val monto: Long,
    val categoria: Categoria,
    val descripcion: String,
    val fecha: LocalDate,
    val compromisoId: String? = null,
    val periodo: YearMonth? = null,
    val cuentaId: String? = null,
) : Serializable

data class Presupuesto(val categoria: Categoria, val limite: Long) : Serializable

data class Meta(
    val id: String,
    val nombre: String,
    val objetivo: Long,
    val ahorrado: Long,
    val fechaLimite: LocalDate?,
) : Serializable

/**
 * Algo que se repite cada mes. Un gasto es un pago fijo (con [cuotas], una compra en cuotas).
 * Un ingreso (el sueldo, una beca) se anota solo en [cuentaId] cuando llega su fecha; [cuotas] son los meses que dura.
 */
data class Compromiso(
    val id: String,
    val nombre: String,
    val monto: Long,
    val categoria: Categoria,
    val primerPago: LocalDate,
    val cuotas: Int?,
    val tipo: Tipo = Tipo.GASTO,
    val cuentaId: String? = null,
) : Serializable

/** Mes ya pagado de un compromiso. */
data class PagoHecho(val compromisoId: String, val periodo: YearMonth)
