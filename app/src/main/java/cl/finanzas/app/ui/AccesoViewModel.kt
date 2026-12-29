package cl.finanzas.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.finanzas.app.data.mensajeDeError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Supabase no deja pedir otro correo antes de este tiempo. */
const val ESPERA_REENVIO_MS = 60_000L

enum class Paso {
    ENTRAR,
    CREAR,

    /** Escribir el código que llegó al correo para confirmar la cuenta nueva. */
    VERIFICAR,

    /** Pedir el código para cambiar la contraseña olvidada. */
    RECUPERAR,

    /** Escribir ese código y la contraseña nueva. */
    NUEVA_CLAVE,
}

data class AccesoEstado(
    val ocupado: Boolean = false,
    val error: String? = null,
    val aviso: String? = null,
    val paso: Paso = Paso.ENTRAR,
    val correo: String = "",
    /** Momento (System.currentTimeMillis) desde el que se puede pedir otro código. */
    val reenviarDesde: Long = 0,
)

/** true mientras se cambia una contraseña olvidada: la pantalla de acceso se mantiene aunque ya exista sesión. */
val AccesoEstado.cambiandoClave get() = paso == Paso.NUEVA_CLAVE

class AccesoViewModel(
    private val supabase: SupabaseClient,
    private val ahora: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    val sesion = supabase.auth.sessionStatus

    private val _estado = MutableStateFlow(AccesoEstado())
    val estado = _estado.asStateFlow()

    fun irA(paso: Paso) {
        if (!_estado.value.ocupado) _estado.update { it.copy(paso = paso, error = null, aviso = null) }
    }

    fun entrar(correo: String, clave: String) = ejecutar {
        try {
            supabase.auth.signInWith(Email) {
                email = correo.trim()
                password = clave
            }
            it
        } catch (e: AuthRestException) {
            if (e.errorCode != AuthErrorCode.EmailNotConfirmed) throw e
            // La cuenta existe pero nunca se confirmó: se manda un código nuevo y se pide ahí mismo.
            enviarCodigo(it.copy(correo = correo.trim()), Paso.VERIFICAR)
                .copy(aviso = "Tu correo aún no está confirmado. Te enviamos un código nuevo.")
        }
    }

    fun crearCuenta(correo: String, clave: String) = ejecutar {
        val usuario = supabase.auth.signUpWith(Email) {
            email = correo.trim()
            password = clave
        }
        when {
            supabase.auth.currentSessionOrNull() != null -> it // el proyecto no pide confirmar el correo
            // Con un correo ya registrado Supabase responde igual que siempre, pero sin identidades ni correo.
            usuario?.identities?.isEmpty() == true -> it.copy(
                error = "Ya existe una cuenta con ese correo. Entra con tu contraseña o recupérala.",
            )
            else -> it.copy(paso = Paso.VERIFICAR, correo = correo.trim(), reenviarDesde = ahora() + ESPERA_REENVIO_MS)
        }
    }

    /** Confirma la cuenta nueva con el código del correo. Si es correcto, Supabase abre la sesión. */
    fun verificar(codigo: String) = ejecutar {
        supabase.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = it.correo, token = codigo.trim())
        it.copy(paso = Paso.ENTRAR)
    }

    fun reenviar() = ejecutar {
        val paso = it.paso
        enviarCodigo(it, paso).copy(aviso = "Te enviamos un código nuevo.")
    }

    fun pedirRecuperacion(correo: String) = ejecutar {
        enviarCodigo(it.copy(correo = correo.trim()), Paso.NUEVA_CLAVE)
    }

    /**
     * Valida el código de recuperación y guarda la contraseña nueva. Validar el código abre la sesión, así que
     * mientras dura este paso la app sigue mostrando la pantalla de acceso (ver [cambiandoClave]).
     */
    fun restablecer(codigo: String, nueva: String) = ejecutar {
        // Si un intento anterior validó el código pero falló al guardar, el código ya no sirve: basta la sesión.
        if (supabase.auth.currentSessionOrNull() == null) {
            supabase.auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = it.correo, token = codigo.trim())
        }
        supabase.auth.updateUser { password = nueva }
        AccesoEstado()
    }

    private suspend fun enviarCodigo(estado: AccesoEstado, paso: Paso): AccesoEstado {
        if (paso == Paso.VERIFICAR) supabase.auth.resendEmail(OtpType.Email.SIGNUP, estado.correo)
        else supabase.auth.resetPasswordForEmail(estado.correo)
        return estado.copy(paso = paso, reenviarDesde = ahora() + ESPERA_REENVIO_MS)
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
        it.copy(aviso = "Contraseña actualizada")
    }

    /** Ejecuta [accion] con el estado sin avisos ni errores previos; lo que devuelve pasa a ser el estado. */
    private fun ejecutar(accion: suspend (AccesoEstado) -> AccesoEstado) {
        if (_estado.value.ocupado) return
        val limpio = _estado.value.copy(error = null, aviso = null)
        _estado.value = limpio.copy(ocupado = true)
        viewModelScope.launch {
            try {
                _estado.value = accion(limpio)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.value = limpio.copy(error = mensajeDeError(e))
            }
        }
    }
}
