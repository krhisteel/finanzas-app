package cl.finanzas.app

import cl.finanzas.app.domain.*
import cl.finanzas.app.ui.BloqueoViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class InformesTest {
    private val hoy = LocalDate.of(2026, 3, 10)
    private val marzo = YearMonth.of(2026, 3)
    private fun mov(
        fecha: LocalDate, monto: Long = 100, tipo: Tipo = Tipo.GASTO,
        categoria: Categoria = Categoria.ALIMENTACION, texto: String = "",
    ) = Movimiento("$fecha$monto$texto", tipo, monto, categoria, texto, fecha)

    @Test fun `la tendencia trae seis meses en orden y cruza el año`() {
        val meses = tendencia(listOf(mov(LocalDate.of(2025, 10, 31), 70)), marzo)
        assertEquals(YearMonth.of(2025, 10), meses.first().mes)
        assertEquals(70, meses.first().resumen.gastos)
        assertEquals(marzo, meses.last().mes)
        assertEquals(6, meses.size)
    }

    @Test fun `el mes en curso se compara solo hasta el mismo dia`() {
        val historial = listOf(mov(LocalDate.of(2026, 2, 10), 1), mov(LocalDate.of(2026, 2, 11), 2))
        assertEquals(1, mesAnteriorComparable(historial, marzo, hoy).size)
        assertEquals(2, mesAnteriorComparable(historial, marzo, hoy.plusMonths(1)).size)
    }

    @Test fun `variacion, ahorro y gasto diario`() {
        assertEquals(50, variacion(150, 100))
        assertEquals(-25, variacion(75, 100))
        assertNull(variacion(75, 0))
        assertEquals(-50, tasaAhorro(Resumen(100, 150)))
        assertNull(tasaAhorro(Resumen(0, 150)))
        assertEquals(10, gastoDiario(Resumen(0, 100), marzo, hoy))
        assertEquals(10, gastoDiario(Resumen(0, 280), YearMonth.of(2026, 2), hoy))
    }

    @Test fun `busca sin tildes ni mayusculas en descripcion y categoria`() {
        val lista = listOf(
            mov(hoy, texto = "Café"), mov(hoy, texto = "Pan"),
            mov(hoy, texto = "Micro", categoria = Categoria.EDUCACION),
        )
        assertEquals(listOf("Café"), filtrar(lista, " cafe", null).map { it.descripcion })
        assertEquals(listOf("Micro"), filtrar(lista, "EDUCACION", null).map { it.descripcion })
        assertEquals(3, filtrar(lista, "", Tipo.GASTO).size)
        assertEquals(0, filtrar(lista, "", Tipo.INGRESO).size)
    }

    @Test fun `el csv protege separadores, comillas y formulas`() {
        val lineas = aCsv(
            listOf(mov(hoy, 5, texto = "a;\"b\"").copy(cuentaId = "b"), mov(hoy.minusDays(1), 6, texto = "=1+1")),
            listOf(Transferencia("t", "b", "e", 9, hoy.minusDays(2))),
            listOf(Cuenta("b", "Banco", TipoCuenta.BANCO, 0, 0), Cuenta("e", "Efectivo", TipoCuenta.EFECTIVO, 0, 0)),
        ).lines()
        assertEquals("\uFEFFFecha;Tipo;Categoría;Cuenta;Descripción;Monto", lineas[0])
        assertEquals("2026-03-08;Transferencia;;Banco → Efectivo;;9", lineas[1])
        assertEquals("2026-03-09;Gasto;Alimentación;;'=1+1;6", lineas[2])
        assertEquals("2026-03-10;Gasto;Alimentación;Banco;\"a;\"\"b\"\"\";5", lineas[3])
    }

    @Test fun `se bloquea al volver despues de un rato`() {
        var ahora = 0L
        val bloqueo = BloqueoViewModel { ahora }
        assertFalse(bloqueo.desbloqueada)
        bloqueo.desbloquear()
        bloqueo.alSalir()
        ahora += BloqueoViewModel.MARGEN_MS
        bloqueo.alVolver()
        assertTrue(bloqueo.desbloqueada)
        bloqueo.alSalir()
        ahora += BloqueoViewModel.MARGEN_MS + 1
        bloqueo.alVolver()
        assertFalse(bloqueo.desbloqueada)
    }
}
