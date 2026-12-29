package cl.finanzas.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import cl.finanzas.app.domain.*
import cl.finanzas.app.ui.ALTO_PAGINA
import cl.finanzas.app.ui.ANCHO_PAGINA
import cl.finanzas.app.ui.dibujarInforme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InformePdfTest {
    private val hoy = LocalDate.of(2026, 12, 29)
    private val mes = YearMonth.from(hoy)
    private val cuentas = listOf(
        Cuenta("banco", "Cuenta corriente", TipoCuenta.BANCO, 0, 412_300),
        Cuenta("visa", "Visa", TipoCuenta.CREDITO, 0, -96_500),
        Cuenta("vieja", "Cuenta cerrada", TipoCuenta.BANCO, 0, 0, archivada = true),
    )

    private fun historial(cantidad: Int = 6): List<Movimiento> = buildList {
        add(Movimiento("s", Tipo.INGRESO, 850_000, Categoria.SUELDO, "Sueldo", mes.atDay(1), cuentaId = "banco"))
        add(Movimiento("a", Tipo.GASTO, 320_000, Categoria.VIVIENDA, "Arriendo", mes.atDay(5), cuentaId = "banco"))
        add(Movimiento("v", Tipo.GASTO, 15_000, Categoria.OTROS_GASTOS, "", mes.atDay(2), cuentaId = "vieja"))
        repeat(cantidad) { i ->
            add(
                Movimiento(
                    "c$i", Tipo.GASTO, 12_000L + i * 1_500, if (i % 3 == 0) Categoria.OCIO else Categoria.ALIMENTACION,
                    if (i == 0) "Compra del mes en el supermercado de la esquina con descuento" else "Gasto $i",
                    mes.atDay(1 + i % 28), cuentaId = if (i % 2 == 0) "visa" else "banco",
                )
            )
        }
        // Mes anterior, completo
        add(Movimiento("p1", Tipo.GASTO, 300_000, Categoria.VIVIENDA, "", mes.minusMonths(1).atDay(5)))
        add(Movimiento("p2", Tipo.GASTO, 40_000, Categoria.ALIMENTACION, "", mes.minusMonths(1).atDay(28)))
        add(Movimiento("p3", Tipo.GASTO, 99_000, Categoria.ALIMENTACION, "", mes.minusMonths(1).atDay(30)))
    }

    private fun informe(cantidad: Int = 6) = informeMensual(
        mes, hoy, historial(cantidad),
        listOf(Presupuesto(Categoria.ALIMENTACION, 60_000), Presupuesto(Categoria.OCIO, 100_000)),
        cuentas,
        estadoDeudas(
            listOf(
                Deuda("d", TipoDeuda.ME_DEBEN, "Camila", 50_000, hoy.minusDays(20), vence = hoy.plusDays(10)),
                Deuda("e", TipoDeuda.DEBO, "Pedro", 10_000, hoy.minusDays(20)),
            ),
            listOf(AbonoDeuda("x", "d", 20_000, hoy), AbonoDeuda("y", "e", 10_000, hoy)),
        ),
    )

    @Test fun `calcula las cifras del mes`() {
        val datos = informe()
        assertEquals(850_000L, datos.resumen.ingresos)
        assertEquals(VIVIENDA_PRIMERO, datos.categorias.first().categoria)
        assertTrue(datos.categorias.sumOf { it.porcentaje } in 98..102)
        // Mes en curso: compara con los mismos días del anterior (el 30 de noviembre no cuenta)
        assertEquals(340_000L, datos.gastosMesAnterior)
        assertEquals(listOf("Cuenta corriente", "Visa"), datos.cuentas.map { it.nombre })
        assertEquals("Cuenta cerrada", datos.nombresCuentas["vieja"]) // sus movimientos siguen mostrando el nombre
        assertEquals(listOf("Camila"), datos.deudas.map { it.deuda.persona }) // la saldada no aparece
        assertEquals("s", datos.movimientos.first().id) // ordenados por fecha
        assertEquals("Informe Diciembre 2026.pdf", datos.nombreArchivo)
    }

    @Test fun `un mes sin movimientos no se cae`() {
        val vacio = informeMensual(mes, hoy, emptyList(), emptyList(), emptyList(), emptyList())
        assertNull(vacio.tasaAhorro)
        assertTrue(vacio.categorias.isEmpty())
        var paginas = 0
        dibujarInforme(vacio) { paginas++; Canvas(Bitmap.createBitmap(ANCHO_PAGINA, ALTO_PAGINA, Bitmap.Config.ARGB_8888)) }
        assertEquals(1, paginas)
    }

    @Test fun `muchos movimientos pasan a mas paginas`() {
        val imagenes = mutableListOf<Bitmap>()
        dibujarInforme(informe(cantidad = 70)) {
            Bitmap.createBitmap(ANCHO_PAGINA * 2, ALTO_PAGINA * 2, Bitmap.Config.ARGB_8888).also {
                imagenes += it
            }.let { Canvas(it).apply { drawColor(Color.WHITE); scale(2f, 2f) } }
        }
        assertTrue(imagenes.size in 3..4)
        System.getenv("CAPTURAS")?.let { carpeta ->
            imagenes.forEachIndexed { i, imagen ->
                File(carpeta, "pdf-pagina-${i + 1}.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private companion object { val VIVIENDA_PRIMERO = Categoria.VIVIENDA }
}
