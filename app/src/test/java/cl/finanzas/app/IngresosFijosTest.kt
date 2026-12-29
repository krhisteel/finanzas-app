package cl.finanzas.app

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.PagoHecho
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.ingresosPorAnotar
import cl.finanzas.app.domain.movimientoDeIngreso
import cl.finanzas.app.domain.proximosIngresos
import cl.finanzas.app.domain.proximosPagos
import cl.finanzas.app.ui.FinanzasViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class IngresosFijosTest {
    private val hoy = LocalDate.of(2026, 12, 29)
    private fun sueldo(primero: LocalDate, meses: Int? = null) =
        Compromiso("s", "Sueldo", 850_000, Categoria.SUELDO, primero, meses, Tipo.INGRESO, "banco")

    @Test fun `no se anota antes de su fecha`() {
        assertTrue(ingresosPorAnotar(listOf(sueldo(hoy.plusDays(1))), emptyList(), hoy).isEmpty())
    }

    @Test fun `se anota el mismo día`() {
        val pendientes = ingresosPorAnotar(listOf(sueldo(hoy)), emptyList(), hoy)
        assertEquals(listOf(YearMonth.of(2026, 12)), pendientes.map { it.periodo })
        val movimiento = movimientoDeIngreso(pendientes.single())
        assertEquals(Tipo.INGRESO, movimiento.tipo)
        assertEquals(850_000L, movimiento.monto)
        assertEquals(hoy, movimiento.fecha)
        assertEquals("banco", movimiento.cuentaId)
        assertEquals("Sueldo", movimiento.descripcion)
    }

    @Test fun `pone al día los meses que faltan y salta los ya anotados`() {
        val ingreso = sueldo(LocalDate.of(2026, 9, 5))
        val pendientes = ingresosPorAnotar(listOf(ingreso), listOf(PagoHecho("s", YearMonth.of(2026, 10))), hoy)
        assertEquals(listOf(9, 11, 12), pendientes.map { it.periodo.monthValue })
    }

    @Test fun `respeta los meses que dura`() {
        val pendientes = ingresosPorAnotar(listOf(sueldo(LocalDate.of(2026, 9, 5), meses = 2)), emptyList(), hoy)
        assertEquals(listOf(9, 10), pendientes.map { it.periodo.monthValue })
        assertTrue(proximosIngresos(listOf(sueldo(LocalDate.of(2026, 9, 5), 2)), pendientes.map { PagoHecho("s", it.periodo) }).isEmpty())
    }

    @Test fun `el día 31 llega el último día de los meses cortos`() {
        val pendientes = ingresosPorAnotar(listOf(sueldo(LocalDate.of(2026, 1, 31))), emptyList(), LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 2, 28), pendientes[1].vence)
    }

    @Test fun `anotar dos veces el mismo mes da el mismo movimiento`() {
        val pendiente = ingresosPorAnotar(listOf(sueldo(hoy)), emptyList(), hoy).single()
        assertEquals(movimientoDeIngreso(pendiente).id, movimientoDeIngreso(pendiente).id)
    }

    @Test fun `los ingresos no aparecen como pagos por hacer`() {
        assertTrue(proximosPagos(listOf(sueldo(hoy)), emptyList()).isEmpty())
    }

    @Before fun antes() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun despues() = Dispatchers.resetMain()

    @Test fun `al cargar se anota solo y avisa, sin duplicar`() = runTest {
        val repo = RepositorioFalso()
        repo.compromisos += sueldo(LocalDate.now())
        val vm = FinanzasViewModel(repo)
        vm.recargar()
        advanceUntilIdle()
        assertEquals(1, repo.movimientos.size)
        assertEquals("Se anotó solo tu ingreso: Sueldo, $850.000", vm.estado.value.mensaje)
        assertEquals(850_000L, vm.estado.value.movimientos.single().monto)
        vm.recargar()
        advanceUntilIdle()
        assertEquals(1, repo.movimientos.size)
    }

    @Test fun `sin conexion se reintenta en la siguiente carga`() = runTest {
        val repo = RepositorioFalso()
        repo.compromisos += sueldo(LocalDate.now())
        repo.fallarAlGuardar = true
        val vm = FinanzasViewModel(repo)
        vm.recargar()
        advanceUntilIdle()
        assertEquals(null, vm.estado.value.errorCarga)
        assertTrue(repo.movimientos.isEmpty())
        repo.fallarAlGuardar = false
        vm.recargar()
        advanceUntilIdle()
        assertEquals(1, repo.movimientos.size)
    }
}
