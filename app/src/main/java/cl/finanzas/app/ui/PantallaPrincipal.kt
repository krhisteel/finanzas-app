package cl.finanzas.app.ui

import androidx.activity.compose.BackHandler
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
fun PantallaPrincipal(estado: FinanzasEstado, acciones: Acciones, perfil: Perfil) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.INICIO) }
    var verMetas by rememberSaveable { mutableStateOf(false) }
    var texto by rememberSaveable { mutableStateOf("") }
    var tipo by rememberSaveable { mutableStateOf<Tipo?>(null) }
    var dialogo by rememberSaveable { mutableStateOf<Dialogo?>(null) }
    val avisos = remember { SnackbarHostState() }
    // Se guardan aquí para volver al mismo punto de la lista después de abrir un formulario.
    val listas = Seccion.entries.associateWith { rememberLazyListState() }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            avisos.showSnackbar(it)
            acciones.mensajeVisto()
        }
    }
    BackHandler(enabled = seccion != Seccion.INICIO) { seccion = Seccion.INICIO }

    val abrir: (Dialogo) -> Unit = {
        acciones.limpiarError()
        if (it == Dialogo.CambiarClave) perfil.limpiarAviso()
        dialogo = it
    }
    val (textoAgregar, nuevo) = when {
        seccion == Seccion.INFORMES -> null to null
        seccion == Seccion.PLAN && verMetas -> "Meta" to Dialogo.EditarMeta(null)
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
                        ExtendedFloatingActionButton(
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
                    if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (seccion == Seccion.PLAN) SelectorPlan(verMetas) { verMetas = it }
                    if (seccion != Seccion.PAGOS && !(seccion == Seccion.PLAN && verMetas)) SelectorMes(estado, acciones)
                    if (seccion == Seccion.MOVIMIENTOS) Buscador(texto, { texto = it }, tipo) { tipo = it }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listas.getValue(seccion),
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
                        when (seccion) {
                            Seccion.INICIO -> inicio(estado, abrir) { seccion = it }
                            Seccion.MOVIMIENTOS -> movimientos(estado, texto, tipo, abrir)
                            Seccion.INFORMES -> informes(estado)
                            Seccion.PLAN -> if (verMetas) metas(estado, abrir) else presupuestos(estado, abrir)
                            Seccion.PAGOS -> pagos(estado, abrir)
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
private fun SelectorPlan(verMetas: Boolean, alCambiar: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        listOf(false to "Presupuestos", true to "Metas de ahorro").forEachIndexed { i, (metas, nombre) ->
            SegmentedButton(
                selected = verMetas == metas,
                onClick = { alCambiar(metas) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
            ) { Text(nombre) }
        }
    }
}

@Composable
private fun SelectorMes(estado: FinanzasEstado, acciones: Acciones) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { acciones.cambiarMes(estado.mes.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
        }
        Text(
            estado.mes.titulo(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { acciones.cambiarMes(estado.mes.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
        }
    }
}
