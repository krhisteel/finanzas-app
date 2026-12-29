package cl.finanzas.app.ui

import androidx.compose.material.icons.outlined.Category
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cl.finanzas.app.data.Apariencia
import cl.finanzas.app.data.Preferencias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** Lo que la pantalla principal necesita saber de la cuenta y de este teléfono. */
class Perfil(
    val correo: String?,
    val preferencias: Preferencias,
    val acceso: AccesoEstado = AccesoEstado(),
    val cambiarClave: (String) -> Unit = {},
    val limpiarAviso: () -> Unit = {},
    val salir: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPerfil(
    perfil: Perfil,
    acciones: Acciones,
    avisos: SnackbarHostState,
    alCambiarClave: () -> Unit,
    alCerrar: () -> Unit,
    alVerCategorias: () -> Unit = {},
) {
    val contexto = LocalContext.current
    val preferencias = perfil.preferencias
    var faltaSeguridad by remember { mutableStateOf(false) }

    val crearArchivo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) acciones.exportar { csv ->
            withContext(Dispatchers.IO) {
                val salida = contexto.contentResolver.openOutputStream(uri) ?: throw IOException()
                salida.use { it.write(csv.toByteArray()) }
            }
        }
    }

    PantallaSecundaria("Perfil y ajustes", alCerrar, avisos = { SnackbarHost(avisos) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icono(Icons.Outlined.AccountCircle)
            Column {
                Text("Sesión iniciada", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(perfil.correo ?: "Tu cuenta", style = MaterialTheme.typography.titleMedium)
            }
        }

        Grupo("Privacidad") {
            Interruptor(
                Icons.Outlined.VisibilityOff, "Ocultar montos", "Tapa las cifras en las pantallas",
                preferencias.ocultarMontos,
            ) { preferencias.ocultarMontos = it }
            Interruptor(
                Icons.Outlined.Lock, "Bloquear la app", "Pide la huella o el PIN del teléfono al abrirla",
                preferencias.bloqueo,
            ) {
                val seguro = contexto.tieneBloqueo()
                faltaSeguridad = it && !seguro
                preferencias.bloqueo = it && seguro
            }
            if (faltaSeguridad) AvisoError("Primero configura un PIN, patrón o huella en los ajustes del teléfono.")
        }

        Grupo("Apariencia") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Apariencia.entries.forEachIndexed { i, opcion ->
                    SegmentedButton(
                        selected = preferencias.apariencia == opcion,
                        onClick = { preferencias.apariencia = opcion },
                        shape = SegmentedButtonDefaults.itemShape(i, Apariencia.entries.size),
                    ) { Text(opcion.etiqueta) }
                }
            }
        }

        Grupo("Organización") {
            Opcion(Icons.Outlined.Category, "Categorías", "Crea las tuyas con ícono y color", alVerCategorias)
        }

        Grupo("Datos y acceso") {
            Opcion(Icons.Outlined.FileDownload, "Exportar movimientos", "Planilla CSV para Excel o Google Sheets") {
                crearArchivo.launch("finanzas-${LocalDate.now()}.csv")
            }
            Opcion(Icons.Outlined.Password, "Cambiar contraseña", null, alCambiarClave)
            Opcion(Icons.AutoMirrored.Outlined.Logout, "Cerrar sesión", null) {
                alCerrar() // para no volver a esta pantalla al entrar de nuevo
                perfil.salir()
            }
        }
    }
}

fun Context.tieneBloqueo() = getSystemService(KeyguardManager::class.java).isDeviceSecure

@Composable
fun PantallaCambiarClave(perfil: Perfil, alCerrar: () -> Unit) {
    var nueva by remember { mutableStateOf("") }
    var repetida by remember { mutableStateOf("") }
    val estado = perfil.acceso
    val distintas = repetida.isNotEmpty() && nueva != repetida
    PantallaSecundaria(
        "Cambiar contraseña", alCerrar,
        pie = {
            estado.error?.let { AvisoError(it) }
            estado.aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Button(
                onClick = { perfil.cambiarClave(nueva) },
                enabled = nueva.length >= LARGO_MINIMO_CLAVE && nueva == repetida && !estado.ocupado,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (estado.ocupado) "Guardando…" else "Guardar") }
        },
    ) {
        CampoClave(nueva, { nueva = it }, "Contraseña nueva", "Mínimo $LARGO_MINIMO_CLAVE caracteres")
        CampoClave(repetida, { repetida = it }, "Repite la contraseña", if (distintas) "No coinciden" else null, distintas)
    }
}

@Composable
private fun Grupo(titulo: String, contenido: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Tarjeta { contenido() }
    }
}

@Composable
private fun Opcion(icono: ImageVector, titulo: String, detalle: String?, alTocar: () -> Unit) =
    Ajuste(icono, titulo, detalle, Modifier.clickable(onClick = alTocar))

@Composable
private fun Interruptor(
    icono: ImageVector, titulo: String, detalle: String, activo: Boolean, alCambiar: (Boolean) -> Unit,
) = Ajuste(icono, titulo, detalle, Modifier.toggleable(activo, role = Role.Switch, onValueChange = alCambiar)) {
    Switch(checked = activo, onCheckedChange = null)
}

@Composable
private fun Ajuste(
    icono: ImageVector, titulo: String, detalle: String?, modifier: Modifier, final: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icono(icono)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            if (detalle != null) {
                Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        final()
    }
}
