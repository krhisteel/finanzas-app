package cl.finanzas.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Apariencia(val etiqueta: String) { SISTEMA("Sistema"), CLARA("Claro"), OSCURA("Oscuro") }

/** Ajustes propios de este teléfono. Son estado de Compose: al cambiarlos se redibuja la pantalla. */
class Preferencias(contexto: Context) {
    private val archivo = contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    private var _ocultarMontos by mutableStateOf(archivo.getBoolean(OCULTAR, false))
    var ocultarMontos: Boolean
        get() = _ocultarMontos
        set(valor) {
            _ocultarMontos = valor
            archivo.edit().putBoolean(OCULTAR, valor).apply()
        }

    private var _bloqueo by mutableStateOf(archivo.getBoolean(BLOQUEO, false))
    var bloqueo: Boolean
        get() = _bloqueo
        set(valor) {
            _bloqueo = valor
            archivo.edit().putBoolean(BLOQUEO, valor).apply()
        }

    private var _apariencia by mutableStateOf(
        Apariencia.entries.find { it.name == archivo.getString(APARIENCIA, null) } ?: Apariencia.SISTEMA
    )
    var apariencia: Apariencia
        get() = _apariencia
        set(valor) {
            _apariencia = valor
            archivo.edit().putString(APARIENCIA, valor.name).apply()
        }

    private companion object {
        const val OCULTAR = "ocultar_montos"
        const val BLOQUEO = "bloqueo"
        const val APARIENCIA = "apariencia"
    }
}
