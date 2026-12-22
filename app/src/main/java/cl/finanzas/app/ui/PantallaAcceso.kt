package cl.finanzas.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.finanzas.app.R

const val LARGO_MINIMO_CLAVE = 8

@Composable
fun PantallaAcceso(
    estado: AccesoEstado,
    alEntrar: (String, String) -> Unit,
    alCrear: (String, String) -> Unit,
) {
    var creando by rememberSaveable { mutableStateOf(false) }
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    val valido = "@" in correo && clave.length >= if (creando) LARGO_MINIMO_CLAVE else 1

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Image(painterResource(R.drawable.ic_logo), contentDescription = null)
                Text(
                    if (creando) "Crea tu cuenta" else "Tus finanzas, claras y en orden",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    if (creando) "Tus datos se guardan en la nube y solo tú puedes verlos."
                    else "Entra para ver tu saldo, presupuestos y pagos.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = correo,
                    onValueChange = { correo = it },
                    label = { Text("Correo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                CampoClave(
                    clave, { clave = it }, "Contraseña",
                    if (creando) "Mínimo $LARGO_MINIMO_CLAVE caracteres" else null,
                )
                estado.error?.let { AvisoError(it) }
                estado.aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Button(
                    onClick = { if (creando) alCrear(correo, clave) else alEntrar(correo, clave) },
                    enabled = valido && !estado.ocupado,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(if (estado.ocupado) "Un momento…" else if (creando) "Crear cuenta" else "Entrar")
                }
                TextButton(onClick = { creando = !creando }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (creando) "Ya tengo cuenta" else "Crear una cuenta")
                }
            }
        }
    }
}

@Composable
fun CampoClave(
    valor: String, alCambiar: (String) -> Unit, etiqueta: String, ayuda: String? = null, error: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        supportingText = ayuda?.let { { Text(it) } },
        isError = error,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña",
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun PantallaCargando() {
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
}

@Composable
fun PantallaSinConexion(alSalir: () -> Unit) = Mensaje(
    "No pudimos conectar con tu cuenta",
    "Revisa tu internet. La app lo vuelve a intentar sola.",
) { TextButton(onClick = alSalir) { Text("Cerrar sesión") } }

@Composable
fun PantallaSinConfigurar() = Mensaje(
    "Falta conectar la app con Supabase",
    "Agrega SUPABASE_URL y SUPABASE_PUBLISHABLE_KEY en local.properties y vuelve a compilar. " +
        "Los pasos están en el README.",
)

@Composable
private fun Mensaje(titulo: String, detalle: String, extra: @Composable () -> Unit = {}) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(detalle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            extra()
        }
    }
}
