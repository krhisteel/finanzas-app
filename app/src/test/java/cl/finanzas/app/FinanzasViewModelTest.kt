package cl.finanzas.app

import cl.finanzas.app.domain.*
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class FinanzasViewModelTest {
    private val repo = RepositorioFalso()

    @Before fun antes() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun despues() = Dispatchers.resetMain()

    private fun gasto(id: String, monto: Long) =
        Movimiento(id, Tipo.GASTO, monto, Categoria.OCIO, "", LocalDate.now())

    @Test fun `avisa al superar el presupuesto`() = runTest {
        repo.presupuestos += Presupuesto(Categoria.OCIO, 1_000)
        val vm = FinanzasViewModel(repo)
        vm.guardarMovimiento(gasto("a", 1_500)) {}
        advanceUntilIdle()
        assertEquals("Superaste el presupuesto de Ocio por $500", vm.estado.value.mensaje)
    }

    @Test fun `exporta todo aunque se mire otro mes`() = runTest {
        repo.movimientos += gasto("viejo", 1).copy(fecha = LocalDate.of(2020, 1, 1))
        repo.movimientos += gasto("nuevo", 2)
        val vm = FinanzasViewModel(repo)
        var csv = ""
        vm.exportar { csv = it }
        advanceUntilIdle()
        assertEquals(3, csv.trim().lines().size)
        assertEquals("Se exportaron 2 movimientos", vm.estado.value.mensaje)
    }

    @Test fun `si no se puede escribir el archivo se avisa`() = runTest {
        val vm = FinanzasViewModel(repo)
        vm.exportar { throw IOException() }
        advanceUntilIdle()
        assertTrue(vm.estado.value.mensaje!!.startsWith("No se pudo exportar"))
    }

    @Test fun `un doble toque guarda una sola vez`() = runTest {
        val vm = FinanzasViewModel(repo)
        vm.guardarMovimiento(gasto("a", 100)) {}
        vm.guardarMovimiento(gasto("b", 100)) {}
        advanceUntilIdle()
        assertEquals(listOf("a"), repo.movimientos.map { it.id })
    }

    @Test fun `si falla no cierra el formulario y muestra el error`() = runTest {
        repo.falla = IOException()
        val vm = FinanzasViewModel(repo)
        var cerrado = false
        vm.guardarMovimiento(gasto("a", 100)) { cerrado = true }
        advanceUntilIdle()
        assertFalse(cerrado)
        assertFalse(vm.estado.value.guardando)
        assertTrue(vm.estado.value.errorOperacion!!.startsWith("Sin conexión"))
    }

    @Test fun `pagar registra el gasto y borrarlo devuelve el mes a pendiente`() = runTest {
        val arriendo = Compromiso("c", "Arriendo", 300, Categoria.VIVIENDA, LocalDate.now(), cuotas = 1)
        repo.compromisos += arriendo
        val vm = FinanzasViewModel(repo)
        vm.pagar(proximoPago(arriendo, emptyList())!!, "banco") {}
        advanceUntilIdle()
        assertNull(proximoPago(arriendo, vm.estado.value.pagos))
        assertEquals(300, resumir(vm.estado.value.movimientos).gastos)
        assertEquals("banco", vm.estado.value.movimientos.single().cuentaId)

        vm.borrarMovimiento(vm.estado.value.movimientos.single().id) {}
        advanceUntilIdle()
        assertEquals(YearMonth.now(), proximoPago(arriendo, vm.estado.value.pagos)!!.periodo)
    }
}
