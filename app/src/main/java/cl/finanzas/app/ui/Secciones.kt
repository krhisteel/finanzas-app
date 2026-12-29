package cl.finanzas.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.EstadoPago
import cl.finanzas.app.domain.EstadoPresupuesto
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.UsoPresupuesto
import cl.finanzas.app.domain.ahorroMensualNecesario
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.filtrar
import cl.finanzas.app.domain.mesAnteriorComparable
import cl.finanzas.app.domain.variacion
import cl.finanzas.app.domain.abreviado
import cl.finanzas.app.domain.proximosPagos
import cl.finanzas.app.domain.proximosIngresos
import cl.finanzas.app.domain.resumir
import cl.finanzas.app.domain.usoPresupuestos
import java.time.LocalDate
import java.time.YearMonth

private const val ULTIMOS = 4

fun LazyListScope.inicio(
    estado: FinanzasEstado, abrir: (Dialogo) -> Unit, irA: (Seccion) -> Unit, verDeudas: () -> Unit = {},
) {
    item { TarjetaSaldo(estado) }
    item { ResumenCuentas(estado, abrir) }
    resumenDeudas(estado, verDeudas)

    val porPagar = proximosPagos(estado.compromisos, estado.pagos)
        .filter { it.estado(estado.hoy) != EstadoPago.FUTURO }
    if (porPagar.isNotEmpty()) {
        item { Subtitulo("Por pagar") }
        items(porPagar, key = { it.compromiso.id }) { TarjetaPago(it, estado.hoy, abrir) }
    }

    val alertas = usoPresupuestos(estado.presupuestos, estado.movimientos)
        .filter { it.estado != EstadoPresupuesto.BIEN }
    if (alertas.isNotEmpty()) {
        item { Subtitulo("Presupuestos al límite", "Ver todos") { irA(Seccion.PLAN) } }
        items(alertas, key = { it.presupuesto.categoria }) { TarjetaPresupuesto(it, abrir) }
    }

    if (estado.movimientos.isNotEmpty()) {
        item { Subtitulo("Últimos movimientos", "Ver todos") { irA(Seccion.MOVIMIENTOS) } }
        item {
            Tarjeta {
                estado.movimientos.take(ULTIMOS).forEach { movimiento ->
                    FilaMovimiento(movimiento, estado.nombresCuentas[movimiento.cuentaId]) { abrir(Dialogo.EditarMovimiento(movimiento)) }
                }
            }
        }
    } else if (!estado.cargando && estado.errorCarga == null) {
        item {
            Vacio(
                Icons.AutoMirrored.Outlined.ReceiptLong, "Aún no hay movimientos este mes",
                "Agrega tu primer ingreso o gasto con el botón de abajo.",
            )
        }
    }
}

@Composable
private fun TarjetaSaldo(estado: FinanzasEstado) {
    val resumen = resumir(estado.movimientos)
    val anterior = resumir(mesAnteriorComparable(estado.historial, estado.mes, estado.hoy))
    val cambio = variacion(resumen.gastos, anterior.gastos)
    val colores = LocalColores.current
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colores.destacado, contentColor = colores.sobreDestacado),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Saldo del mes", color = colores.sobreDestacadoSuave)
            Text(dinero(montoAnimado(resumen.saldo)), style = MaterialTheme.typography.displaySmall)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Cifra(Icons.Outlined.ArrowDownward, "Ingresos", dinero(montoAnimado(resumen.ingresos)), Modifier.weight(1f))
                Cifra(Icons.Outlined.ArrowUpward, "Gastos", dinero(montoAnimado(resumen.gastos)), Modifier.weight(1f))
            }
            if (cambio != null) {
                val mes = estado.mes.minusMonths(1).abreviado()
                val periodo = if (estado.mes == YearMonth.from(estado.hoy)) "a esta altura de $mes" else "en $mes"
                Text(
                    when {
                        cambio > 0 -> "Gastaste $cambio% más que $periodo"
                        cambio < 0 -> "Gastaste ${-cambio}% menos que $periodo"
                        else -> "Gastaste lo mismo que $periodo"
                    },
                    Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.sobreDestacadoSuave,
                )
            }
        }
    }
}

@Composable
private fun Cifra(icono: ImageVector, nombre: String, valor: String, modifier: Modifier) {
    val colores = LocalColores.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icono, contentDescription = null, Modifier.size(16.dp), tint = colores.sobreDestacadoSuave)
            Text(nombre, style = MaterialTheme.typography.bodyMedium, color = colores.sobreDestacadoSuave)
        }
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun Buscador(texto: String, alCambiar: (String) -> Unit, tipo: Tipo?, alElegir: (Tipo?) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = texto,
            onValueChange = alCambiar,
            placeholder = { Text("Buscar en este mes") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (texto.isEmpty()) null else {
                { IconButton(onClick = { alCambiar("") }) { Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda") } }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "Todos", Tipo.INGRESO to "Ingresos", Tipo.GASTO to "Gastos").forEach { (opcion, nombre) ->
                FilterChip(selected = tipo == opcion, onClick = { alElegir(opcion) }, label = { Text(nombre) })
            }
        }
    }
}

fun LazyListScope.movimientos(
    estado: FinanzasEstado, texto: String, tipo: Tipo?, abrir: (Dialogo) -> Unit, borrar: (Movimiento) -> Unit = {},
) {
    val visibles = filtrar(estado.movimientos, texto, tipo, estado.nombresCuentas)
    if (visibles.isEmpty()) {
        if (estado.movimientos.isNotEmpty()) {
            item { Vacio(Icons.Outlined.Search, "Sin resultados", "Prueba con otra palabra o quita el filtro.") }
        } else if (!estado.cargando && estado.errorCarga == null) {
            item {
                Vacio(
                    Icons.AutoMirrored.Outlined.ReceiptLong, "Sin movimientos este mes",
                    "Aquí verás tus ingresos y gastos, día por día.",
                )
            }
        }
        return
    }
    visibles.groupBy { it.fecha }.forEach { (fecha, delDia) ->
        item(key = fecha.toString()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Subtitulo(
                    when (fecha) {
                        estado.hoy -> "Hoy"
                        estado.hoy.minusDays(1) -> "Ayer"
                        else -> fecha.corta()
                    }
                )
                Tarjeta {
                    delDia.forEach { movimiento ->
                        key(movimiento.id) {
                            DeslizarParaBorrar(alBorrar = { borrar(movimiento) }) {
                                FilaMovimiento(movimiento, estado.nombresCuentas[movimiento.cuentaId]) {
                                    abrir(Dialogo.EditarMovimiento(movimiento))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Deslizar una fila hacia la izquierda la borra; el fondo rojo con el basurero muestra qué va a pasar. */
@Composable
private fun DeslizarParaBorrar(alBorrar: () -> Unit, contenido: @Composable () -> Unit) {
    val estado = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = estado,
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) alBorrar() },
        backgroundContent = {
            val activo = estado.targetValue == SwipeToDismissBoxValue.EndToStart
            val fondo by animateColorAsState(
                if (activo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer, label = "fondo",
            )
            Box(
                Modifier.fillMaxSize().background(fondo, MaterialTheme.shapes.small).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Outlined.Delete, contentDescription = "Borrar",
                    tint = if (activo) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { contenido() }
    }
}

@Composable
internal fun FilaMovimiento(movimiento: Movimiento, cuenta: String?, alTocar: () -> Unit) {
    val ingreso = movimiento.tipo == Tipo.INGRESO
    val conTexto = movimiento.descripcion.isNotBlank()
    FilaMonto(
        titulo = if (conTexto) movimiento.descripcion else movimiento.categoria.etiqueta,
        detalle = listOfNotNull(movimiento.categoria.etiqueta.takeIf { conTexto }, cuenta)
            .joinToString(" · ").ifEmpty { null },
        monto = if (ingreso) "+${dinero(movimiento.monto)}" else dinero(-movimiento.monto),
        categoria = movimiento.categoria,
        colorMonto = if (ingreso) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clickable(onClick = alTocar).padding(vertical = 8.dp),
    )
}

fun LazyListScope.presupuestos(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.presupuestos.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item {
            Vacio(Icons.Outlined.TrackChanges, "Sin presupuestos", "Define cuánto quieres gastar al mes en una categoría y te avisamos al llegar al ${UsoPresupuesto.PORCENTAJE_AVISO}%.")
        }
    }
    items(usoPresupuestos(estado.presupuestos, estado.movimientos), key = { it.presupuesto.categoria }) {
        TarjetaPresupuesto(it, abrir)
    }
}

@Composable
private fun TarjetaPresupuesto(uso: UsoPresupuesto, abrir: (Dialogo) -> Unit) {
    val color = when (uso.estado) {
        EstadoPresupuesto.BIEN -> MaterialTheme.colorScheme.primary
        EstadoPresupuesto.CERCA -> MaterialTheme.colorScheme.tertiary
        EstadoPresupuesto.SUPERADO -> MaterialTheme.colorScheme.error
    }
    Tarjeta(alTocar = { abrir(Dialogo.EditarPresupuesto(uso.presupuesto)) }) {
        FilaMonto(
            uso.presupuesto.categoria.etiqueta,
            dinero(uso.gastado),
            "Límite ${dinero(uso.presupuesto.limite)}",
            categoria = uso.presupuesto.categoria,
        )
        Barra(uso.fraccion, color)
        Text(
            if (uso.disponible >= 0) "Quedan ${dinero(uso.disponible)}" else "Superado por ${dinero(-uso.disponible)}",
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}

fun LazyListScope.metas(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.metas.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item { Vacio(Icons.Outlined.Savings, "Sin metas de ahorro", "Crea una meta, como un viaje o un fondo de emergencia, y anota tus abonos.") }
    }
    items(estado.metas, key = { it.id }) { meta ->
        Tarjeta(alTocar = { abrir(Dialogo.EditarMeta(meta)) }) {
            FilaMonto(
                meta.nombre,
                dinero(meta.ahorrado),
                "de ${dinero(meta.objetivo)}" + (meta.fechaLimite?.let { " · ${it.corta()}" } ?: ""),
                icono = Icons.Outlined.Savings,
            )
            Barra(meta.ahorrado.toFloat() / meta.objetivo)
            val mensual = ahorroMensualNecesario(meta, estado.hoy)
            val texto = when {
                meta.ahorrado >= meta.objetivo -> "¡Meta cumplida!"
                mensual != null -> "Ahorra ${dinero(mensual)} al mes para llegar a tiempo"
                else -> "Faltan ${dinero(meta.objetivo - meta.ahorrado)}"
            }
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { abrir(Dialogo.Abonar(meta, retiro = false)) }) { Text("Abonar") }
                if (meta.ahorrado > 0) {
                    TextButton(onClick = { abrir(Dialogo.Abonar(meta, retiro = true)) }) { Text("Retirar") }
                }
            }
        }
    }
}

fun LazyListScope.pagos(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.compromisos.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item {
            Vacio(
                Icons.Outlined.EventRepeat, "Sin pagos ni ingresos fijos",
                "Agrega tu arriendo, suscripciones o compras en cuotas y te avisamos antes de que venzan. " +
                    "También tu sueldo: se anota solo cada mes.",
            )
        }
    }
    val pendientes = proximosPagos(estado.compromisos, estado.pagos)
    items(pendientes, key = { it.compromiso.id }) { TarjetaPago(it, estado.hoy, abrir) }

    val conPendientes = pendientes.map { it.compromiso.id }.toSet()
    val terminados = estado.compromisos.filter { it.tipo == Tipo.GASTO && it.id !in conPendientes }
    if (terminados.isNotEmpty()) {
        item { Subtitulo("Terminados de pagar") }
        items(terminados, key = { it.id }) {
            Tarjeta(alTocar = { abrir(Dialogo.EditarCompromiso(it)) }) {
                FilaMonto(it.nombre, dinero(it.monto), "${it.cuotas} de ${it.cuotas} cuotas")
            }
        }
    }
    ingresosFijos(estado, abrir)
}

private fun LazyListScope.ingresosFijos(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    val ingresos = estado.compromisos.filter { it.tipo == Tipo.INGRESO }
    if (ingresos.isEmpty()) return
    val proximos = proximosIngresos(estado.compromisos, estado.pagos).associateBy { it.compromiso.id }
    item { Subtitulo("Ingresos fijos") }
    items(ingresos.sortedBy { proximos[it.id]?.vence ?: java.time.LocalDate.MAX }, key = { "ingreso-${it.id}" }) { ingreso ->
        val proximo = proximos[ingreso.id]
        val cuenta = estado.nombresCuentas[ingreso.cuentaId]
        Tarjeta(alTocar = { abrir(Dialogo.EditarCompromiso(ingreso)) }) {
            FilaMonto(
                ingreso.nombre,
                "+${dinero(ingreso.monto)}",
                listOfNotNull(
                    if (ingreso.cuotas == null) "Cada mes" else "Mes ${proximo?.numeroCuota ?: ingreso.cuotas} de ${ingreso.cuotas}",
                    cuenta,
                ).joinToString(" · "),
                categoria = ingreso.categoria,
                colorMonto = MaterialTheme.colorScheme.primary,
            )
            Text(
                proximo?.let { "Se anota solo el ${it.vence.corta()}" } ?: "Terminado",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TarjetaPago(pago: ProximoPago, hoy: LocalDate, abrir: (Dialogo) -> Unit) {
    val compromiso = pago.compromiso
    val (texto, color) = when (pago.estado(hoy)) {
        EstadoPago.VENCIDO -> "Venció el ${pago.vence.corta()}" to MaterialTheme.colorScheme.error
        EstadoPago.PROXIMO ->
            (if (pago.vence == hoy) "Vence hoy" else "Vence el ${pago.vence.corta()}") to MaterialTheme.colorScheme.tertiary
        EstadoPago.FUTURO -> "Vence el ${pago.vence.corta()}" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Tarjeta(alTocar = { abrir(Dialogo.EditarCompromiso(compromiso)) }) {
        FilaMonto(
            compromiso.nombre,
            dinero(compromiso.monto),
            if (compromiso.cuotas == null) "Pago fijo" else "Cuota ${pago.numeroCuota} de ${compromiso.cuotas}",
            categoria = compromiso.categoria,
        )
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = color)
        val alPagar = { abrir(Dialogo.Pagar(pago)) }
        if (pago.estado(hoy) == EstadoPago.FUTURO) {
            FilledTonalButton(onClick = alPagar) { Text("Marcar como pagado") }
        } else {
            Button(onClick = alPagar) { Text("Marcar como pagado") }
        }
    }
}

@Composable
fun Subtitulo(texto: String, accion: String? = null, alTocar: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (accion != null) TextButton(onClick = alTocar) { Text(accion) }
    }
}
