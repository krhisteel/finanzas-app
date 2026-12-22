package cl.finanzas.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.EstadoPago
import cl.finanzas.app.domain.EstadoPresupuesto
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.UsoPresupuesto
import cl.finanzas.app.domain.ahorroMensualNecesario
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.gastosPorCategoria
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.proximosPagos
import cl.finanzas.app.domain.resumir
import cl.finanzas.app.domain.usoPresupuestos
import java.time.LocalDate

fun LazyListScope.inicio(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    item { TarjetaSaldo(estado) }

    val porPagar = proximosPagos(estado.compromisos, estado.pagos)
        .filter { it.estado(estado.hoy) != EstadoPago.FUTURO }
    if (porPagar.isNotEmpty()) {
        item { Subtitulo("Por pagar") }
        items(porPagar, key = { it.compromiso.id }) { TarjetaPago(it, estado.hoy, abrir) }
    }

    val alertas = usoPresupuestos(estado.presupuestos, estado.movimientos)
        .filter { it.estado != EstadoPresupuesto.BIEN }
    if (alertas.isNotEmpty()) {
        item { Subtitulo("Presupuestos al límite") }
        items(alertas, key = { it.presupuesto.categoria }) { TarjetaPresupuesto(it, abrir) }
    }

    val gastos = gastosPorCategoria(estado.movimientos)
    if (gastos.isNotEmpty()) {
        item { Subtitulo("En qué gastaste") }
        item {
            Tarjeta {
                val total = gastos.sumOf { it.second }
                gastos.forEach { (categoria, monto) ->
                    FilaMonto(categoria.etiqueta, pesos(monto), "${monto * 100 / total}% del total")
                }
            }
        }
    } else if (estado.movimientos.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item { Vacio("Aún no hay movimientos este mes", "Agrega tu primer ingreso o gasto con el botón de abajo.") }
    }
}

@Composable
private fun TarjetaSaldo(estado: FinanzasEstado) {
    val resumen = resumir(estado.movimientos)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Saldo del mes")
            Text(pesos(resumen.saldo), style = MaterialTheme.typography.displaySmall)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Ingresos", style = MaterialTheme.typography.bodyMedium)
                    Text(pesos(resumen.ingresos), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text("Gastos", style = MaterialTheme.typography.bodyMedium)
                    Text(pesos(resumen.gastos), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

fun LazyListScope.movimientos(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.movimientos.isEmpty()) {
        if (!estado.cargando && estado.errorCarga == null) {
            item { Vacio("Sin movimientos este mes", "Aquí verás tus ingresos y gastos, día por día.") }
        }
        return
    }
    estado.movimientos.groupBy { it.fecha }.forEach { (fecha, delDia) ->
        item(key = fecha.toString()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Subtitulo(if (fecha == estado.hoy) "Hoy" else fecha.corta())
                Tarjeta {
                    delDia.forEach { movimiento ->
                        FilaMovimiento(movimiento) { abrir(Dialogo.EditarMovimiento(movimiento)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaMovimiento(movimiento: Movimiento, alTocar: () -> Unit) {
    val ingreso = movimiento.tipo == Tipo.INGRESO
    val conTexto = movimiento.descripcion.isNotBlank()
    FilaMonto(
        titulo = if (conTexto) movimiento.descripcion else movimiento.categoria.etiqueta,
        detalle = if (conTexto) movimiento.categoria.etiqueta else null,
        monto = if (ingreso) "+${pesos(movimiento.monto)}" else pesos(-movimiento.monto),
        colorMonto = if (ingreso) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clickable(onClick = alTocar).padding(vertical = 8.dp),
    )
}

fun LazyListScope.presupuestos(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.presupuestos.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item {
            Vacio("Sin presupuestos", "Define cuánto quieres gastar al mes en una categoría y te avisamos al llegar al ${UsoPresupuesto.PORCENTAJE_AVISO}%.")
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
            pesos(uso.gastado),
            "Límite ${pesos(uso.presupuesto.limite)}",
        )
        Barra(uso.fraccion, color)
        Text(
            if (uso.disponible >= 0) "Quedan ${pesos(uso.disponible)}" else "Superado por ${pesos(-uso.disponible)}",
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}

fun LazyListScope.metas(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    if (estado.metas.isEmpty() && !estado.cargando && estado.errorCarga == null) {
        item { Vacio("Sin metas de ahorro", "Crea una meta, como un viaje o un fondo de emergencia, y anota tus abonos.") }
    }
    items(estado.metas, key = { it.id }) { meta ->
        Tarjeta(alTocar = { abrir(Dialogo.EditarMeta(meta)) }) {
            FilaMonto(
                meta.nombre,
                pesos(meta.ahorrado),
                "de ${pesos(meta.objetivo)}" + (meta.fechaLimite?.let { " · ${it.corta()}" } ?: ""),
            )
            Barra(meta.ahorrado.toFloat() / meta.objetivo)
            val mensual = ahorroMensualNecesario(meta, estado.hoy)
            val texto = when {
                meta.ahorrado >= meta.objetivo -> "¡Meta cumplida!"
                mensual != null -> "Ahorra ${pesos(mensual)} al mes para llegar a tiempo"
                else -> "Faltan ${pesos(meta.objetivo - meta.ahorrado)}"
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
        item { Vacio("Sin pagos programados", "Agrega tu arriendo, suscripciones o compras en cuotas y te recordamos antes de que venzan.") }
    }
    val pendientes = proximosPagos(estado.compromisos, estado.pagos)
    items(pendientes, key = { it.compromiso.id }) { TarjetaPago(it, estado.hoy, abrir) }

    val conPendientes = pendientes.map { it.compromiso.id }.toSet()
    val terminados = estado.compromisos.filter { it.id !in conPendientes }
    if (terminados.isNotEmpty()) {
        item { Subtitulo("Terminados de pagar") }
        items(terminados, key = { it.id }) {
            Tarjeta(alTocar = { abrir(Dialogo.EditarCompromiso(it)) }) {
                FilaMonto(it.nombre, pesos(it.monto), "${it.cuotas} de ${it.cuotas} cuotas")
            }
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
            pesos(compromiso.monto),
            if (compromiso.cuotas == null) "Pago fijo" else "Cuota ${pago.numeroCuota} de ${compromiso.cuotas}",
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
private fun Subtitulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}
