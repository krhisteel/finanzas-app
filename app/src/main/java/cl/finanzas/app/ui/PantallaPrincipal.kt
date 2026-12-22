package cl.finanzas.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import cl.finanzas.app.domain.titulo

enum class Seccion(val etiqueta: String, val icono: ImageVector, val agregar: String) {
    INICIO("Inicio", Icons.Outlined.Home, "Movimiento"),
    MOVIMIENTOS("Registro", Icons.Outlined.SwapVert, "Movimiento"),
    PRESUPUESTOS("Límites", Icons.Outlined.PieChart, "Presupuesto"),
    METAS("Metas", Icons.Outlined.Savings, "Meta"),
    PAGOS("Pagos", Icons.Outlined.EventRepeat, "Pago"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(estado: FinanzasEstado, acciones: Acciones, correo: String?, alSalir: () -> Unit) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.INICIO) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    val avisos = remember { SnackbarHostState() }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            avisos.showSnackbar(it)
            acciones.mensajeVisto()
        }
    }
    BackHandler(enabled = seccion != Seccion.INICIO) { seccion = Seccion.INICIO }

    val abrir: (Dialogo) -> Unit = {
        acciones.limpiarError()
        dialogo = it
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (seccion == Seccion.INICIO) "Mis Finanzas" else seccion.etiqueta) },
                actions = { MenuCuenta(correo, alSalir) },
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
            ExtendedFloatingActionButton(
                text = { Text(seccion.agregar) },
                icon = { Icon(Icons.Default.Add, contentDescription = "Agregar ${seccion.agregar.lowercase()}") },
                onClick = {
                    abrir(
                        when (seccion) {
                            Seccion.INICIO, Seccion.MOVIMIENTOS -> Dialogo.EditarMovimiento(null)
                            Seccion.PRESUPUESTOS -> Dialogo.EditarPresupuesto(null)
                            Seccion.METAS -> Dialogo.EditarMeta(null)
                            Seccion.PAGOS -> Dialogo.EditarCompromiso(null)
                        }
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(avisos) },
    ) { margenes ->
        Column(Modifier.fillMaxSize().padding(margenes)) {
            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (seccion == Seccion.INICIO || seccion == Seccion.MOVIMIENTOS || seccion == Seccion.PRESUPUESTOS) {
                SelectorMes(estado, acciones)
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                estado.errorCarga?.let { error ->
                    item {
                        Tarjeta {
                            Text(error, color = MaterialTheme.colorScheme.error)
                            Text("Puede que los datos no estén al día.")
                            TextButton(onClick = acciones::recargar) { Text("Reintentar") }
                        }
                    }
                }
                contenido(seccion, estado, abrir)
            }
        }
    }

    dialogo?.let { MostrarDialogo(it, estado, acciones, alCerrar = { dialogo = null }) }
}

private fun LazyListScope.contenido(seccion: Seccion, estado: FinanzasEstado, abrir: (Dialogo) -> Unit) =
    when (seccion) {
        Seccion.INICIO -> inicio(estado, abrir)
        Seccion.MOVIMIENTOS -> movimientos(estado, abrir)
        Seccion.PRESUPUESTOS -> presupuestos(estado, abrir)
        Seccion.METAS -> metas(estado, abrir)
        Seccion.PAGOS -> pagos(estado, abrir)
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

@Composable
private fun MenuCuenta(correo: String?, alSalir: () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    IconButton(onClick = { abierto = true }) {
        Icon(Icons.Outlined.AccountCircle, contentDescription = "Cuenta")
    }
    DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
        if (correo != null) DropdownMenuItem(text = { Text(correo) }, onClick = {}, enabled = false)
        DropdownMenuItem(text = { Text("Cerrar sesión") }, onClick = {
            abierto = false
            alSalir()
        })
    }
}
