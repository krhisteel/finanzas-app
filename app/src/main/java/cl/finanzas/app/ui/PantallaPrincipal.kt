package cl.finanzas.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import cl.finanzas.app.domain.Movimiento
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.titulo

enum class Seccion(val etiqueta: String, val icono: ImageVector) {
    INICIO("Inicio", Icons.Outlined.Home),
    MOVIMIENTOS("Registro", Icons.Outlined.SwapVert),
    INFORMES("Informes", Icons.Outlined.BarChart),
    PLAN("Plan", Icons.Outlined.TrackChanges),
    PAGOS("Pagos", Icons.Outlined.EventRepeat),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(
    estado: FinanzasEstado,
    acciones: Acciones,
    perfil: Perfil,
    nuevoGasto: Boolean = false,
    alAbrirPedido: () -> Unit = {},
) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.INICIO) }
    var vistaPlan by rememberSaveable { mutableStateOf(VistaPlan.PRESUPUESTOS) }
    var verCalendario by rememberSaveable { mutableStateOf(false) }
    var diaElegido by rememberSaveable { mutableStateOf(diaInicial(estado)) }
    var texto by rememberSaveable { mutableStateOf("") }
    var tipo by rememberSaveable { mutableStateOf<Tipo?>(null) }
    var dialogo by rememberSaveable { mutableStateOf<Dialogo?>(null) }
    val avisos = remember { SnackbarHostState() }
    // Desde el botón "+ Gasto" del widget: abre el formulario de un movimiento nuevo.
    LaunchedEffect(nuevoGasto) {
        if (nuevoGasto) {
            dialogo = Dialogo.EditarMovimiento(null)
            alAbrirPedido()
        }
    }
    val alcance = rememberCoroutineScope()
    val vibrar = LocalHapticFeedback.current
    var actualizando by remember { mutableStateOf(false) }
    LaunchedEffect(estado.cargando) { if (!estado.cargando) actualizando = false }
    // Se guardan aquí para volver al mismo punto de la lista después de abrir un formulario.
    val listas = Seccion.entries.associateWith { rememberLazyListState() }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            avisos.showSnackbar(it)
            acciones.mensajeVisto()
        }
    }
    BackHandler(enabled = seccion != Seccion.INICIO) { seccion = Seccion.INICIO }

    // Borrar un movimiento deslizándolo, con la opción de deshacer durante unos segundos.
    val borrarConDeshacer: (Movimiento) -> Unit = { movimiento ->
        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        acciones.borrarMovimiento(movimiento.id) {
            alcance.launch {
                val respuesta = avisos.showSnackbar(
                    "Movimiento eliminado", actionLabel = "Deshacer", duration = SnackbarDuration.Short,
                )
                if (respuesta == SnackbarResult.ActionPerformed) acciones.guardarMovimiento(movimiento) {}
            }
        }
    }
    val cambiarMes: (Int) -> Unit = { pasos ->
        vibrar.performHapticFeedback(HapticFeedbackType.SegmentTick)
        acciones.cambiarMes(estado.mes.plusMonths(pasos.toLong()))
    }
    // El gesto se instala una sola vez: así siempre usa el mes actual y no el del momento en que se instaló.
    val cambiarMesActual by rememberUpdatedState(cambiarMes)
    val deslizar = remember { Modifier.deslizarMes { cambiarMesActual(it) } }
    val conMes = seccion != Seccion.PAGOS && !(seccion == Seccion.PLAN && vistaPlan != VistaPlan.PRESUPUESTOS)

    val abrir: (Dialogo) -> Unit = {
        acciones.limpiarError()
        if (it == Dialogo.CambiarClave) perfil.limpiarAviso()
        dialogo = it
    }
    val (textoAgregar, nuevo) = when {
        seccion == Seccion.INFORMES -> null to null
        seccion == Seccion.PLAN && vistaPlan == VistaPlan.METAS -> "Meta" to Dialogo.EditarMeta(null)
        seccion == Seccion.PLAN && vistaPlan == VistaPlan.DEUDAS -> "Deuda" to Dialogo.EditarDeuda(null)
        seccion == Seccion.PLAN -> "Presupuesto" to Dialogo.EditarPresupuesto(null)
        seccion == Seccion.PAGOS -> "Pago" to Dialogo.EditarCompromiso(null)
        else -> "Movimiento" to Dialogo.EditarMovimiento(null)
    }

    CompositionLocalProvider(LocalOcultarMontos provides perfil.preferencias.ocultarMontos) {
        AnimatedContent(
            targetState = dialogo?.takeIf { it.pantallaCompleta },
            transitionSpec = { (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut() },
            label = "pantalla",
        ) { abierto ->
            if (abierto != null) {
                MostrarPantalla(abierto, estado, acciones, perfil, avisos, abrir, alCerrar = { dialogo = null })
                return@AnimatedContent
            }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                if (seccion == Seccion.INICIO) "Mis Finanzas" else seccion.etiqueta,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        },
                        actions = {
                            val oculto = perfil.preferencias.ocultarMontos
                            IconButton(onClick = { perfil.preferencias.ocultarMontos = !oculto }) {
                                Icon(
                                    if (oculto) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (oculto) "Mostrar montos" else "Ocultar montos",
                                )
                            }
                            IconButton(onClick = { abrir(Dialogo.VerPerfil) }) {
                                Icon(Icons.Outlined.AccountCircle, contentDescription = "Perfil y ajustes")
                            }
                        },
                    )
                },
                bottomBar = {
                    NavigationBar {
                        Seccion.entries.forEach {
                            NavigationBarItem(
                                selected = it == seccion,
                                onClick = { seccion = it },
                                icon = { Icon(it.icono, contentDescription = null) },
                                label = { Text(it.etiqueta, maxLines = 1) },
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (nuevo != null && textoAgregar != null) {
                        val lista = listas.getValue(seccion)
                        val arriba by remember(lista) { derivedStateOf { lista.firstVisibleItemIndex == 0 } }
                        ExtendedFloatingActionButton(
                            expanded = arriba,
                            text = { Text(textoAgregar) },
                            icon = {
                                Icon(Icons.Default.Add, contentDescription = "Agregar ${textoAgregar.lowercase()}")
                            },
                            onClick = { abrir(nuevo) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                },
                snackbarHost = { SnackbarHost(avisos) },
            ) { margenes ->
                Column(Modifier.fillMaxSize().padding(margenes)) {
                    if (estado.cargando && !actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (seccion == Seccion.PLAN) SelectorPlan(vistaPlan) { vistaPlan = it }
                    if (conMes) SelectorMes(estado.mes, cambiarMes)
                    if (seccion == Seccion.MOVIMIENTOS) {
                        SelectorRegistro(verCalendario) { verCalendario = it }
                        if (!verCalendario) Buscador(texto, { texto = it }, tipo) { tipo = it }
                    }
                    PullToRefreshBox(
                        isRefreshing = actualizando,
                        onRefresh = { actualizando = true; acciones.recargar() },
                        modifier = Modifier.fillMaxSize().then(if (conMes) deslizar else Modifier),
                    ) {
                        AnimatedContent(
                            targetState = seccion,
                            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                            label = "seccion",
                        ) { actual ->
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                state = listas.getValue(actual),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                estado.errorCarga?.let { error ->
                                    item {
                                        Tarjeta {
                                            AvisoError(error)
                                            Text("Puede que los datos no estén al día.")
                                            TextButton(onClick = acciones::recargar) { Text("Reintentar") }
                                        }
                                    }
                                }
                                when (actual) {
                                    Seccion.INICIO -> inicio(estado, abrir, { seccion = it }) {
                                        seccion = Seccion.PLAN
                                        vistaPlan = VistaPlan.DEUDAS
                                    }
                                    Seccion.MOVIMIENTOS -> if (verCalendario) {
                                        calendario(estado, diaElegido, { diaElegido = it }, abrir)
                                    } else {
                                        movimientos(estado, texto, tipo, abrir, borrarConDeshacer)
                                    }
                                    Seccion.INFORMES -> informes(estado)
                                    Seccion.PLAN -> when (vistaPlan) {
                                        VistaPlan.PRESUPUESTOS -> presupuestos(estado, abrir)
                                        VistaPlan.METAS -> metas(estado, abrir)
                                        VistaPlan.DEUDAS -> deudas(estado, abrir)
                                    }
                                    Seccion.PAGOS -> pagos(estado, abrir)
                                }
                            }
                        }
                    }
                }
            }
        }
        (dialogo as? Dialogo.Pagar)?.let { ConfirmarPago(it.pago, estado, acciones) { dialogo = null } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorRegistro(calendario: Boolean, alCambiar: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        listOf(false to "Lista", true to "Calendario").forEachIndexed { i, (opcion, nombre) ->
            SegmentedButton(
                selected = calendario == opcion,
                onClick = { alCambiar(opcion) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
            ) { Text(nombre) }
        }
    }
}

enum class VistaPlan(val nombre: String) { PRESUPUESTOS("Presupuestos"), METAS("Metas"), DEUDAS("Deudas") }

@Composable
private fun SelectorPlan(vista: VistaPlan, alCambiar: (VistaPlan) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        VistaPlan.entries.forEachIndexed { i, opcion ->
            SegmentedButton(
                selected = vista == opcion,
                onClick = { alCambiar(opcion) },
                shape = SegmentedButtonDefaults.itemShape(i, VistaPlan.entries.size),
                icon = {}, // con tres opciones no cabe la marca: el color ya muestra cuál está elegida
            ) { Text(opcion.nombre, maxLines = 1) }
        }
    }
}

@Composable
private fun SelectorMes(mes: YearMonth, cambiarMes: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { cambiarMes(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
        }
        AnimatedContent(
            targetState = mes,
            transitionSpec = {
                val avanza = targetState > initialState
                (slideInHorizontally { if (avanza) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (avanza) -it / 3 else it / 3 } + fadeOut())
            },
            modifier = Modifier.weight(1f),
            label = "mes",
        ) {
            Text(
                it.titulo(),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
        IconButton(onClick = { cambiarMes(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
        }
    }
}

/** Deslizar el contenido hacia los lados cambia de mes, como pasar páginas. */
private fun Modifier.deslizarMes(cambiarMes: (Int) -> Unit) = pointerInput(Unit) {
    val umbral = 96.dp.toPx()
    var recorrido = 0f
    detectHorizontalDragGestures(
        onDragStart = { recorrido = 0f },
        onDragEnd = { if (abs(recorrido) > umbral) cambiarMes(if (recorrido < 0) 1 else -1) },
    ) { _, avance -> recorrido += avance }
}
