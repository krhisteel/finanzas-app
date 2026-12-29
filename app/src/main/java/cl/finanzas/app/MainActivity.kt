package cl.finanzas.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.finanzas.app.recordatorios.RecordatorioWorker
import cl.finanzas.app.ui.AccesoViewModel
import cl.finanzas.app.ui.BloqueoViewModel
import cl.finanzas.app.ui.FinanzasViewModel
import cl.finanzas.app.ui.PantallaBloqueo
import cl.finanzas.app.ui.Perfil
import cl.finanzas.app.ui.esOscuro
import cl.finanzas.app.ui.PantallaAcceso
import cl.finanzas.app.ui.acciones
import cl.finanzas.app.ui.cambiandoClave
import cl.finanzas.app.ui.PantallaCargando
import cl.finanzas.app.ui.PantallaPrincipal
import cl.finanzas.app.ui.PantallaSinConfigurar
import cl.finanzas.app.ui.PantallaSinConexion
import cl.finanzas.app.ui.TemaFinanzas
import cl.finanzas.app.widget.WidgetSaldo
import io.github.jan.supabase.auth.status.SessionStatus

class MainActivity : ComponentActivity() {
    private val bloqueo by viewModels<BloqueoViewModel>()

    /** Lo que pidió el widget ("+ Gasto"), hasta que la pantalla principal lo atiende. */
    private var pedido by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pedido = intent.getStringExtra(WidgetSaldo.ACCION)
    }

    override fun onStart() {
        super.onStart()
        bloqueo.alVolver()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            bloqueo.alSalir()
            // Al salir de la app, el widget queda con lo último que se anotó.
            if ((application as FinanzasApp).configurada) WidgetSaldo.actualizar(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FinanzasApp
        if (savedInstanceState == null) pedido = intent.getStringExtra(WidgetSaldo.ACCION)
        setContent {
            val oscuro = esOscuro(app.preferencias.apariencia)
            val protegida = app.preferencias.bloqueo
            LaunchedEffect(oscuro) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !oscuro
                    isAppearanceLightNavigationBars = !oscuro
                }
            }
            // Con el bloqueo activo tampoco se ve el contenido en la lista de apps recientes.
            LaunchedEffect(protegida) {
                if (protegida) window.addFlags(FLAG_SECURE) else window.clearFlags(FLAG_SECURE)
            }
            TemaFinanzas(oscuro) {
                if (app.configurada) Raiz(app, bloqueo, pedido) { pedido = null } else PantallaSinConfigurar()
            }
        }
    }
}

@Composable
private fun Raiz(app: FinanzasApp, bloqueo: BloqueoViewModel, pedido: String?, atendido: () -> Unit) {
    val acceso = viewModel { AccesoViewModel(app.supabase) }
    val sesion by acceso.sesion.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val guardado = rememberSaveableStateHolder()
    val estadoAcceso by acceso.estado.collectAsStateWithLifecycle()

    when (val actual = sesion) {
        SessionStatus.Initializing -> PantallaCargando()

        is SessionStatus.RefreshFailure -> PantallaSinConexion(alSalir = acceso::salir)

        is SessionStatus.NotAuthenticated -> {
            LaunchedEffect(Unit) {
                RecordatorioWorker.cancelar(contexto)
                WidgetSaldo.cerrarSesion(contexto)
            }
            PantallaAcceso(estadoAcceso, acceso.acciones())
        }

        // Validar el código de recuperación abre la sesión antes de guardar la contraseña nueva.
        is SessionStatus.Authenticated if estadoAcceso.cambiandoClave -> PantallaAcceso(estadoAcceso, acceso.acciones())

        is SessionStatus.Authenticated -> {
            val usuario = actual.session.user
            // La clave por usuario evita que una cuenta vea los datos en memoria de otra.
            val finanzas = viewModel(key = usuario?.id ?: "sesion") { FinanzasViewModel(app.repositorio) }
            val estado by finanzas.estado.collectAsStateWithLifecycle()

            val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                RecordatorioWorker.programar(contexto)
                WidgetSaldo.actualizar(contexto)
                if (Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Al volver a la app se actualizan los datos y la fecha de hoy.
            LifecycleResumeEffect(finanzas) {
                finanzas.recargar()
                onPauseOrDispose {}
            }
            if (app.preferencias.bloqueo && !bloqueo.desbloqueada) {
                PantallaBloqueo(alDesbloquear = bloqueo::desbloquear) {
                    app.preferencias.bloqueo = false
                    acceso.salir()
                }
            } else {
                // Conserva lo que se estaba escribiendo si la app se bloquea entremedio.
                guardado.SaveableStateProvider(usuario?.id ?: "sesion") {
                    PantallaPrincipal(
                        estado, finanzas,
                        Perfil(
                            correo = usuario?.email,
                            preferencias = app.preferencias,
                            acceso = estadoAcceso,
                            cambiarClave = acceso::cambiarClave,
                            limpiarAviso = acceso::limpiar,
                            salir = acceso::salir,
                        ),
                        nuevoGasto = pedido == WidgetSaldo.NUEVO_GASTO,
                        alAbrirPedido = atendido,
                    )
                }
            }
        }
    }
}
