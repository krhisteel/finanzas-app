package cl.finanzas.app

import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.TipoDeuda
import cl.finanzas.app.domain.TipoEvento
import cl.finanzas.app.domain.estadoDeudas
import cl.finanzas.app.domain.eventosDelMes
import cl.finanzas.app.domain.montoCorto
import cl.finanzas.app.domain.semanasDelMes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarioTest {
    private val diciembre = YearMonth.of(2026, 12)
    private val arriendo = Compromiso("a", "Arriendo", 320_000, Categoria.VIVIENDA, LocalDate.of(2026, 1, 5), null)
    private val notebook = Compromiso("n", "Notebook", 45_990, Categoria.EDUCACION, LocalDate.of(2026, 10, 31), 3)
    private val sueldo = Compromiso("s", "Sueldo", 850_000, Categoria.SUELDO, LocalDate.of(2026, 1, 30), null, Tipo.INGRESO)

    @Test fun `muestra lo que cae en el mes y no lo ya pagado`() {
        val eventos = eventosDelMes(listOf(arriendo, notebook, sueldo), listOf(PagoHecho("n", diciembre)), emptyList(), diciembre)
        assertEquals(listOf("Arriendo", "Sueldo"), eventos.map { it.titulo })
        assertEquals(LocalDate.of(2026, 12, 5), eventos[0].fecha)
        assertEquals(TipoEvento.INGRESO_FIJO, eventos[1].tipo)
    }

    @Test fun `respeta el término de las cuotas y el fin de mes`() {
        assertTrue(eventosDelMes(listOf(notebook), emptyList(), emptyList(), YearMonth.of(2027, 1)).isEmpty())
        val noviembre = eventosDelMes(listOf(notebook), emptyList(), emptyList(), YearMonth.of(2026, 11)).single()
        assertEquals(LocalDate.of(2026, 11, 30), noviembre.fecha)
        assertTrue(eventosDelMes(listOf(arriendo), emptyList(), emptyList(), YearMonth.of(2025, 12)).isEmpty())
    }

    @Test fun `incluye las deudas pendientes que vencen en el mes`() {
        val deudas = listOf(
            Deuda("d1", TipoDeuda.ME_DEBEN, "Camila", 50_000, LocalDate.of(2026, 11, 1), vence = LocalDate.of(2026, 12, 20)),
            Deuda("d2", TipoDeuda.DEBO, "Pedro", 10_000, LocalDate.of(2026, 11, 1), vence = LocalDate.of(2026, 12, 21)),
        )
        val abonos = listOf(AbonoDeuda("x", "d1", 20_000, LocalDate.of(2026, 12, 1)), AbonoDeuda("y", "d2", 10_000, LocalDate.of(2026, 12, 1)))
        val evento = eventosDelMes(emptyList(), emptyList(), estadoDeudas(deudas, abonos), diciembre).single()
        assertEquals("Camila", evento.titulo)
        assertEquals(30_000L, evento.monto) // lo que falta, no el total
    }

    @Test fun `las semanas parten el lunes`() {
        val semanas = semanasDelMes(diciembre) // el 1 de diciembre de 2026 es martes
        assertNull(semanas[0][0])
        assertEquals(1, semanas[0][1]?.dayOfMonth)
        assertTrue(semanas.all { it.size == 7 })
        assertEquals(31, semanas.flatten().count { it != null })
    }

    @Test fun `montos cortos para la celda`() {
        assertEquals("$850", montoCorto(850))
        assertEquals("$96k", montoCorto(96_500))
        assertEquals("$1,2M", montoCorto(1_250_000))
        assertEquals("$2M", montoCorto(2_000_000))
    }
}
