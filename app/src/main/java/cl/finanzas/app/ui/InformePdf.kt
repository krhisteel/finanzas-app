package cl.finanzas.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import cl.finanzas.app.domain.InformeMensual
import cl.finanzas.app.domain.TipoDeuda
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.titulo
import java.io.File
import java.io.OutputStream

// Tamaño A4 en puntos (1/72 de pulgada).
const val ANCHO_PAGINA = 595
const val ALTO_PAGINA = 842
private const val MARGEN = 44f
private const val DERECHA = ANCHO_PAGINA - MARGEN
private const val ANCHO_UTIL = DERECHA - MARGEN

private const val ROSA = 0xFF9C3D63.toInt()
private const val ROSA_CLARO = 0xFFFBD9E5.toInt()
private const val ROSA_FONDO = 0xFFFDF3F6.toInt()
private const val TEXTO = 0xFF22191C.toInt()
private const val TEXTO_SUAVE = 0xFF524348.toInt()
private const val LINEA = 0xFFE6D3D9.toInt()
private const val AZUL = 0xFF3E6FB0.toInt()
private const val GASTO = 0xFFC2477A.toInt()
private const val ROJO = 0xFFB3261E.toInt()
private const val VERDE = 0xFF2E7D4F.toInt()

/** Escribe el informe como PDF en [salida]. */
fun escribirInformePdf(informe: InformeMensual, salida: OutputStream) {
    val documento = PdfDocument()
    try {
        var numero = 0
        var pagina: PdfDocument.Page? = null
        dibujarInforme(
            informe,
            nuevaPagina = {
                pagina?.let(documento::finishPage)
                numero++
                documento.startPage(PdfDocument.PageInfo.Builder(ANCHO_PAGINA, ALTO_PAGINA, numero).create())
                    .also { pagina = it }.canvas
            },
        )
        pagina?.let(documento::finishPage)
        documento.writeTo(salida)
    } finally {
        documento.close()
    }
}

/** Crea el PDF en la caché de la app y abre el menú para compartirlo (correo, WhatsApp, Drive...). */
fun compartirInformePdf(contexto: Context, informe: InformeMensual) {
    val carpeta = File(contexto.cacheDir, "informes").apply { mkdirs() }
    carpeta.listFiles()?.forEach { it.delete() }
    val archivo = File(carpeta, informe.nombreArchivo)
    archivo.outputStream().use { escribirInformePdf(informe, it) }
    val uri: Uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
    val enviar = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, informe.nombreArchivo.removeSuffix(".pdf"))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    contexto.startActivity(Intent.createChooser(enviar, "Compartir informe").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Dibuja el informe página por página. [nuevaPagina] entrega el lienzo de una página en blanco:
 * en la app es una página del PDF, en las pruebas una imagen.
 */
fun dibujarInforme(informe: InformeMensual, nuevaPagina: () -> Canvas) {
    Hoja(informe, nuevaPagina).dibujar()
}

private class Hoja(private val informe: InformeMensual, private val nuevaPagina: () -> Canvas) {
    private lateinit var lienzo: Canvas
    private var y = 0f
    private var pagina = 0

    private fun pincel(tamano: Float, color: Int = TEXTO, negrita: Boolean = false, alinear: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            this.color = color
            typeface = Typeface.create(Typeface.SANS_SERIF, if (negrita) Typeface.BOLD else Typeface.NORMAL)
            textAlign = alinear
        }

    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)

    fun dibujar() {
        empezarPagina()
        encabezado()
        cifras()
        categorias()
        presupuestos()
        cuentasYDeudas()
        movimientos()
        pie()
    }

    private fun empezarPagina() {
        if (pagina > 0) pie()
        lienzo = nuevaPagina()
        pagina++
        y = MARGEN
        if (pagina > 1) {
            texto("Informe de ${informe.mes.titulo().lowercase()}", MARGEN, y + 10, pincel(9f, TEXTO_SUAVE))
            y += 28
        }
    }

    /** Pasa a una página nueva si no caben [alto] puntos más. */
    private fun reservar(alto: Float) {
        if (y + alto > ALTO_PAGINA - MARGEN - 20) empezarPagina()
    }

    private fun pie() {
        val p = pincel(8f, TEXTO_SUAVE)
        texto("Mis Finanzas · generado el ${informe.generado.corta()}", MARGEN, ALTO_PAGINA - 26f, p)
        texto("Página $pagina", DERECHA, ALTO_PAGINA - 26f, pincel(8f, TEXTO_SUAVE, alinear = Paint.Align.RIGHT))
    }

    private fun texto(valor: String, x: Float, base: Float, p: Paint, ancho: Float? = null) {
        val visible = if (ancho == null || p.measureText(valor) <= ancho) valor else {
            val cabe = p.breakText(valor, true, ancho - p.measureText("…"), null)
            valor.take(cabe).trimEnd() + "…"
        }
        lienzo.drawText(visible, x, base, p)
    }

    private fun rect(izq: Float, arriba: Float, der: Float, abajo: Float, color: Int, radio: Float = 0f) {
        relleno.color = color
        lienzo.drawRoundRect(RectF(izq, arriba, der, abajo), radio, radio, relleno)
    }

    private fun titulo(valor: String, alto: Float) {
        reservar(36 + alto)
        y += 18
        texto(valor, MARGEN, y + 12, pincel(13f, ROSA, negrita = true))
        y += 22
    }

    private fun encabezado() {
        rect(0f, 0f, ANCHO_PAGINA.toFloat(), 104f, ROSA_FONDO)
        rect(0f, 100f, ANCHO_PAGINA.toFloat(), 104f, ROSA)
        texto("MIS FINANZAS", MARGEN, 40f, pincel(9f, ROSA, negrita = true).apply { letterSpacing = 0.15f })
        texto("Informe de ${informe.mes.titulo().lowercase()}", MARGEN, 70f, pincel(24f, TEXTO, negrita = true))
        texto(
            "Generado el ${informe.generado.corta()}", DERECHA, 40f,
            pincel(9f, TEXTO_SUAVE, alinear = Paint.Align.RIGHT),
        )
        y = 128f
    }

    private fun cifras() {
        val r = informe.resumen
        val ancho = (ANCHO_UTIL - 24) / 3
        listOf(
            Triple("Ingresos", pesos(r.ingresos), AZUL),
            Triple("Gastos", pesos(r.gastos), GASTO),
            Triple("Balance", pesos(r.saldo), if (r.saldo < 0) ROJO else VERDE),
        ).forEachIndexed { i, (nombre, valor, color) ->
            val x = MARGEN + i * (ancho + 12)
            rect(x, y, x + ancho, y + 62, ROSA_FONDO, 8f)
            rect(x, y + 10, x + 3, y + 52, color)
            texto(nombre, x + 14, y + 22, pincel(9.5f, TEXTO_SUAVE))
            texto(valor, x + 14, y + 46, pincel(17f, TEXTO, negrita = true), ancho - 20)
        }
        y += 80
        val detalles = buildList {
            add("Tasa de ahorro: " + (informe.tasaAhorro?.let { "$it%" } ?: "sin ingresos"))
            add("Gasto diario promedio: ${pesos(informe.gastoDiario)}")
            informe.cambioGastos?.let {
                add(
                    when {
                        it > 0 -> "Gastaste $it% más que el mes anterior"
                        it < 0 -> "Gastaste ${-it}% menos que el mes anterior"
                        else -> "Gastaste lo mismo que el mes anterior"
                    }
                )
            }
        }
        texto(detalles.joinToString("   ·   "), MARGEN, y, pincel(9.5f, TEXTO_SUAVE), ANCHO_UTIL)
        y += 8
    }

    private fun categorias() {
        if (informe.categorias.isEmpty()) return
        titulo("Gastos por categoría", 22f)
        val mayor = informe.categorias.first().monto.toFloat()
        val nombre = pincel(10f)
        val monto = pincel(10f, negrita = true, alinear = Paint.Align.RIGHT)
        val suave = pincel(9f, TEXTO_SUAVE, alinear = Paint.Align.RIGHT)
        val inicioBarra = MARGEN + 130
        val finBarra = DERECHA - 170
        informe.categorias.forEach { linea ->
            reservar(22f)
            texto(linea.categoria.etiqueta, MARGEN, y + 12, nombre, 122f)
            rect(inicioBarra, y + 5, finBarra, y + 13, ROSA_CLARO, 4f)
            rect(inicioBarra, y + 5, inicioBarra + (finBarra - inicioBarra) * linea.monto / mayor, y + 13, GASTO, 4f)
            texto("${linea.porcentaje}%", DERECHA - 118, y + 12, suave)
            texto(pesos(linea.monto), DERECHA - 52, y + 12, monto)
            val cambio = linea.cambio
            if (cambio != null && cambio != 0) {
                texto(
                    (if (cambio > 0) "+" else "−") + "${kotlin.math.abs(cambio)}%", DERECHA, y + 12,
                    pincel(9f, if (cambio > 0) ROJO else VERDE, alinear = Paint.Align.RIGHT),
                )
            }
            y += 22
        }
        texto(
            "El último número compara con el mes anterior.", MARGEN, y + 6, pincel(8.5f, TEXTO_SUAVE),
        )
        y += 10
    }

    private fun presupuestos() {
        if (informe.presupuestos.isEmpty()) return
        titulo("Presupuestos", 22f)
        informe.presupuestos.forEach { uso ->
            reservar(22f)
            val limite = uso.presupuesto.limite
            val excedido = uso.gastado > limite
            texto(uso.presupuesto.categoria.etiqueta, MARGEN, y + 12, pincel(10f), 140f)
            texto("${pesos(uso.gastado)} de ${pesos(limite)}", MARGEN + 150, y + 12, pincel(10f, TEXTO_SUAVE))
            texto(
                if (excedido) "Superado por ${pesos(uso.gastado - limite)}" else "Quedan ${pesos(limite - uso.gastado)}",
                DERECHA, y + 12, pincel(10f, if (excedido) ROJO else VERDE, negrita = true, alinear = Paint.Align.RIGHT),
            )
            y += 22
        }
    }

    private fun cuentasYDeudas() {
        if (informe.cuentas.isNotEmpty()) {
            titulo("Saldo de mis cuentas hoy", 22f)
            informe.cuentas.forEach { cuenta ->
                reservar(22f)
                texto(cuenta.nombre, MARGEN, y + 12, pincel(10f), ANCHO_UTIL - 140)
                texto(
                    pesos(cuenta.saldo), DERECHA, y + 12,
                    pincel(10f, if (cuenta.saldo < 0) ROJO else TEXTO, negrita = true, alinear = Paint.Align.RIGHT),
                )
                y += 22
            }
        }
        if (informe.deudas.isNotEmpty()) {
            titulo("Deudas pendientes", 22f)
            informe.deudas.forEach { estado ->
                reservar(22f)
                val deuda = estado.deuda
                texto(deuda.persona, MARGEN, y + 12, pincel(10f), 150f)
                texto(
                    (if (deuda.tipo == TipoDeuda.DEBO) "Le debes" else "Te debe") +
                        (deuda.vence?.let { " · vence el ${it.corta()}" } ?: ""),
                    MARGEN + 160, y + 12, pincel(10f, TEXTO_SUAVE),
                )
                texto(
                    pesos(estado.pendiente), DERECHA, y + 12,
                    pincel(10f, if (deuda.tipo == TipoDeuda.DEBO) TEXTO else AZUL, negrita = true, alinear = Paint.Align.RIGHT),
                )
                y += 22
            }
        }
    }

    private fun movimientos() {
        titulo("Movimientos del mes", 44f)
        if (informe.movimientos.isEmpty()) {
            texto("No hubo movimientos este mes.", MARGEN, y + 12, pincel(10f, TEXTO_SUAVE))
            y += 22
            return
        }
        val columnas = floatArrayOf(MARGEN + 8, MARGEN + 66, MARGEN + 262, MARGEN + 372)
        fun cabecera() {
            rect(MARGEN, y, DERECHA, y + 22, ROSA_FONDO, 4f)
            val p = pincel(9f, TEXTO_SUAVE, negrita = true)
            listOf("Fecha", "Descripción", "Categoría", "Cuenta").forEachIndexed { i, t -> texto(t, columnas[i], y + 15, p) }
            texto("Monto", DERECHA - 8, y + 15, pincel(9f, TEXTO_SUAVE, negrita = true, alinear = Paint.Align.RIGHT))
            y += 26
        }
        cabecera()
        val normal = pincel(9.5f)
        val suave = pincel(9.5f, TEXTO_SUAVE)
        informe.movimientos.forEach { m ->
            if (y + 20 > ALTO_PAGINA - MARGEN - 20) {
                empezarPagina()
                cabecera()
            }
            texto(m.fecha.corta(), columnas[0], y + 12, suave, 56f)
            texto(m.descripcion.ifBlank { m.categoria.etiqueta }, columnas[1], y + 12, normal, 188f)
            texto(m.categoria.etiqueta, columnas[2], y + 12, suave, 104f)
            texto(nombreCuenta(m.cuentaId), columnas[3], y + 12, suave, 80f)
            val ingreso = m.tipo == Tipo.INGRESO
            texto(
                (if (ingreso) "+" else "−") + pesos(m.monto), DERECHA - 8, y + 12,
                pincel(9.5f, if (ingreso) AZUL else TEXTO, negrita = ingreso, alinear = Paint.Align.RIGHT),
            )
            relleno.color = LINEA
            lienzo.drawRect(MARGEN, y + 19.5f, DERECHA, y + 20f, relleno)
            y += 20
        }
        reservar(30f)
        y += 8
        texto("${informe.movimientos.size} movimientos", MARGEN + 8, y + 12, pincel(9.5f, TEXTO_SUAVE))
        texto(
            "Balance ${pesos(informe.resumen.saldo)}", DERECHA - 8, y + 12,
            pincel(10f, negrita = true, alinear = Paint.Align.RIGHT),
        )
        y += 22
    }

    private fun nombreCuenta(id: String?) = id?.let { informe.nombresCuentas[it] } ?: ""
}
