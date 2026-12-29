package cl.finanzas.app

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import cl.finanzas.app.domain.LineaLeida
import cl.finanzas.app.ui.LectorTexto
import cl.finanzas.app.ui.LocalLectorTexto
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import java.util.Locale
import java.time.format.DateTimeFormatter
import androidx.compose.ui.test.hasContentDescription
import cl.finanzas.app.domain.TipoDeuda
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.AnnotatedString
import cl.finanzas.app.data.Preferencias
import cl.finanzas.app.domain.*
import cl.finanzas.app.ui.AccesoEstado
import cl.finanzas.app.ui.AccionesAcceso
import cl.finanzas.app.ui.Perfil
import cl.finanzas.app.ui.FinanzasViewModel
import cl.finanzas.app.ui.PantallaAcceso
import cl.finanzas.app.ui.PantallaPrincipal
import cl.finanzas.app.ui.PuntosDeMiles
import cl.finanzas.app.ui.TemaFinanzas
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class PantallasTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()
    private val hoy = LocalDate.now()
    private val repo = RepositorioFalso()

    private fun mostrar(oscuro: Boolean = false, nuevoGasto: Boolean = false, lector: LectorTexto = LectorTexto { _, _ -> emptyList() }) {
        val vm = FinanzasViewModel(repo).apply { recargar() }
        val perfil = Perfil("yo@correo.cl", Preferencias(regla.activity))
        // Elegir una foto devuelve al instante una imagen de prueba, sin abrir la galería.
        val registro = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?,
            ) {
                dispatchResult(requestCode, Uri.parse("content://prueba/boleta.jpg"))
            }
        }
        val dueno = object : ActivityResultRegistryOwner { override val activityResultRegistry = registro }
        regla.setContent {
            val estado by vm.estado.collectAsState()
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides dueno, LocalLectorTexto provides lector) {
                TemaFinanzas(oscuro) { PantallaPrincipal(estado, vm, perfil, nuevoGasto) }
            }
        }
        regla.waitForIdle()
    }

    private fun conDatos() {
        fun mov(tipo: Tipo, monto: Long, c: Categoria, texto: String = "", fecha: LocalDate = hoy) {
            val cuenta = if (c == Categoria.OCIO) "tarjeta" else "banco"
            repo.movimientos += Movimiento("${repo.movimientos.size}", tipo, monto, c, texto, fecha, cuentaId = cuenta)
        }
        repo.cuentas += listOf(
            Cuenta("banco", "Cuenta corriente", TipoCuenta.BANCO, 120_000, 0),
            Cuenta("efectivo", "Billetera", TipoCuenta.EFECTIVO, 0, 0),
            Cuenta("tarjeta", "Visa", TipoCuenta.CREDITO, -90_000, 0),
        )
        repo.transferencias += Transferencia("t", "banco", "efectivo", 40_000, hoy)
        mov(Tipo.INGRESO, 850_000, Categoria.SUELDO)
        mov(Tipo.GASTO, 96_500, Categoria.ALIMENTACION, "Compra del mes en el supermercado grande")
        mov(Tipo.GASTO, 52_000, Categoria.OCIO, "Concierto")
        listOf(410_000L, 520_000L, 380_000L, 610_000L, 450_000L).forEachIndexed { i, gasto ->
            val fecha = hoy.minusMonths(i + 1L).withDayOfMonth(1)
            mov(Tipo.INGRESO, 800_000L - i * 40_000, Categoria.SUELDO, fecha = fecha)
            mov(Tipo.GASTO, gasto - 80_000, Categoria.VIVIENDA, fecha = fecha)
            mov(Tipo.GASTO, 80_000, Categoria.ALIMENTACION, fecha = fecha)
        }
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

    private fun tocar(texto: String) {
        regla.onAllNodesWithText(texto).onLast().performClick()
        regla.waitForIdle()
    }

    private fun tocarIcono(descripcion: String) {
        regla.onNodeWithContentDescription(descripcion).performClick()
        regla.waitForIdle()
    }

    private fun escribir(campo: String, texto: String) =
        regla.onNode(hasSetTextAction() and hasText(campo)).performTextInput(texto)

    @Test fun `recorre las secciones`() {
        conDatos()
        mostrar()
        regla.onAllNodesWithText("$701.500").onLast().assertIsDisplayed()
        regla.onNodeWithText("Arriendo").assertIsDisplayed()
        capturar("01-inicio")
        tocar("Registro")
        capturar("02-registro")
        tocar("Informes")
        regla.onNodeWithText("Gastos por categoría").assertIsDisplayed()
        capturar("03-informes")
        tocar("Plan")
        regla.onNodeWithText("Superado por $12.000").assertIsDisplayed()
        capturar("04-presupuestos")
        tocar("Metas")
        capturar("05-metas")
        tocar("Pagos")
        regla.onNodeWithText("Cuota 1 de 6").assertIsDisplayed()
        capturar("06-pagos")
        tocarIcono("Perfil y ajustes")
        regla.onNodeWithText("yo@correo.cl").assertIsDisplayed()
        capturar("07-perfil")
        tocarIcono("Cerrar")
        tocar("Inicio")
        tocar("Administrar")
        capturar("12-cuentas")
        tocar("Transferir")
        capturar("13-transferir")
    }

    @Test fun `deslizar un movimiento lo borra y se puede deshacer`() {
        conDatos()
        mostrar()
        tocar("Registro")
        regla.onNodeWithText("Concierto").performTouchInput { swipeLeft() }
        regla.waitForIdle()
        assertTrue(repo.movimientos.none { it.descripcion == "Concierto" })
        capturar("14-deshacer")
        tocar("Deshacer")
        assertTrue(repo.movimientos.any { it.descripcion == "Concierto" })
        regla.onNodeWithText("Concierto").assertIsDisplayed()
    }

    @Test fun `deslizar hacia los lados cambia de mes`() {
        conDatos()
        mostrar()
        val siguiente = YearMonth.from(hoy).plusMonths(1).titulo()
        regla.onNodeWithText("Mis cuentas").performTouchInput { swipeLeft() }
        regla.onNodeWithText(siguiente).assertIsDisplayed()
        regla.onNodeWithText("Mis cuentas").performTouchInput { swipeRight() }
        regla.onNodeWithText(YearMonth.from(hoy).titulo()).assertIsDisplayed()
    }

    @Test fun `el botón del widget abre un gasto nuevo`() {
        conDatos()
        mostrar(nuevoGasto = true)
        regla.onNodeWithText("Nuevo movimiento").assertIsDisplayed()
        regla.onNodeWithText("Gasto").assertIsSelected()
    }

    @Test fun `escanear una boleta llena el formulario`() {
        conDatos()
        val boleta = """
            FARMACIAS CRUZ VERDE
            BOLETA ELECTRONICA N° 99812
            ${hoy.minusDays(1).let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) }}
            PARACETAMOL 500MG     2.490
            TOTAL               $ 2.490
        """.trimIndent().lines().map { LineaLeida(it) }
        mostrar(lector = { _, _ -> boleta })
        tocarIcono("Agregar movimiento")
        tocar("Escanear boleta")
        tocar("Elegir de la galería")
        regla.onNodeWithText("Leímos total $2.490", substring = true).assertIsDisplayed()
        regla.onNodeWithText("Farmacias Cruz Verde").assertExists()
        regla.onNodeWithText("Salud").assertIsSelected()
        capturar("15-boleta")
        tocar("Guardar")
        val guardado = repo.movimientos.last()
        assertEquals(2_490L, guardado.monto)
        assertEquals(Categoria.SALUD, guardado.categoria)
        assertEquals(hoy.minusDays(1), guardado.fecha)
        assertEquals("Farmacias Cruz Verde", guardado.descripcion)
    }

    @Test fun `una foto ilegible avisa sin tocar el formulario`() {
        conDatos()
        mostrar(lector = { _, _ -> listOf(LineaLeida("~~ ## ~~")) })
        tocarIcono("Agregar movimiento")
        tocar("Escanear boleta")
        tocar("Elegir de la galería")
        regla.onNodeWithText("No pudimos leer la boleta", substring = true).assertIsDisplayed()
    }

    @Test fun `crear un ingreso fijo`() {
        conDatos()
        mostrar()
        tocar("Pagos")
        tocarIcono("Agregar pago")
        tocar("Ingreso")
        regla.onNodeWithText("Nuevo ingreso fijo").assertIsDisplayed()
        escribir("Nombre (por ejemplo, Sueldo)", "Sueldo")
        escribir("Monto que recibes cada mes", "850000")
        capturar("16-ingreso-fijo")
        tocar("Guardar")
        val guardado = repo.compromisos.last()
        assertEquals(Tipo.INGRESO, guardado.tipo)
        assertEquals(Categoria.SUELDO, guardado.categoria)
        assertEquals("banco", guardado.cuentaId)
        assertEquals(hoy.plusMonths(1), guardado.primerPago)
        regla.onNodeWithText("Ingresos fijos").performScrollTo().assertIsDisplayed()
        regla.onNodeWithText("Se anota solo el", substring = true).assertExists()
        capturar("17-pagos-con-ingreso")
    }

    @Test fun `crear una categoria desde el formulario`() {
        conDatos()
        mostrar()
        tocarIcono("Agregar movimiento")
        escribir("Monto", "15000")
        tocar("Nueva")
        escribir("Nombre de la categoría", "Mascotas")
        regla.onNodeWithContentDescription("Ícono mascota").performScrollTo().performClick()
        regla.onNodeWithContentDescription("Color verde").performScrollTo().performClick()
        capturar("18-nueva-categoria")
        regla.onNodeWithText("Crear").performScrollTo().performClick()
        regla.waitForIdle()
        val creada = repo.categorias.single()
        assertEquals("Mascotas", creada.etiqueta)
        assertEquals("mascota", creada.icono)
        assertEquals("verde", creada.color)
        regla.onNodeWithText("Mascotas").assertIsSelected()
        tocar("Guardar")
        assertEquals(creada.clave, repo.movimientos.last().categoria.clave)
        tocar("Registro")
        regla.onAllNodesWithText("Mascotas", substring = true).onFirst().assertExists()
    }

    @Test fun `administrar categorias desde el perfil`() {
        conDatos()
        repo.categorias += Categoria("4f9a8b2c-1d3e-4f5a-9b8c-7d6e5f4a3b2c", "Gimnasio", Tipo.GASTO, "deporte", "azul")
        mostrar()
        tocarIcono("Perfil y ajustes")
        tocar("Categorías")
        regla.onNodeWithText("Gimnasio").assertIsDisplayed()
        capturar("19-categorias")
        tocar("Gimnasio")
        tocar("Eliminar")
        assertTrue(repo.categorias.single().archivada)
        regla.onNodeWithText("Restaurar").performScrollTo().performClick()
        regla.waitForIdle()
        assertFalse(repo.categorias.single().archivada)
    }

    @Test fun `prestar plata y registrar un pago parcial`() {
        conDatos()
        mostrar()
        tocar("Plan")
        tocar("Deudas")
        regla.onNodeWithText("Sin deudas ni préstamos").assertIsDisplayed()
        tocarIcono("Agregar deuda")
        escribir("¿Quién te debe?", "Camila")
        escribir("Monto que te deben", "50000")
        regla.onNodeWithText("El dinero salió de una de mis cuentas").performScrollTo().performClick()
        capturar("22-nueva-deuda")
        tocar("Guardar")
        val deuda = repo.deudas.single()
        assertEquals(TipoDeuda.ME_DEBEN, deuda.tipo)
        assertEquals(50_000L, deuda.monto)
        assertEquals("banco", deuda.cuentaId)

        tocar("Me pagaron")
        regla.onNode(hasSetTextAction() and hasText("Monto del pago")).performTextReplacement("20000")
        regla.onNodeWithText("Después de este pago quedarán $30.000", substring = true).assertIsDisplayed()
        tocar("Registrar pago")
        assertEquals(20_000L, repo.abonosDeuda.single().monto)
        assertEquals("banco", repo.abonosDeuda.single().cuentaId)
        regla.onNodeWithText("de $50.000", substring = true).assertIsDisplayed()
        regla.onAllNodesWithText("$30.000").onFirst().assertIsDisplayed()
        capturar("23-deudas")

        tocar("Inicio")
        regla.onNodeWithText("Te deben").performScrollTo().assertIsDisplayed()
    }

    @Test fun `calendario del mes con el detalle del dia`() {
        conDatos()
        mostrar()
        tocar("Registro")
        tocar("Calendario")
        regla.onNodeWithText("Por venir").assertIsDisplayed() // leyenda
        regla.onNodeWithText("Hoy").assertIsDisplayed()
        capturar("24-calendario")
        regla.onNodeWithText("Concierto").performScrollTo().assertIsDisplayed()
        val primero = YearMonth.from(hoy).atDay(1)
        regla.onNode(hasContentDescription(primero.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-CL"))), substring = true))
            .performScrollTo().performClick()
        regla.waitForIdle()
        regla.onNodeWithText("Martes 1 de diciembre").assertExists()
        regla.onNodeWithText("Agregar movimiento este día").performScrollTo().performClick()
        regla.waitForIdle()
        escribir("Monto", "4500")
        tocar("Guardar")
        assertEquals(primero, repo.movimientos.last().fecha)
    }

    @Test fun `informes ofrece guardar y compartir en pdf`() {
        conDatos()
        mostrar()
        tocar("Informes")
        regla.onNodeWithText("Guardar PDF").assertIsDisplayed()
        regla.onNodeWithText("Compartir").assertIsDisplayed()
        capturar("25-informes-pdf")
    }

    @Test fun `modo oscuro`() {
        conDatos()
        mostrar(oscuro = true)
        capturar("10-oscuro-inicio")
        tocar("Informes")
        capturar("11-oscuro-informes")
    }

    @Test fun `ocultar montos tapa todas las cifras`() {
        conDatos()
        mostrar()
        tocarIcono("Ocultar montos")
        listOf("Inicio", "Registro", "Informes", "Plan", "Pagos").forEach {
            tocar(it)
            regla.onAllNodesWithText("$", substring = true).fetchSemanticsNodes().forEach { nodo ->
                val texto = nodo.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString()
                assertTrue("$it muestra $texto", Regex("\\$\\s?\\d").find(texto) == null)
            }
        }
        tocarIcono("Mostrar montos")
    }

    @Test fun `al tocar un mes del grafico se ven sus cifras`() {
        conDatos()
        mostrar()
        tocar("Informes")
        val anterior = YearMonth.from(hoy).minusMonths(1)
        tocarIcono("${anterior.titulo()}: ingresos $800.000, gastos $410.000")
        regla.onNodeWithText("$410.000").assertIsDisplayed()
    }

    @Test fun `buscar en el registro`() {
        conDatos()
        mostrar()
        tocar("Registro")
        escribir("Buscar en este mes", "concierto")
        regla.waitForIdle()
        regla.onNodeWithText("Concierto").assertIsDisplayed()
        regla.onNodeWithText("Sueldo").assertDoesNotExist()
        tocar("Ingresos")
        regla.onNodeWithText("Sin resultados").assertIsDisplayed()
    }

    @Test fun `agregar un gasto`() {
        mostrar()
        capturar("08-vacio")
        tocarIcono("Agregar movimiento")
        regla.onNodeWithText("Guardar").assertIsNotEnabled()
        escribir("Monto", "012500x")
        tocar("Transporte")
        capturar("09-formulario")
        tocar("Guardar")
        val guardado = repo.movimientos.single()
        assertEquals(12_500, guardado.monto)
        assertEquals(Categoria.TRANSPORTE, guardado.categoria)
        regla.onNodeWithText("Nuevo movimiento").assertDoesNotExist()
        regla.onAllNodesWithText("-$12.500").onLast().assertIsDisplayed()
    }

    @Test fun `si falla se conserva lo escrito y se puede reintentar`() {
        mostrar()
        tocarIcono("Agregar movimiento")
        escribir("Monto", "700")
        repo.falla = IOException()
        tocar("Guardar")
        regla.onNodeWithText("Sin conexión", substring = true).assertIsDisplayed()
        repo.falla = null
        tocar("Guardar")
        assertEquals(700, repo.movimientos.single().monto)
    }

    @Test fun `crear cuentas, transferir y corregir un saldo`() {
        mostrar()
        tocar("Agregar cuentas")
        tocar("Nueva cuenta")
        escribir("Nombre", "Banco")
        escribir("Saldo actual", "100000")
        tocar("Guardar")
        tocar("Nueva cuenta")
        tocar("Tarjeta de crédito")
        escribir("Nombre", "Visa")
        escribir("Deuda actual", "30000")
        tocar("Guardar")
        regla.onNodeWithText("-$30.000").assertExists()

        tocar("Transferir")
        escribir("Monto", "30000")
        regla.onNodeWithText("Guardar").assertIsNotEnabled()
        tocar("Visa")
        tocar("Guardar")
        assertEquals(listOf(70_000L, 0L), saldos())

        tocar("Banco")
        regla.onNode(hasSetTextAction() and hasText("Saldo actual")).performTextClearance()
        escribir("Saldo actual", "0")
        tocar("Guardar")
        assertEquals(listOf(0L, 0L), saldos())
        assertEquals(0, repo.movimientos.size)
    }

    private fun saldos() = runBlocking { repo.cuentas().sortedBy { it.nombre }.map { it.saldo } }

    @Test fun `archivar una cuenta la quita de los formularios`() {
        conDatos()
        mostrar()
        tocar("Administrar")
        tocar("Billetera")
        tocar("Archivar")
        regla.onNodeWithText("Archivadas").assertExists()
        tocarIcono("Cerrar")
        tocarIcono("Agregar movimiento")
        regla.onNodeWithText("Cuenta corriente").assertExists()
        regla.onNodeWithText("Billetera").assertDoesNotExist()
    }

    @Test fun `asignar movimientos antiguos a una cuenta`() {
        repo.cuentas += Cuenta("b", "Banco", TipoCuenta.BANCO, 0, 0)
        repo.movimientos += Movimiento("1", Tipo.INGRESO, 500, Categoria.SUELDO, "", hoy)
        mostrar()
        tocar("Administrar")
        tocar("Asignar a una cuenta")
        tocar("Asignar")
        assertEquals("b", repo.movimientos.single().cuentaId)
        regla.onNodeWithText("Movimientos sin cuenta").assertDoesNotExist()
    }

    @Test fun `borrar pide confirmacion`() {
        conDatos()
        mostrar()
        tocar("Registro")
        tocar("Concierto")
        tocarIcono("Eliminar")
        assertTrue(repo.movimientos.any { it.descripcion == "Concierto" })
        tocar("Sí, eliminar")
        assertTrue(repo.movimientos.none { it.descripcion == "Concierto" })
    }

    @Test fun `crear presupuesto, meta y compra en cuotas`() {
        mostrar()
        tocar("Plan")
        tocarIcono("Agregar presupuesto")
        escribir("Límite mensual", "50000")
        tocar("Guardar")
        assertEquals(50_000, repo.presupuestos.single().limite)
        tocar("Metas")
        tocarIcono("Agregar meta")
        escribir("Nombre", "Viaje")
        escribir("Monto objetivo", "100000")
        tocar("Guardar")
        assertEquals("Viaje", repo.metas.single().nombre)
        tocar("Pagos")
        tocarIcono("Agregar pago")
        escribir("Nombre", "Notebook")
        escribir("Monto de cada mes", "45990")
        regla.onNode(isToggleable()).performScrollTo().performClick()
        regla.onNodeWithText("Guardar").assertIsNotEnabled()
        escribir("Cuotas por pagar", "6")
        tocar("Guardar")
        assertEquals(6, repo.compromisos.single().cuotas)
    }

    @Test fun `marcar un pago como hecho`() {
        conDatos()
        mostrar()
        tocar("Marcar como pagado")
        tocar("Registrar")
        assertEquals(YearMonth.from(hoy.minusDays(2)), repo.movimientos.last().periodo)
        regla.onNodeWithText("Por pagar").assertDoesNotExist()
    }

    @Test fun `pantalla de acceso`() {
        regla.setContent { TemaFinanzas { PantallaAcceso(AccesoEstado(), AccionesAcceso()) } }
        regla.onNodeWithText("Entrar").assertIsNotEnabled()
        capturar("00-acceso")
    }

    @Test fun `el cursor calza con los puntos de miles`() {
        val transformado = PuntosDeMiles.filter(AnnotatedString("1234567"))
        assertEquals("1.234.567", transformado.text.text)
        val mapa = transformado.offsetMapping
        for (i in 0..7) assertEquals(i, mapa.transformedToOriginal(mapa.originalToTransformed(i)))
        assertEquals(9, mapa.originalToTransformed(7))
    }
}
