package cl.finanzas.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val ESPANOL: Locale = Locale.forLanguageTag("es-CL")
private val FECHA = DateTimeFormatter.ofPattern("d MMM yyyy", ESPANOL)
private val MES = DateTimeFormatter.ofPattern("LLLL yyyy", ESPANOL)

/** 1234567 -> "1.234.567" */
fun conPuntos(digitos: String): String =
    digitos.reversed().chunked(3).joinToString(".").reversed()

/** -15000 -> "-$15.000" */
fun pesos(monto: Long): String = (if (monto < 0) "-$" else "$") + conPuntos(abs(monto).toString())

private val MES_CORTO = DateTimeFormatter.ofPattern("LLL", ESPANOL)

/** "dic" */
fun YearMonth.abreviado(): String = format(MES_CORTO).trimEnd('.')

fun LocalDate.corta(): String = format(FECHA)

fun YearMonth.titulo(): String = format(MES).replaceFirstChar { it.titlecase(ESPANOL) }
