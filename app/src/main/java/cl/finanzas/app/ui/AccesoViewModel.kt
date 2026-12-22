package cl.finanzas.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.finanzas.app.data.mensajeDeError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccesoEstado(val ocupado: Boolean = false, val error: String? = null, val aviso: String? = null)

class AccesoViewModel(private val supabase: SupabaseClient) : ViewModel() {

    val sesion = supabase.auth.sessionStatus

    private val _estado = MutableStateFlow(AccesoEstado())
    val estado = _estado.asStateFlow()

    fun entrar(correo: String, clave: String) = ejecutar {
        supabase.auth.signInWith(Email) {
            email = correo.trim()
            password = clave
        }
        null
    }

    fun crearCuenta(correo: String, clave: String) = ejecutar {
        supabase.auth.signUpWith(Email) {
            email = correo.trim()
            password = clave
        }
        // Si el proyecto exige confirmar el correo, todavía no hay sesión.
        if (supabase.auth.currentSessionOrNull() == null) {
            "Te enviamos un correo. Abre el enlace para confirmar tu cuenta y luego entra aquí."
        } else null
    }

    fun salir() {
        viewModelScope.launch {
            try {
                supabase.auth.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                supabase.auth.clearSession() // sin internet, al menos cierra la sesión en este teléfono
            }
        }
    }

    /** Se llama al abrir el formulario de cambio de clave, para no mostrar un aviso anterior. */
    fun limpiar() {
        if (!_estado.value.ocupado) _estado.value = AccesoEstado()
    }

    fun cambiarClave(nueva: String) = ejecutar {
        supabase.auth.updateUser { password = nueva }
        "Contraseña actualizada"
    }

    private fun ejecutar(accion: suspend () -> String?) {
        if (_estado.value.ocupado) return
        _estado.value = AccesoEstado(ocupado = true)
        viewModelScope.launch {
            try {
                val aviso = accion()
                _estado.value = AccesoEstado(aviso = aviso)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { AccesoEstado(error = mensajeDeError(e)) }
            }
        }
    }
}
