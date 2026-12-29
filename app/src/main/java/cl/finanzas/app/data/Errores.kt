package cl.finanzas.app.data

import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

fun mensajeDeError(error: Throwable): String = when (error) {
    is AuthRestException -> when (error.errorCode) {
        AuthErrorCode.InvalidCredentials -> "Correo o contraseña incorrectos."
        AuthErrorCode.EmailNotConfirmed -> "Primero confirma tu correo con el código que te enviamos."
        AuthErrorCode.OtpExpired -> "El código no es correcto o ya venció. Revísalo o pide uno nuevo."
        AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists -> "Ya existe una cuenta con ese correo."
        AuthErrorCode.WeakPassword -> "La contraseña es muy débil. Usa una más larga."
        AuthErrorCode.SamePassword -> "La contraseña nueva debe ser distinta de la actual."
        AuthErrorCode.ReauthenticationNeeded ->
            "Por seguridad, cierra sesión, vuelve a entrar y repite el cambio."
        AuthErrorCode.OverEmailSendRateLimit, AuthErrorCode.OverRequestRateLimit ->
            "Demasiados intentos. Espera unos minutos."
        else -> "No se pudo completar el acceso. Revisa los datos e inténtalo de nuevo."
    }
    is PostgrestRestException -> when (error.code) {
        "23505" -> "Ese pago ya estaba registrado."
        "23503" -> "Esta cuenta tiene movimientos, transferencias o deudas. Archívala en vez de eliminarla."
        "23514" -> "El monto o los datos no son válidos."
        else -> "El servidor rechazó la operación. Inténtalo de nuevo."
    }
    is RestException -> "El servidor respondió con un error. Inténtalo de nuevo."
    is HttpRequestException, is HttpRequestTimeoutException, is IOException ->
        "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    else -> "Ocurrió un error inesperado. Inténtalo de nuevo."
}
