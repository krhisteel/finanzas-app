package cl.finanzas.app

import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.TipoDeuda
import cl.finanzas.app.domain.estadoDeudas
import cl.finanzas.app.domain.resumirDeudas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DeudasTest {
    private val hoy = LocalDate.of(2026, 12, 29)
    private val prestamo = Deuda("p", TipoDeuda.ME_DEBEN, "Camila", 50_000, hoy.minusDays(10), vence = hoy.minusDays(1))
    private val credito = Deuda("c", TipoDeuda.DEBO, "Tío Juan", 200_000, hoy.minusMonths(2))
    private val saldada = Deuda("s", TipoDeuda.DEBO, "Pedro", 10_000, hoy.minusMonths(3))
    private val abonos = listOf(
        AbonoDeuda("a1", "p", 20_000, hoy.minusDays(5)),
        AbonoDeuda("a2", "c", 50_000, hoy.minusMonths(1)),
        AbonoDeuda("a3", "c", 25_000, hoy.minusDays(3)),
        AbonoDeuda("a4", "s", 10_000, hoy.minusMonths(2)),
    )

    @Test fun `calcula lo pagado y lo que falta`() {
        val estados = estadoDeudas(listOf(prestamo, credito, saldada), abonos).associateBy { it.deuda.id }
        assertEquals(30_000L, estados.getValue("p").pendiente)
        assertEquals(125_000L, estados.getValue("c").pendiente)
        assertEquals(75_000L, estados.getValue("c").pagado)
        assertEquals(0.375f, estados.getValue("c").avance, 0.001f)
        assertTrue(estados.getValue("s").saldada)
        assertEquals("a3", estados.getValue("c").abonos.first().id) // el más reciente primero
    }

    @Test fun `vencida solo si tiene fecha pasada y no está saldada`() {
        val estados = estadoDeudas(listOf(prestamo, credito, saldada.copy(vence = hoy.minusDays(30))), abonos).associateBy { it.deuda.id }
        assertTrue(estados.getValue("p").vencida(hoy))
        assertFalse(estados.getValue("c").vencida(hoy))
        assertFalse(estados.getValue("s").vencida(hoy))
    }

    @Test fun `las saldadas van al final y el resumen solo suma lo pendiente`() {
        val estados = estadoDeudas(listOf(saldada, credito, prestamo), abonos)
        assertEquals("s", estados.last().deuda.id)
        assertEquals("p", estados.first().deuda.id) // tiene vencimiento: va primero
        val resumen = resumirDeudas(estados)
        assertEquals(125_000L, resumen.debo)
        assertEquals(30_000L, resumen.meDeben)
        assertTrue(resumen.hay)
        assertFalse(resumirDeudas(estadoDeudas(listOf(saldada), abonos)).hay)
    }
}
