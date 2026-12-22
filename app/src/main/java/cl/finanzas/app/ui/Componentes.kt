package cl.finanzas.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
import cl.finanzas.app.domain.conPuntos
import cl.finanzas.app.domain.corta
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun Tarjeta(alTocar: (() -> Unit)? = null, contenido: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
fun Barra(fraccion: Float, color: Color = MaterialTheme.colorScheme.primary) {
    LinearProgressIndicator(
        progress = { fraccion.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = StrokeCap.Round,
        drawStopIndicator = {},
    )
}

@Composable
fun Vacio(titulo: String, ayuda: String) {
    Column(
        Modifier.fillMaxWidth().padding(PaddingValues(horizontal = 24.dp, vertical = 48.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            ayuda,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Formulario en un diálogo: queda abierto si la operación falla, para no perder lo escrito. */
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
    contenido: @Composable () -> Unit,
) {
    var confirmarBorrado by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!estado.guardando) alCerrar() },
        title = { Text(if (confirmarBorrado) "¿Eliminar?" else titulo) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (confirmarBorrado) Text(avisoBorrar) else contenido()
                estado.errorOperacion?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (alBorrar != null && !confirmarBorrado) {
                    TextButton(onClick = { confirmarBorrado = true }, enabled = !estado.guardando) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            if (confirmarBorrado) {
                Button(onClick = { alBorrar?.invoke() }, enabled = !estado.guardando) { Text("Eliminar") }
            } else {
                Button(onClick = alGuardar, enabled = valido && !estado.guardando) {
                    Text(if (estado.guardando) "Guardando…" else textoGuardar)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (confirmarBorrado) confirmarBorrado = false else alCerrar() },
                enabled = !estado.guardando,
            ) { Text("Cancelar") }
        },
    )
}

private const val MAX_DIGITOS = 11

/** Guarda solo dígitos y los muestra con puntos de miles. */
@Composable
fun CampoMonto(valor: String, alCambiar: (String) -> Unit, etiqueta: String = "Monto") {
    OutlinedTextField(
        value = valor,
        onValueChange = { texto ->
            alCambiar(texto.filter { it in '0'..'9' }.trimStart('0').take(MAX_DIGITOS))
        },
        label = { Text(etiqueta) },
        prefix = { Text("$") },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoCategoria(valor: Categoria, opciones: List<Categoria>, alCambiar: (Categoria) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { abierto = it }) {
        OutlinedTextField(
            value = valor.etiqueta,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Categoría") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abierto) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { categoria ->
                DropdownMenuItem(
                    text = { Text(categoria.etiqueta) },
                    onClick = {
                        alCambiar(categoria)
                        abierto = false
                    },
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
