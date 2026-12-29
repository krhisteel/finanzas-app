package cl.finanzas.app

import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.Tipo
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriasTest {
    private val id = "4f9a8b2c-1d3e-4f5a-9b8c-7d6e5f4a3b2c"
    private val mascotas = Categoria(id, "Mascotas", Tipo.GASTO, "mascota", "verde")

    @Test fun `las predefinidas se leen por su nombre de siempre`() {
        assertEquals(Categoria.SALUD, Categoria.desde("SALUD", Tipo.GASTO))
        assertEquals("Salud", Categoria.desde("SALUD", Tipo.GASTO).etiqueta)
        assertFalse(Categoria.SALUD.propia)
    }

    @Test fun `una clave desconocida cae en otros y un id queda como propia`() {
        assertEquals(Categoria.OTROS_GASTOS, Categoria.desde("ALGO_RARO", Tipo.GASTO))
        assertEquals(Categoria.OTROS_INGRESOS, Categoria.desde("ALGO_RARO", Tipo.INGRESO))
        val propia = Categoria.desde(id, Tipo.GASTO)
        assertTrue(propia.propia)
        assertEquals(mascotas, propia) // iguales por la clave, aunque falte el nombre
    }

    @Test fun `las propias activas se ofrecen antes de otros y las archivadas no`() {
        val gimnasio = Categoria("11111111-1111-1111-1111-111111111111", "Gimnasio", Tipo.GASTO, "deporte", "azul", archivada = true)
        val opciones = Categoria.de(Tipo.GASTO, listOf(mascotas, gimnasio))
        assertEquals(Categoria.OTROS_GASTOS, opciones.last())
        assertEquals(mascotas, opciones[opciones.size - 2])
        assertFalse(gimnasio in opciones)
        assertFalse(mascotas in Categoria.de(Tipo.INGRESO, listOf(mascotas)))
    }

    @Before fun antes() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun despues() = Dispatchers.resetMain()

    @Test fun `al cargar se completan nombre icono y color`() = runTest {
        val repo = RepositorioFalso()
        repo.categorias += mascotas
        repo.movimientos += Movimiento("m", Tipo.GASTO, 15_000, Categoria.desde(id, Tipo.GASTO), "Comida del perro", LocalDate.now())
        repo.presupuestos += Presupuesto(Categoria.desde(id, Tipo.GASTO), 30_000)
        val vm = FinanzasViewModel(repo)
        vm.recargar()
        advanceUntilIdle()
        val categoria = vm.estado.value.movimientos.single().categoria
        assertEquals("Mascotas", categoria.etiqueta)
        assertEquals("verde", categoria.color)
        assertEquals("Mascotas", vm.estado.value.presupuestos.single().categoria.etiqueta)
        assertTrue(mascotas in vm.estado.value.categorias(Tipo.GASTO))
    }
}
