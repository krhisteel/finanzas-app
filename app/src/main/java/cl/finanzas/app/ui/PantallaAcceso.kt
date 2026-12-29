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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.sp
import cl.finanzas.app.R
import kotlinx.coroutines.delay

const val LARGO_MINIMO_CLAVE = 8
const val LARGO_CODIGO = 6

/** Lo que la pantalla de acceso le pide al [AccesoViewModel]. Por defecto no hace nada, para las pruebas. */
class AccionesAcceso(
    val entrar: (correo: String, clave: String) -> Unit = { _, _ -> },
    val crearCuenta: (correo: String, clave: String) -> Unit = { _, _ -> },
    val verificar: (codigo: String) -> Unit = {},
    val reenviar: () -> Unit = {},
    val pedirRecuperacion: (correo: String) -> Unit = {},
    val restablecer: (codigo: String, clave: String) -> Unit = { _, _ -> },
    val irA: (Paso) -> Unit = {},
)

fun AccesoViewModel.acciones() = AccionesAcceso(
    ::entrar, ::crearCuenta, ::verificar, ::reenviar, ::pedirRecuperacion, ::restablecer, ::irA,
)

@Composable
fun PantallaAcceso(estado: AccesoEstado, acciones: AccionesAcceso) {
    // El correo se comparte entre pasos: el que se escribió para entrar sirve para recuperar la clave.
    var correo by rememberSaveable { mutableStateOf(estado.correo) }
    LaunchedEffect(estado.correo) { if (estado.correo.isNotEmpty()) correo = estado.correo }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Image(painterResource(R.drawable.ic_logo), contentDescription = null)
                when (estado.paso) {
                    Paso.ENTRAR, Paso.CREAR -> FormularioCuenta(estado, correo, { correo = it }, acciones)
                    Paso.VERIFICAR -> FormularioCodigo(
                        estado, "Revisa tu correo",
                        "Escribe el código de $LARGO_CODIGO dígitos que enviamos a ${estado.correo} para activar tu cuenta.",
                        conClave = false, boton = "Verificar y entrar",
                        alEnviar = { codigo, _ -> acciones.verificar(codigo) },
                        acciones = acciones, volverA = Paso.CREAR, volverTexto = "Usar otro correo",
                    )
                    Paso.RECUPERAR -> FormularioRecuperar(estado, correo, { correo = it }, acciones)
                    Paso.NUEVA_CLAVE -> FormularioCodigo(
                        estado, "Crea una contraseña nueva",
                        "Si ${estado.correo} tiene una cuenta, te llegó un código de $LARGO_CODIGO dígitos. " +
                            "Escríbelo junto a tu nueva contraseña.",
                        conClave = true, boton = "Guardar y entrar",
                        alEnviar = acciones.restablecer,
                        acciones = acciones, volverA = Paso.ENTRAR, volverTexto = "Volver a entrar",
                    )
                }
            }
        }
    }
}

@Composable
private fun Encabezado(titulo: String, detalle: String) {
    Text(titulo, style = MaterialTheme.typography.headlineLarge)
    Text(detalle, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Mensajes(estado: AccesoEstado) {
    estado.error?.let { AvisoError(it) }
    estado.aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun BotonPrincipal(texto: String, habilitado: Boolean, ocupado: Boolean, alTocar: () -> Unit) {
    Button(
        onClick = alTocar,
        enabled = habilitado && !ocupado,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(if (ocupado) "Un momento…" else texto) }
}

@Composable
private fun CampoCorreo(correo: String, alCambiar: (String) -> Unit) = OutlinedTextField(
    value = correo,
    onValueChange = alCambiar,
    label = { Text("Correo") },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun FormularioCuenta(
    estado: AccesoEstado, correo: String, alCambiarCorreo: (String) -> Unit, acciones: AccionesAcceso,
) {
    val creando = estado.paso == Paso.CREAR
    var clave by remember { mutableStateOf("") }
    val valido = "@" in correo && clave.length >= if (creando) LARGO_MINIMO_CLAVE else 1

    Encabezado(
        if (creando) "Crea tu cuenta" else "Tus finanzas, claras y en orden",
        if (creando) "Tus datos se guardan en la nube y solo tú puedes verlos."
        else "Entra para ver tu saldo, presupuestos y pagos.",
    )
    CampoCorreo(correo, alCambiarCorreo)
    CampoClave(clave, { clave = it }, "Contraseña", if (creando) "Mínimo $LARGO_MINIMO_CLAVE caracteres" else null)
    if (!creando) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = { acciones.irA(Paso.RECUPERAR) }) { Text("¿Olvidaste tu contraseña?") }
        }
    }
    Mensajes(estado)
    BotonPrincipal(if (creando) "Crear cuenta" else "Entrar", valido, estado.ocupado) {
        if (creando) acciones.crearCuenta(correo, clave) else acciones.entrar(correo, clave)
    }
    TextButton(onClick = { acciones.irA(if (creando) Paso.ENTRAR else Paso.CREAR) }, Modifier.fillMaxWidth()) {
        Text(if (creando) "Ya tengo cuenta" else "Crear una cuenta")
    }
}

@Composable
private fun FormularioRecuperar(
    estado: AccesoEstado, correo: String, alCambiarCorreo: (String) -> Unit, acciones: AccionesAcceso,
) {
    Encabezado(
        "Recupera tu contraseña",
        "Te enviaremos un código de $LARGO_CODIGO dígitos a tu correo para que crees una contraseña nueva.",
    )
    CampoCorreo(correo, alCambiarCorreo)
    Mensajes(estado)
    BotonPrincipal("Enviar código", "@" in correo, estado.ocupado) { acciones.pedirRecuperacion(correo) }
    TextButton(onClick = { acciones.irA(Paso.ENTRAR) }, Modifier.fillMaxWidth()) { Text("Volver a entrar") }
}

@Composable
private fun FormularioCodigo(
    estado: AccesoEstado,
    titulo: String,
    detalle: String,
    conClave: Boolean,
    boton: String,
    alEnviar: (codigo: String, clave: String) -> Unit,
    acciones: AccionesAcceso,
    volverA: Paso,
    volverTexto: String,
) {
    var codigo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    val valido = codigo.length == LARGO_CODIGO && (!conClave || clave.length >= LARGO_MINIMO_CLAVE)

    Encabezado(titulo, detalle)
    OutlinedTextField(
        value = codigo,
        onValueChange = { nuevo -> codigo = nuevo.filter(Char::isDigit).take(LARGO_CODIGO) },
        label = { Text("Código") },
        placeholder = { Text("0".repeat(LARGO_CODIGO)) },
        supportingText = { Text("Si no lo ves, revisa la carpeta de spam.") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 8.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
    if (conClave) CampoClave(clave, { clave = it }, "Contraseña nueva", "Mínimo $LARGO_MINIMO_CLAVE caracteres")
    Mensajes(estado)
    BotonPrincipal(boton, valido, estado.ocupado) { alEnviar(codigo, clave) }
    BotonReenviar(estado, acciones.reenviar)
    TextButton(onClick = { acciones.irA(volverA) }, Modifier.fillMaxWidth()) { Text(volverTexto) }
}

@Composable
private fun BotonReenviar(estado: AccesoEstado, alTocar: () -> Unit) {
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val faltan = ((estado.reenviarDesde - ahora + 999) / 1000).coerceAtLeast(0)
    LaunchedEffect(estado.reenviarDesde, faltan > 0) {
        while (System.currentTimeMillis() < estado.reenviarDesde) {
            delay(1_000)
            ahora = System.currentTimeMillis()
        }
        ahora = System.currentTimeMillis()
    }
    OutlinedButton(
        onClick = alTocar,
        enabled = faltan == 0L && !estado.ocupado,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (faltan > 0) "Reenviar código en %d:%02d".format(faltan / 60, faltan % 60) else "Reenviar código")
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
