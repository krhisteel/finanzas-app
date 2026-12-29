package cl.finanzas.app.domain

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth

enum class Tipo { INGRESO, GASTO }

/** El nombre del enum es lo que se guarda en la base de datos: no renombrar, solo agregar. */
enum class Categoria(val etiqueta: String, val tipo: Tipo) {
    ALIMENTACION("Alimentación", Tipo.GASTO),
    VIVIENDA("Vivienda", Tipo.GASTO),
    CUENTAS("Cuentas básicas", Tipo.GASTO),
    TRANSPORTE("Transporte", Tipo.GASTO),
    SALUD("Salud", Tipo.GASTO),
    EDUCACION("Educación", Tipo.GASTO),
    OCIO("Ocio", Tipo.GASTO),
    ROPA("Ropa", Tipo.GASTO),
    SUSCRIPCIONES("Suscripciones", Tipo.GASTO),
    OTROS_GASTOS("Otros gastos", Tipo.GASTO),
    SUELDO("Sueldo", Tipo.INGRESO),
    HONORARIOS("Honorarios", Tipo.INGRESO),
    BECAS("Becas y beneficios", Tipo.INGRESO),
    VENTAS("Ventas", Tipo.INGRESO),
    OTROS_INGRESOS("Otros ingresos", Tipo.INGRESO);

    companion object {
        fun de(tipo: Tipo) = entries.filter { it.tipo == tipo }
    }
}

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
