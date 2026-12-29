package cl.finanzas.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import cl.finanzas.app.domain.pesos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.conPuntos
import cl.finanzas.app.domain.corta
import java.time.Instant
import kotlin.math.roundToLong
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun Tarjeta(alTocar: (() -> Unit)? = null, contenido: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (alTocar != null) Modifier.clickable(onClick = alTocar) else Modifier)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { contenido() }
    }
}

/** Texto a la izquierda, que se corta si no cabe, y monto a la derecha, que siempre se ve entero. */
@Composable
fun FilaMonto(
    titulo: String,
    monto: String,
    detalle: String? = null,
    colorMonto: Color = MaterialTheme.colorScheme.onSurface,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    /** Si se indica, el ícono y sus colores salen de la categoría. */
    categoria: Categoria? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (categoria != null) Icono(categoria.imagen, categoria.colores()) else if (icono != null) Icono(icono)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detalle != null) {
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(monto, style = MaterialTheme.typography.titleMedium, color = colorMonto)
    }
}

@Composable
fun Icono(imagen: ImageVector, colores: Pair<Color, Color>? = null) {
    Box(
        Modifier.size(40.dp).background(colores?.first ?: MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imagen, contentDescription = null, Modifier.size(20.dp),
            tint = colores?.second ?: MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

val LocalOcultarMontos = staticCompositionLocalOf { false }

/** Un monto para mostrar en pantalla, tapado si la persona eligió ocultarlos. */
@Composable
fun dinero(monto: Long): String = if (LocalOcultarMontos.current) "$ ••••" else pesos(monto)

/** Un monto que, al cambiar (otro mes, un movimiento nuevo), recorre las cifras hasta el valor nuevo. */
@Composable
fun montoAnimado(monto: Long): Long {
    val animado = remember { Animatable(0f) }
    LaunchedEffect(monto) { animado.animateTo(monto.toFloat(), tween(DURACION_CIFRAS, easing = FastOutSlowInEasing)) }
    return animado.value.roundToLong()
}

/** Una fracción que crece desde cero al aparecer y se desliza al cambiar. */
@Composable
fun fraccionAnimada(fraccion: Float): Float {
    val animada = remember { Animatable(0f) }
    LaunchedEffect(fraccion) { animada.animateTo(fraccion, tween(DURACION_CIFRAS, easing = FastOutSlowInEasing)) }
    return animada.value
}

const val DURACION_CIFRAS = 700

@Composable
fun Barra(fraccion: Float, color: Color = MaterialTheme.colorScheme.primary) {
    val animada = fraccionAnimada(fraccion.coerceIn(0f, 1f))
    LinearProgressIndicator(
        progress = { animada },
        modifier = Modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = StrokeCap.Round,
        drawStopIndicator = {},
    )
}

@Composable
fun Vacio(icono: ImageVector, titulo: String, ayuda: String) {
    Column(
        Modifier.fillMaxWidth().padding(PaddingValues(horizontal = 24.dp, vertical = 48.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icono(icono)
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            ayuda,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Formulario a pantalla completa: sigue abierto si la operación falla, para no perder lo escrito. */
@Composable
fun Formulario(
    titulo: String,
    estado: FinanzasEstado,
    valido: Boolean,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
    textoGuardar: String = "Guardar",
    alBorrar: (() -> Unit)? = null,
    avisoBorrar: String = "Esta acción no se puede deshacer.",
    accionExtra: @Composable () -> Unit = {},
    contenido: @Composable () -> Unit,
) {
    var confirmarBorrado by remember { mutableStateOf(false) }
    PantallaSecundaria(
        titulo = titulo,
        alCerrar = { if (!estado.guardando) alCerrar() },
        acciones = {
            accionExtra()
            if (alBorrar != null) {
                IconButton(onClick = { confirmarBorrado = true }, enabled = !estado.guardando) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar")
                }
            }
        },
        pie = {
            estado.errorOperacion?.let { AvisoError(it) }
            Button(
                onClick = alGuardar,
                enabled = valido && !estado.guardando,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (estado.guardando) "Guardando…" else textoGuardar) }
        },
    ) { contenido() }

    if (confirmarBorrado && alBorrar != null) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("¿Eliminar?") },
            text = { Text(avisoBorrar) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrado = false
                    alBorrar()
                }) { Text("Sí, eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaSecundaria(
    titulo: String,
    alCerrar: () -> Unit,
    acciones: @Composable () -> Unit = {},
    avisos: @Composable () -> Unit = {},
    pie: (@Composable () -> Unit)? = null,
    contenido: @Composable () -> Unit,
) {
    BackHandler(onBack = alCerrar)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = alCerrar) { Icon(Icons.Default.Close, contentDescription = "Cerrar") }
                },
                actions = { acciones() },
            )
        },
        snackbarHost = avisos,
        bottomBar = {
            if (pie != null) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { pie() }
            }
        },
    ) { margenes ->
        Column(
            Modifier.fillMaxSize().padding(margenes).consumeWindowInsets(margenes)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) { contenido() }
    }
}

@Composable
fun AvisoError(texto: String) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.small).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = MaterialTheme.colorScheme.onErrorContainer
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = color)
        Text(texto, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

private const val MAX_DIGITOS = 11

/** Guarda solo dígitos y los muestra con puntos de miles. */
@Composable
fun CampoMonto(
    valor: String, alCambiar: (String) -> Unit, etiqueta: String = "Monto", permitirCero: Boolean = false,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = { texto ->
            val digitos = texto.filter { it in '0'..'9' }
            val limpio = digitos.trimStart('0').take(MAX_DIGITOS)
            alCambiar(if (permitirCero && limpio.isEmpty() && digitos.isNotEmpty()) "0" else limpio)
        },
        label = { Text(etiqueta) },
        prefix = { Text("$", style = MaterialTheme.typography.headlineMedium) },
        textStyle = MaterialTheme.typography.headlineMedium,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = PuntosDeMiles,
        modifier = Modifier.fillMaxWidth(),
    )
}

internal object PuntosDeMiles : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val largo = text.length
        val conPuntos = conPuntos(text.text)
        return TransformedText(AnnotatedString(conPuntos), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val aLaDerecha = largo - offset
                return conPuntos.length - aLaDerecha - if (aLaDerecha == 0) 0 else (aLaDerecha - 1) / 3
            }

            override fun transformedToOriginal(offset: Int): Int =
                conPuntos.take(offset).count { it != '.' }
        })
    }
}

@Composable
fun CampoTexto(valor: String, alCambiar: (String) -> Unit, etiqueta: String, maximo: Int = 80) {
    OutlinedTextField(
        value = valor,
        onValueChange = { alCambiar(it.take(maximo)) },
        label = { Text(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun CampoCategoria(valor: Categoria, opciones: List<Categoria>, alCambiar: (Categoria) -> Unit) =
    CampoOpciones("Categoría", valor, opciones, { it.etiqueta }, { it.imagen }, alCambiar)

/** No muestra nada si todavía no hay cuentas. */
@Composable
fun CampoCuenta(etiqueta: String, valorId: String?, opciones: List<Cuenta>, alCambiar: (Cuenta) -> Unit) {
    if (opciones.isNotEmpty()) {
        CampoOpciones(
            etiqueta, opciones.find { it.id == valorId }, opciones, { it.nombre }, { it.tipo.icono }, alCambiar,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> CampoOpciones(
    etiqueta: String,
    valor: T?,
    opciones: List<T>,
    nombre: (T) -> String,
    icono: (T) -> ImageVector,
    alCambiar: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opciones.forEach { opcion ->
                FilterChip(
                    selected = opcion == valor,
                    onClick = { alCambiar(opcion) },
                    label = { Text(nombre(opcion)) },
                    leadingIcon = { Icon(icono(opcion), contentDescription = null, Modifier.size(18.dp)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoFecha(valor: LocalDate?, alCambiar: (LocalDate) -> Unit, etiqueta: String = "Fecha") {
    var abierto by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = valor?.corta().orEmpty(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(etiqueta) },
            trailingIcon = {
                IconButton(onClick = { abierto = true }) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "Elegir fecha")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // El campo de solo lectura se queda con el toque; esta capa abre el calendario desde cualquier parte.
        Box(Modifier.matchParentSize().clickable(onClickLabel = "Elegir fecha") { abierto = true })
    }
    if (abierto) {
        // DatePicker trabaja con la medianoche en UTC.
        val inicial = (valor ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val estado = rememberDatePickerState(initialSelectedDateMillis = inicial)
        DatePickerDialog(
            onDismissRequest = { abierto = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let {
                        alCambiar(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    abierto = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { abierto = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
}
