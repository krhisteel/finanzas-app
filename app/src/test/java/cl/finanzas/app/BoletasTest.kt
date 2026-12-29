package cl.finanzas.app

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.LineaLeida
import cl.finanzas.app.domain.leerBoleta
import cl.finanzas.app.domain.sugerirCategoria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BoletasTest {
    private val hoy = LocalDate.of(2026, 12, 29)
    private fun leer(texto: String) = leerBoleta(texto.trimIndent().lines().map { LineaLeida(it) }, hoy)

    @Test fun `boleta de supermercado`() {
        val boleta = leer(
            """
            SUPERMERCADO LIDER
            WALMART CHILE S.A.
            R.U.T.: 76.042.014-K
            BOLETA ELECTRONICA N° 123456789
            FECHA: 28/12/2026 HORA: 18:42
            LECHE ENTERA 1L        1.090
            PAN MARRAQUETA KG      2.390
            SUBTOTAL              3.480
            TOTAL                $ 3.480
            EFECTIVO              10.000
            VUELTO                 6.520
            """
        )
        assertEquals(3_480L, boleta.monto)
        assertEquals(LocalDate.of(2026, 12, 28), boleta.fecha)
        assertEquals("Supermercado Lider", boleta.comercio)
        assertEquals(Categoria.ALIMENTACION, boleta.categoria)
    }

    @Test fun `el total en otra columna a la misma altura`() {
        val lineas = listOf(
            LineaLeida("COPEC", 0f, 20f, 100f),
            LineaLeida("Fecha 27-12-26", 30f, 50f, 0f),
            LineaLeida("Neto", 60f, 80f, 0f),
            LineaLeida("TOTAL", 90f, 110f, 0f),
            LineaLeida("26.050", 62f, 78f, 300f),
            LineaLeida("31.000", 92f, 108f, 300f),
        )
        val boleta = leerBoleta(lineas, hoy)
        assertEquals(31_000L, boleta.monto)
        assertEquals(LocalDate.of(2026, 12, 27), boleta.fecha)
        assertEquals(Categoria.TRANSPORTE, boleta.categoria)
    }

    @Test fun `el total en la línea siguiente`() {
        val boleta = leer(
            """
            Farmacias Cruz Verde
            TOTAL A PAGAR
            $12.990
            """
        )
        assertEquals(12_990L, boleta.monto)
        assertEquals(Categoria.SALUD, boleta.categoria)
    }

    @Test fun `sin la palabra total usa el monto mayor sin contar el efectivo`() {
        val boleta = leer(
            """
            Cafe Altura
            Cortado          2.800
            Croissant        3.200
            Propina          600
            Monto            6.600
            Efectivo        20.000
            """
        )
        assertEquals(6_600L, boleta.monto)
        assertEquals("Cafe Altura", boleta.comercio)
        assertEquals(Categoria.ALIMENTACION, boleta.categoria)
    }

    @Test fun `ignora el RUT el folio y la hora`() {
        val boleta = leer(
            """
            BOLETA ELECTRONICA
            RUT 96.792.430-K
            FOLIO 4512398
            12:30:45
            """
        )
        assertNull(boleta.monto)
    }

    @Test fun `fechas en distintos formatos y descarta las futuras`() {
        assertEquals(LocalDate.of(2026, 12, 3), leer("Fecha 3 dic 2026").fecha)
        assertEquals(LocalDate.of(2026, 11, 15), leer("2026-11-15 10:00").fecha)
        assertEquals(LocalDate.of(2026, 12, 20), leer("Vence 10/01/2027\nEmision 20.12.2026").fecha)
        assertNull(leer("sin fecha").fecha)
    }

    @Test fun `no confunde subtotal ni total iva con el total`() {
        val boleta = leer(
            """
            SUBTOTAL 20.000
            TOTAL IVA 3.193
            TOTAL 18.000
            """
        )
        assertEquals(18_000L, boleta.monto)
    }

    @Test fun `sugiere categorías por el comercio`() {
        assertEquals(Categoria.CUENTAS, sugerirCategoria("ENTEL PCS"))
        assertEquals(Categoria.ROPA, sugerirCategoria("Falabella Retail"))
        assertEquals(Categoria.EDUCACION, sugerirCategoria("Librería Antártica"))
        assertNull(sugerirCategoria("Comercial Pérez"))
    }
}
