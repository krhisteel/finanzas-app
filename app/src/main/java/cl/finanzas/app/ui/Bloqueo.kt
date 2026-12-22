package cl.finanzas.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel

/** Vive en memoria: si Android cierra la app, al volver siempre parte bloqueada. */
class BloqueoViewModel(private val reloj: () -> Long = SystemClock::elapsedRealtime) : ViewModel() {
    var desbloqueada by mutableStateOf(false)
        private set
    private var salida: Long? = null

    fun desbloquear() {
        desbloqueada = true
    }

    fun alSalir() {
        salida = reloj()
    }

    fun alVolver() {
        val desde = salida ?: return
        if (reloj() - desde > MARGEN_MS) desbloqueada = false
        salida = null
    }

    companion object {
        /** Permite cambiar un momento de app sin volver a pedir la huella. */
        const val MARGEN_MS = 30_000L
    }
}

@Composable
fun PantallaBloqueo(alDesbloquear: () -> Unit, alCerrarSesion: () -> Unit) {
    val contexto = LocalContext.current
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) alDesbloquear()
    }
    // Usa la pantalla del propio sistema, que acepta huella, rostro, PIN o patrón.
    @Suppress("DEPRECATION")
    val solicitar = {
        contexto.getSystemService(KeyguardManager::class.java)
            .createConfirmDeviceCredentialIntent("Mis Finanzas", "Confirma que eres tú")
            ?.let(pedir::launch)
        Unit
    }
    LaunchedEffect(Unit) { solicitar() }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icono(Icons.Outlined.Lock)
            Text("App bloqueada", style = MaterialTheme.typography.titleLarge)
            if (contexto.tieneBloqueo()) {
                Button(onClick = solicitar) { Text("Desbloquear") }
            } else {
                Text(
                    "Este teléfono ya no tiene PIN ni huella. Configura uno, o cierra sesión y vuelve a entrar.",
                    textAlign = TextAlign.Center,
                )
            }
            TextButton(onClick = alCerrarSesion) { Text("Cerrar sesión") }
        }
    }
}
