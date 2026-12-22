package cl.finanzas.app

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import cl.finanzas.app.domain.*
import cl.finanzas.app.ui.AccesoEstado
import cl.finanzas.app.ui.FinanzasViewModel
import cl.finanzas.app.ui.PantallaAcceso
import cl.finanzas.app.ui.PantallaPrincipal
import cl.finanzas.app.ui.PuntosDeMiles
import cl.finanzas.app.ui.TemaFinanzas
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * Los formularios no se prueban aquí: un campo de texto dentro de un diálogo nunca llega
 * a reposo en Robolectric. Sus operaciones están en FinanzasViewModelTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class PantallasTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()
    private val hoy = LocalDate.now()
    private val repo = RepositorioFalso()

    private fun mostrar(oscuro: Boolean = false) {
        val vm = FinanzasViewModel(repo).apply { recargar() }
        regla.setContent {
            val estado by vm.estado.collectAsState()
            TemaFinanzas(oscuro) { PantallaPrincipal(estado, vm, "yo@correo.cl") {} }
        }
        regla.waitForIdle()
    }

    private fun conDatos() {
        fun mov(id: String, tipo: Tipo, monto: Long, c: Categoria, texto: String = "") =
            Movimiento(id, tipo, monto, c, texto, hoy)
        repo.movimientos += listOf(
            mov("1", Tipo.INGRESO, 850_000, Categoria.SUELDO),
            mov("2", Tipo.GASTO, 96_500, Categoria.ALIMENTACION, "Compra del mes en el supermercado grande"),
            mov("3", Tipo.GASTO, 52_000, Categoria.OCIO, "Concierto"),
        )
        repo.presupuestos += listOf(Presupuesto(Categoria.ALIMENTACION, 110_000), Presupuesto(Categoria.OCIO, 40_000))
        repo.metas += Meta("m", "Viaje al sur", 600_000, 150_000, hoy.plusMonths(5))
        repo.compromisos += listOf(
            Compromiso("a", "Arriendo", 320_000, Categoria.VIVIENDA, hoy.minusDays(2), null),
            Compromiso("n", "Notebook", 45_990, Categoria.EDUCACION, hoy.plusDays(12), 6),
        )
    }

    /** Con CAPTURAS=carpeta guarda una imagen de la pantalla; si no, no hace nada. */
    private fun capturar(nombre: String) {
        val carpeta = System.getenv("CAPTURAS") ?: return
        regla.waitForIdle()
        val vista = regla.activity.window.decorView
        val imagen = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888)
        regla.runOnUiThread { vista.draw(android.graphics.Canvas(imagen)) }
        File(carpeta, "$nombre.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pestana(nombre: String): SemanticsNodeInteraction = regla.onAllNodesWithText(nombre).onLast()

    @Test fun `el inicio muestra saldo y lo que hay que atender`() {
        conDatos()
        mostrar()
        regla.onNodeWithText("$701.500").assertIsDisplayed()
        regla.onNodeWithText("Arriendo").assertIsDisplayed()
        regla.onNodeWithText("Superado por $12.000").assertIsDisplayed()
        capturar("1-inicio")
        listOf("Registro", "Límites", "Metas", "Pagos").forEachIndexed { i, nombre ->
            pestana(nombre).performClick()
            capturar("${i + 2}-$nombre")
        }
        regla.onNodeWithText("Cuota 1 de 6").assertIsDisplayed()
    }

    @Test fun `modo oscuro`() {
        conDatos()
        mostrar(oscuro = true)
        capturar("6-oscuro")
    }

    @Test fun `marcar un pago como hecho`() {
        conDatos()
        mostrar()
        regla.onNodeWithText("Marcar como pagado").performClick()
        regla.onNodeWithText("Pagado").performClick()
        regla.waitForIdle()
        assertEquals(YearMonth.from(hoy.minusDays(2)), repo.movimientos.last().periodo)
        regla.onNodeWithText("Por pagar").assertDoesNotExist()
    }

    @Test fun `pantalla de acceso`() {
        regla.setContent { TemaFinanzas { PantallaAcceso(AccesoEstado(), { _, _ -> }, { _, _ -> }) } }
        regla.onNodeWithText("Entrar").assertIsNotEnabled()
        capturar("7-acceso")
    }

    @Test fun `el cursor calza con los puntos de miles`() {
        val transformado = PuntosDeMiles.filter(AnnotatedString("1234567"))
        assertEquals("1.234.567", transformado.text.text)
        val mapa = transformado.offsetMapping
        for (i in 0..7) assertEquals(i, mapa.transformedToOriginal(mapa.originalToTransformed(i)))
        assertEquals(9, mapa.originalToTransformed(7))
    }
}
