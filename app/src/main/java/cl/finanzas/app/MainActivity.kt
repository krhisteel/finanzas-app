package cl.finanzas.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.finanzas.app.recordatorios.RecordatorioWorker
import cl.finanzas.app.ui.AccesoViewModel
import cl.finanzas.app.ui.FinanzasViewModel
import cl.finanzas.app.ui.PantallaAcceso
import cl.finanzas.app.ui.PantallaCargando
import cl.finanzas.app.ui.PantallaPrincipal
import cl.finanzas.app.ui.PantallaSinConfigurar
import cl.finanzas.app.ui.PantallaSinConexion
import cl.finanzas.app.ui.TemaFinanzas
import io.github.jan.supabase.auth.status.SessionStatus

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FinanzasApp
        setContent {
            TemaFinanzas {
                if (app.configurada) Raiz(app) else PantallaSinConfigurar()
            }
        }
    }
}

@Composable
private fun Raiz(app: FinanzasApp) {
    val acceso = viewModel { AccesoViewModel(app.supabase) }
    val sesion by acceso.sesion.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    when (val actual = sesion) {
        SessionStatus.Initializing -> PantallaCargando()

        is SessionStatus.RefreshFailure -> PantallaSinConexion(alSalir = acceso::salir)

        is SessionStatus.NotAuthenticated -> {
            LaunchedEffect(Unit) { RecordatorioWorker.cancelar(contexto) }
            val estado by acceso.estado.collectAsStateWithLifecycle()
            PantallaAcceso(estado, acceso::entrar, acceso::crearCuenta)
        }

        is SessionStatus.Authenticated -> {
            val usuario = actual.session.user
            // La clave por usuario evita que una cuenta vea los datos en memoria de otra.
            val finanzas = viewModel(key = usuario?.id ?: "sesion") { FinanzasViewModel(app.repositorio) }
            val estado by finanzas.estado.collectAsStateWithLifecycle()

            val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                RecordatorioWorker.programar(contexto)
                if (Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Al volver a la app se actualizan los datos y la fecha de hoy.
            LifecycleResumeEffect(finanzas) {
                finanzas.recargar()
                onPauseOrDispose {}
            }
            PantallaPrincipal(estado, finanzas, correo = usuario?.email, alSalir = acceso::salir)
        }
    }
}
