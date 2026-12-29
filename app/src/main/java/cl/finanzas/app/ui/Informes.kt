package cl.finanzas.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.ResumenMes
import cl.finanzas.app.domain.abreviado
import cl.finanzas.app.domain.gastoDiario
import cl.finanzas.app.domain.gastosPorCategoria
import cl.finanzas.app.domain.mesAnteriorComparable
import cl.finanzas.app.domain.resumir
import cl.finanzas.app.domain.tasaAhorro
import cl.finanzas.app.domain.tendencia
import cl.finanzas.app.domain.titulo
import cl.finanzas.app.domain.variacion
import java.time.YearMonth
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import cl.finanzas.app.domain.informeMensual
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun LazyListScope.informes(estado: FinanzasEstado) {
    if (estado.historial.isEmpty()) {
        if (!estado.cargando && estado.errorCarga == null) {
            item {
                Vacio(
                    Icons.Outlined.BarChart, "Aún no hay datos para el informe",
                    "Cuando registres ingresos y gastos, aquí verás cómo evolucionan.",
                )
            }
        }
        return
    }
    val resumen = resumir(estado.movimientos)
    val anteriores = mesAnteriorComparable(estado.historial, estado.mes, estado.hoy)

    item(key = "pdf") { BotonesPdf(estado) }

    item { Tarjeta { GraficoMeses(tendencia(estado.historial, estado.mes)) } }
    item {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Indicador(
                "Gasto diario", dinero(gastoDiario(resumen, estado.mes, estado.hoy)), "en promedio",
                Modifier.weight(1f),
            )
            val ahorro = tasaAhorro(resumen)
            Indicador(
                "Tasa de ahorro", if (ahorro == null) "—" else "$ahorro%",
                if (ahorro == null) "sin ingresos este mes" else "de tus ingresos", Modifier.weight(1f),
            )
        }
    }
    val gastos = gastosPorCategoria(estado.movimientos)
    if (gastos.isNotEmpty()) {
        item {
            val previos = gastosPorCategoria(anteriores).toMap()
            val nombreAnterior = estado.mes.minusMonths(1).abreviado()
            val enCurso = estado.mes == YearMonth.from(estado.hoy)
            Tarjeta {
                Text("Gastos por categoría", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (enCurso) "Comparado con los mismos días de $nombreAnterior" else "Comparado con $nombreAnterior",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val mayor = gastos.first().second
                gastos.forEach { (categoria, monto) ->
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cambio = variacion(monto, previos[categoria] ?: 0)
                        FilaMonto(
                            categoria.etiqueta, dinero(monto),
                            detalle = "${monto * 100 / resumen.gastos}% del total" + when {
                                cambio == null -> ""
                                cambio > 0 -> " · subió $cambio%"
                                cambio < 0 -> " · bajó ${-cambio}%"
                                else -> " · igual"
                            },
                            categoria = categoria,
                        )
                        Barra(monto.toFloat() / mayor, LocalColores.current.serieGastos)
                    }
                }
            }
        }
    }
}

@Composable
private fun Indicador(titulo: String, valor: String, detalle: String, modifier: Modifier) {
    Box(modifier) {
        Tarjeta {
            Text(titulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valor, style = MaterialTheme.typography.titleLarge)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Ingresos y gastos de cada mes. Al tocar un mes se ven sus cifras exactas arriba. */
@Composable
private fun GraficoMeses(meses: List<ResumenMes>) {
    var elegidoTexto by rememberSaveable(meses.last().mes.toString()) { mutableStateOf(meses.last().mes.toString()) }
    val elegido = meses.find { it.mes.toString() == elegidoTexto } ?: meses.last()
    val colores = LocalColores.current
    val mayor = meses.maxOf { maxOf(it.resumen.ingresos, it.resumen.gastos) }.coerceAtLeast(1)

    Text("Ingresos y gastos", style = MaterialTheme.typography.titleMedium)
    Text(
        elegido.mes.titulo(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth()) {
        Leyenda("Ingresos", dinero(elegido.resumen.ingresos), colores.serieIngresos, Modifier.weight(1f))
        Leyenda("Gastos", dinero(elegido.resumen.gastos), colores.serieGastos, Modifier.weight(1f))
    }
    Column(Modifier.padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            meses.forEach { dato ->
                val activo = dato == elegido
                val descripcion = "${dato.mes.titulo()}: ingresos ${dinero(dato.resumen.ingresos)}, " +
                    "gastos ${dinero(dato.resumen.gastos)}"
                val elegir = { elegidoTexto = dato.mes.toString() }
                Column(
                    Modifier.weight(1f)
                        .background(
                            animateColorAsState(
                                if (activo) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else Color.Transparent,
                                label = "mes elegido",
                            ).value,
                            MaterialTheme.shapes.small,
                        )
                        .selectable(selected = activo, onClick = elegir)
                        .clearAndSetSemantics {
                            contentDescription = descripcion
                            role = Role.Tab
                            selected = activo
                            onClick { elegir(); true }
                        }
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        Modifier.height(140.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Columna(dato.resumen.ingresos.toFloat() / mayor, colores.serieIngresos)
                        Columna(dato.resumen.gastos.toFloat() / mayor, colores.serieGastos)
                    }
                    HorizontalDivider()
                    Text(
                        dato.mes.abreviado(),
                        Modifier.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Columna(fraccion: Float, color: Color) {
    val animada = fraccionAnimada(fraccion)
    if (animada <= 0f) {
        Box(Modifier.width(14.dp))
    } else {
        Box(
            Modifier.width(14.dp).fillMaxHeight(animada.coerceAtLeast(0.015f))
                .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
        )
    }
}

@Composable
private fun Leyenda(nombre: String, valor: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Text(nombre, style = MaterialTheme.typography.bodyMedium)
        }
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}

/** Guardar en el teléfono o compartir el informe del mes elegido como PDF. */
@Composable
private fun BotonesPdf(estado: FinanzasEstado) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var trabajando by remember { mutableStateOf(false) }
    val informe = {
        informeMensual(estado.mes, estado.hoy, estado.historial, estado.presupuestos, estado.cuentas, estado.estadoDeudas)
    }
    fun aviso(texto: String) = Toast.makeText(contexto, texto, Toast.LENGTH_LONG).show()
    fun enSegundoPlano(trabajo: suspend () -> Unit) {
        trabajando = true
        alcance.launch {
            try {
                trabajo()
            } catch (e: Exception) {
                aviso("No se pudo crear el informe. Intenta de nuevo.")
            } finally {
                trabajando = false
            }
        }
    }
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) enSegundoPlano {
            val datos = informe()
            withContext(Dispatchers.IO) {
                contexto.contentResolver.openOutputStream(uri)?.use { escribirInformePdf(datos, it) }
                    ?: error("sin acceso al archivo")
            }
            aviso("Informe guardado")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { guardar.launch(informe().nombreArchivo) }, enabled = !trabajando) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, Modifier.size(18.dp))
            Text("Guardar PDF", Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = {
            enSegundoPlano {
                val datos = informe()
                // Se escribe fuera del hilo principal; luego se abre el menú de compartir.
                withContext(Dispatchers.IO) { compartirInformePdf(contexto, datos) }
            }
        }, enabled = !trabajando) {
            Icon(Icons.Outlined.Share, contentDescription = null, Modifier.size(18.dp))
            Text("Compartir", Modifier.padding(start = 8.dp))
        }
        if (trabajando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}
