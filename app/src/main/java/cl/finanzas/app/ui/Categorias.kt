package cl.finanzas.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Tipo
import java.util.UUID

private const val LARGO_NOMBRE = 30

/** Elegir categoría, con un botón al final para crear una nueva sin salir del formulario. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampoCategoria(
    valor: Categoria,
    tipo: Tipo,
    estado: FinanzasEstado,
    acciones: Acciones,
    alCambiar: (Categoria) -> Unit,
) {
    var creando by rememberSaveable { mutableStateOf(false) }
    // Una categoría archivada sigue apareciendo si es la del movimiento que se edita.
    val opciones = estado.categorias(tipo).let { if (valor.tipo == tipo && valor !in it) it + valor else it }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Categoría", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opciones.forEach { opcion ->
                FilterChip(
                    selected = opcion == valor,
                    onClick = { alCambiar(opcion) },
                    label = { Text(opcion.etiqueta) },
                    leadingIcon = { Icon(opcion.imagen, contentDescription = null, Modifier.size(18.dp)) },
                )
            }
            AssistChip(
                onClick = { creando = !creando },
                label = { Text("Nueva") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, Modifier.size(18.dp)) },
            )
        }
    }
    if (creando) {
        EditorCategoria(null, tipo, estado, acciones, alCerrar = { creando = false }) { nueva -> alCambiar(nueva) }
    }
}

/** Crear o editar una categoría propia: nombre, ícono y color, con una vista previa. Va dentro de la pantalla. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorCategoria(
    actual: Categoria?,
    tipo: Tipo,
    estado: FinanzasEstado,
    acciones: Acciones,
    alCerrar: () -> Unit,
    alGuardar: (Categoria) -> Unit = {},
) {
    val clave = rememberSaveable(actual?.clave) { actual?.clave ?: UUID.randomUUID().toString() }
    var nombre by rememberSaveable(clave) { mutableStateOf(actual?.etiqueta.orEmpty()) }
    var icono by rememberSaveable(clave) { mutableStateOf(actual?.icono ?: ICONOS_PROPIOS.first().first) }
    var color by rememberSaveable(clave) { mutableStateOf(actual?.color ?: ColorCategoria.ROSA.nombre) }
    val repetida = estado.categorias(tipo).any {
        it.clave != clave && it.etiqueta.trim().equals(nombre.trim(), ignoreCase = true)
    }
    val vista = Categoria(clave, nombre.trim().ifEmpty { "Nueva categoría" }, tipo, icono, color)
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cerrar = { acciones.limpiarError(); alCerrar() }

    Tarjeta {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icono(vista.imagen, vista.colores())
            Text(vista.etiqueta, style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it.take(LARGO_NOMBRE) },
            label = { Text("Nombre de la categoría") },
            singleLine = true,
            isError = repetida,
            supportingText = if (repetida) ({ Text("Ya tienes una categoría con ese nombre") }) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Ícono", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ICONOS_PROPIOS.forEach { (id, imagen) ->
                val elegido = id == icono
                Box(
                    Modifier.size(44.dp)
                        .background(
                            if (elegido) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            RoundedCornerShape(12.dp),
                        )
                        .then(if (elegido) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                        .selectable(selected = elegido, role = Role.RadioButton) { icono = id }
                        .semantics { contentDescription = "Ícono $id" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imagen, contentDescription = null, Modifier.size(22.dp))
                }
            }
        }
        Text("Color", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorCategoria.entries.forEach { opcion ->
                val elegido = opcion.nombre == color
                Box(
                    Modifier.size(44.dp)
                        .background(if (oscuro) opcion.fondoOscuro else opcion.fondo, CircleShape)
                        .border(
                            BorderStroke(
                                if (elegido) 3.dp else 1.dp,
                                if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            CircleShape,
                        )
                        .selectable(selected = elegido, role = Role.RadioButton) { color = opcion.nombre }
                        .semantics { contentDescription = "Color ${opcion.nombre}" },
                    contentAlignment = Alignment.Center,
                ) {
                    if (elegido) {
                        Icon(Icons.Default.Check, contentDescription = null, Modifier.size(20.dp), tint = if (oscuro) opcion.tintaOscura else opcion.tinta)
                    }
                }
            }
        }
        estado.errorOperacion?.let { AvisoError(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (actual != null) {
                TextButton(
                    onClick = { acciones.guardarCategoria(actual.copy(archivada = true)) { alCerrar() } },
                    enabled = !estado.guardando,
                ) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                Box(Modifier.weight(1f))
            }
            TextButton(onClick = cerrar, enabled = !estado.guardando) { Text("Cancelar") }
            Button(
                onClick = {
                    val guardada = Categoria(clave, nombre.trim(), tipo, icono, color, archivada = false)
                    acciones.guardarCategoria(guardada) { alGuardar(guardada); alCerrar() }
                },
                enabled = nombre.isNotBlank() && !repetida && !estado.guardando,
            ) { Text(if (actual == null) "Crear" else "Guardar") }
        }
    }
}

/** Ver las categorías de gastos o ingresos y administrar las propias. */
@Composable
fun PantallaCategorias(estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    var tipo by rememberSaveable { mutableStateOf(Tipo.GASTO) }
    var editando by rememberSaveable { mutableStateOf<Categoria?>(null) }
    var creando by rememberSaveable { mutableStateOf(false) }
    val propias = estado.categoriasPropias.filter { it.tipo == tipo }
    PantallaSecundaria("Categorías", alCerrar) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(Tipo.GASTO to "Gastos", Tipo.INGRESO to "Ingresos").forEachIndexed { i, (opcion, texto) ->
                SegmentedButton(
                    selected = tipo == opcion,
                    onClick = { tipo = opcion },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(texto) }
            }
        }
        if (creando) {
            EditorCategoria(null, tipo, estado, acciones, alCerrar = { creando = false })
        } else {
            FilledTonalButton(onClick = { creando = true; editando = null }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, Modifier.size(18.dp))
                Text("Nueva categoría", Modifier.padding(start = 8.dp))
            }
        }

        Subtitulo("Tus categorías")
        val activas = propias.filter { !it.archivada }.sortedBy { it.etiqueta.lowercase() }
        if (activas.isEmpty()) {
            Text(
                "Crea las tuyas, por ejemplo Mascotas o Gimnasio, con el ícono y el color que quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            activas.forEach { categoria ->
                if (categoria == editando) {
                    EditorCategoria(categoria, categoria.tipo, estado, acciones, alCerrar = { editando = null })
                } else {
                    Tarjeta(alTocar = { editando = categoria; creando = false }) {
                        FilaMonto(categoria.etiqueta, "", "Toca para editar", categoria = categoria)
                    }
                }
            }
        }

        Subtitulo("Incluidas en la app")
        Tarjeta {
            Categoria.predefinidas.filter { it.tipo == tipo }.forEach { categoria ->
                FilaMonto(categoria.etiqueta, "", categoria = categoria, modifier = Modifier.padding(vertical = 4.dp))
            }
        }

        val archivadas = propias.filter { it.archivada }
        if (archivadas.isNotEmpty()) {
            Subtitulo("Eliminadas")
            Text(
                "Tus movimientos antiguos las conservan. Puedes volver a usarlas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Tarjeta {
                archivadas.forEach { categoria ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { FilaMonto(categoria.etiqueta, "", categoria = categoria) }
                        TextButton(
                            onClick = { acciones.guardarCategoria(categoria.copy(archivada = false)) {} },
                            enabled = !estado.guardando,
                        ) { Text("Restaurar") }
                    }
                }
            }
        }
    }
}
