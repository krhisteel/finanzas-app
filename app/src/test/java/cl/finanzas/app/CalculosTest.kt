package cl.finanzas.app

import cl.finanzas.app.domain.*
import cl.finanzas.app.recordatorios.textoRecordatorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalculosTest {
    private val hoy = LocalDate.of(2026, 3, 10)
    private fun gasto(monto: Long, categoria: Categoria = Categoria.OCIO) =
        Movimiento("$monto$categoria", Tipo.GASTO, monto, categoria, "", hoy)
    private fun compromiso(primero: LocalDate, cuotas: Int? = null) =
        Compromiso("c", "Arriendo", 300_000, Categoria.VIVIENDA, primero, cuotas)
    private fun pagado(vararg meses: YearMonth) = meses.map { PagoHecho("c", it) }

    @Test fun `el saldo resta gastos a ingresos`() {
        val sueldo = Movimiento("s", Tipo.INGRESO, 1_000, Categoria.SUELDO, "", hoy)
        assertEquals(-500, resumir(listOf(sueldo, gasto(1_500))).saldo)
    }

    @Test fun `el presupuesto avisa al 80 y se supera sobre el 100 por ciento`() {
        fun estado(gastado: Long) = UsoPresupuesto(Presupuesto(Categoria.OCIO, 1_000), gastado).estado
        assertEquals(EstadoPresupuesto.BIEN, estado(799))
        assertEquals(EstadoPresupuesto.CERCA, estado(800))
        assertEquals(EstadoPresupuesto.CERCA, estado(1_000))
        assertEquals(EstadoPresupuesto.SUPERADO, estado(1_001))
    }

    @Test fun `solo cuenta el gasto de la misma categoria`() {
        val uso = usoPresupuestos(
            listOf(Presupuesto(Categoria.OCIO, 1_000)),
            listOf(gasto(300), gasto(200), gasto(900, Categoria.SALUD)),
        ).single()
        assertEquals(500, uso.gastado)
    }

    @Test fun `el dia 31 vence el ultimo dia de los meses cortos`() {
        val pago = proximoPago(compromiso(LocalDate.of(2026, 1, 31)), pagado(YearMonth.of(2026, 1)))!!
        assertEquals(LocalDate.of(2026, 2, 28), pago.vence)
        assertEquals(EstadoPago.VENCIDO, pago.estado(hoy))
    }

    @Test fun `sigue pendiente el mes impago mas antiguo`() {
        val c = compromiso(LocalDate.of(2026, 1, 5))
        assertEquals(YearMonth.of(2026, 2), proximoPago(c, pagado(YearMonth.of(2026, 1), YearMonth.of(2026, 3)))!!.periodo)
    }

    @Test fun `una compra en cuotas termina al pagarlas todas`() {
        val c = compromiso(LocalDate.of(2025, 12, 5), cuotas = 2)
        assertEquals(2, proximoPago(c, pagado(YearMonth.of(2025, 12)))!!.numeroCuota)
        assertNull(proximoPago(c, pagado(YearMonth.of(2025, 12), YearMonth.of(2026, 1))))
    }

    @Test fun `avisa desde tres dias antes`() {
        fun estado(dia: Int) = proximoPago(compromiso(LocalDate.of(2026, 3, dia)), emptyList())!!.estado(hoy)
        assertEquals(EstadoPago.VENCIDO, estado(9))
        assertEquals(EstadoPago.PROXIMO, estado(10))
        assertEquals(EstadoPago.PROXIMO, estado(13))
        assertEquals(EstadoPago.FUTURO, estado(14))
    }

    @Test fun `texto del recordatorio`() {
        val pago = proximoPago(compromiso(LocalDate.of(2026, 3, 11)), emptyList())!!
        assertEquals("Arriendo ($300.000) vence mañana", textoRecordatorio(pago, hoy))
    }

    @Test fun `el ahorro mensual se redondea hacia arriba`() {
        fun necesario(limite: LocalDate?, ahorrado: Long = 0) =
            ahorroMensualNecesario(Meta("m", "Viaje", 1_000, ahorrado, limite), hoy)
        assertEquals(334L, necesario(LocalDate.of(2026, 6, 1)))
        assertEquals(1_000L, necesario(LocalDate.of(2026, 3, 31)))
        assertNull(necesario(null))
        assertNull(necesario(LocalDate.of(2026, 3, 9)))
        assertNull(necesario(LocalDate.of(2026, 6, 1), ahorrado = 1_000))
    }

    @Test fun `el patrimonio separa la deuda y omite las archivadas`() {
        fun cuenta(tipo: TipoCuenta, saldo: Long, archivada: Boolean = false) =
            Cuenta("$tipo$saldo", "", tipo, 0, saldo, archivada)
        val total = patrimonio(
            listOf(
                cuenta(TipoCuenta.BANCO, 100), cuenta(TipoCuenta.EFECTIVO, -10), cuenta(TipoCuenta.CREDITO, -30),
                cuenta(TipoCuenta.CREDITO, 5), cuenta(TipoCuenta.AHORRO, 999, archivada = true),
            )
        )
        assertEquals(Patrimonio(disponible = 95, deuda = 30), total)
    }

    @Test fun `sugiere la ultima cuenta usada que siga activa`() {
        val cuentas = listOf(
            Cuenta("a", "A", TipoCuenta.BANCO, 0, 0), Cuenta("b", "B", TipoCuenta.BANCO, 0, 0),
            Cuenta("c", "C", TipoCuenta.BANCO, 0, 0, archivada = true),
        )
        assertEquals("b", cuentaSugerida(cuentas, listOf(gasto(1).copy(cuentaId = "c"), gasto(2).copy(cuentaId = "b")))?.id)
        assertEquals("a", cuentaSugerida(cuentas, emptyList())?.id)
    }

    @Test fun `corregir el saldo mueve el saldo de partida`() {
        val cuenta = Cuenta("a", "A", TipoCuenta.BANCO, saldoInicial = 100, saldo = 70).conSaldo(200)
        assertEquals(230, cuenta.saldoInicial)
    }

    @Test fun `formato de pesos`() {
        assertEquals("$0", pesos(0))
        assertEquals("$999", pesos(999))
        assertEquals("-$1.234.567", pesos(-1_234_567))
    }
}
