package cl.finanzas.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.widget.EstadoWidget
import cl.finanzas.app.widget.WidgetSaldo
import cl.finanzas.app.widget.datosWidget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class WidgetTest {
    private val contexto = RuntimeEnvironment.getApplication() as Context
    private val hoy = LocalDate.of(2026, 12, 29)
    private val datos = EstadoWidget.Datos(YearMonth.of(2026, 12), 850_000, 148_500, LocalDateTime.of(2026, 12, 29, 9, 5))

    private fun dibujar(estado: EstadoWidget, ocultar: Boolean = false, nombre: String? = null): View {
        val padre = FrameLayout(contexto)
        val vista = WidgetSaldo.vistas(contexto, estado, ocultar, hoy).apply(contexto, padre)
        val ancho = (300 * contexto.resources.displayMetrics.density).toInt()
        val alto = (150 * contexto.resources.displayMetrics.density).toInt()
        vista.measure(MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(alto, MeasureSpec.EXACTLY))
        vista.layout(0, 0, ancho, alto)
        val carpeta = System.getenv("CAPTURAS")
        if (nombre != null && carpeta != null) {
            val imagen = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
            vista.draw(Canvas(imagen))
            File(carpeta, "$nombre.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return vista
    }

    private fun View.texto(id: Int) = findViewById<TextView>(id).text.toString()
    private fun View.visible(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    @Test fun `muestra el saldo del mes`() {
        val vista = dibujar(datos, nombre = "20-widget")
        assertEquals("Saldo de diciembre", vista.texto(R.id.widget_titulo))
        assertEquals("$701.500", vista.texto(R.id.widget_saldo))
        assertEquals("$850.000", vista.texto(R.id.widget_ingresos))
        assertEquals("$148.500", vista.texto(R.id.widget_gastos))
        assert(vista.visible(R.id.widget_gasto))
    }

    @Test fun `respeta los montos ocultos`() {
        val vista = dibujar(datos, ocultar = true)
        assertEquals("$ ••••", vista.texto(R.id.widget_saldo))
        assertEquals("$ ••••", vista.texto(R.id.widget_gastos))
    }

    @Test fun `sin sesión invita a entrar y no muestra montos`() {
        val vista = dibujar(EstadoWidget.SinSesion, nombre = "21-widget-sin-sesion")
        assertEquals("Toca para entrar", vista.texto(R.id.widget_saldo))
        assert(!vista.visible(R.id.widget_cifras))
        assert(!vista.visible(R.id.widget_gasto))
    }

    @Test fun `no presenta el mes pasado como actual`() {
        val vista = dibujar(datos.copy(mes = YearMonth.of(2026, 11)))
        assertEquals("Actualizando…", vista.texto(R.id.widget_saldo))
        assert(!vista.visible(R.id.widget_cifras))
    }

    @Test fun `suma solo los movimientos del mes en curso`() = runTest {
        val repo = RepositorioFalso()
        repo.movimientos += Movimiento("1", Tipo.INGRESO, 500_000, Categoria.SUELDO, "", hoy)
        repo.movimientos += Movimiento("2", Tipo.GASTO, 20_000, Categoria.OCIO, "", hoy.withDayOfMonth(1))
        repo.movimientos += Movimiento("3", Tipo.GASTO, 99_000, Categoria.OCIO, "", hoy.minusMonths(1))
        val estado = datosWidget(repo, hoy.atTime(10, 0))
        assertEquals(500_000, estado.ingresos)
        assertEquals(20_000, estado.gastos)
        assertEquals(YearMonth.of(2026, 12), estado.mes)
    }

    @Test fun `lo guardado se recupera y se borra al cerrar sesión`() {
        WidgetSaldo.guardar(contexto, datos)
        assertEquals(datos, WidgetSaldo.leer(contexto))
        WidgetSaldo.cerrarSesion(contexto)
        assertEquals(EstadoWidget.SinSesion, WidgetSaldo.leer(contexto))
    }
}
