package cl.finanzas.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CallMade
import androidx.compose.material.icons.outlined.CallReceived
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.ESPANOL
import cl.finanzas.app.domain.EventoCalendario
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.TipoEvento
import cl.finanzas.app.domain.eventosDelMes
import cl.finanzas.app.domain.montoCorto
import cl.finanzas.app.domain.semanasDelMes
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DIAS_SEMANA = listOf("L", "M", "M", "J", "V", "S", "D")
private val TITULO_DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ESPANOL)

/** El día que se muestra al abrir el mes: hoy si cae en él, si no el primero. */
fun diaInicial(estado: FinanzasEstado): LocalDate =
    if (java.time.YearMonth.from(estado.hoy) == estado.mes) estado.hoy else estado.mes.atDay(1)

/** Calendario del mes con lo anotado y lo que vence, y el detalle del día elegido. */
fun LazyListScope.calendario(
    estado: FinanzasEstado,
    elegido: LocalDate,
    alElegir: (LocalDate) -> Unit,
    abrir: (Dialogo) -> Unit,
) {
    val porDia = estado.movimientos.groupBy { it.fecha }
    val eventos = eventosDelMes(estado.compromisos, estado.pagos, estado.estadoDeudas, estado.mes).groupBy { it.fecha }
    val dia = elegido.takeIf { java.time.YearMonth.from(it) == estado.mes } ?: diaInicial(estado)

    item(key = "calendario") {
        Tarjeta {
            Row(Modifier.fillMaxWidth()) {
                DIAS_SEMANA.forEach { nombre ->
                    Text(
                        nombre, Modifier.weight(1f).padding(bottom = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            semanasDelMes(estado.mes).forEach { semana ->
                Row(Modifier.fillMaxWidth()) {
                    semana.forEach { fecha ->
                        Box(Modifier.weight(1f)) {
                            if (fecha != null) {
                                CeldaDia(fecha, porDia[fecha].orEmpty(), eventos[fecha].orEmpty(), fecha == dia, fecha == estado.hoy) {
                                    alElegir(fecha)
                                }
                            }
                        }
                    }
                }
            }
            Leyenda()
        }
    }

    item(key = "detalle-$dia") { DetalleDia(dia, porDia[dia].orEmpty(), eventos[dia].orEmpty(), estado, abrir) }
}

@Composable
private fun CeldaDia(
    fecha: LocalDate,
    movimientos: List<Movimiento>,
    eventos: List<EventoCalendario>,
    elegido: Boolean,
    hoy: Boolean,
    alTocar: () -> Unit,
) {
    val colores = LocalColores.current
    val ingresos = movimientos.filter { it.tipo == Tipo.INGRESO }.sumOf { it.monto }
    val gastos = movimientos.filter { it.tipo == Tipo.GASTO }.sumOf { it.monto }
    val fondo by animateColorAsState(
        if (elegido) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, label = "dia",
    )
    val descripcion = buildList {
        add(fecha.format(TITULO_DIA))
        if (ingresos > 0) add("ingresos ${dinero(ingresos)}")
        if (gastos > 0) add("gastos ${dinero(gastos)}")
        if (eventos.isNotEmpty()) add(if (eventos.size == 1) "1 pago por venir" else "${eventos.size} pagos por venir")
    }.joinToString(", ")
    val ocultos = LocalOcultarMontos.current
    Column(
        Modifier
            .padding(2.dp)
            .fillMaxWidth()
            .height(52.dp)
            .background(fondo, MaterialTheme.shapes.small)
            .then(if (hoy && !elegido) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
            .selectable(selected = elegido, onClick = alTocar)
            .clearAndSetSemantics {
                contentDescription = descripcion
                role = Role.Tab
                selected = elegido
                onClick { alTocar(); true }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            fecha.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (hoy || elegido) FontWeight.Bold else FontWeight.Normal,
            color = if (elegido) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(6.dp)) {
            if (ingresos > 0) Punto(colores.serieIngresos)
            if (gastos > 0) Punto(colores.serieGastos)
            if (eventos.isNotEmpty()) Anillo()
        }
        if (gastos > 0 && !ocultos) {
            Text(
                montoCorto(gastos),
                style = MaterialTheme.typography.labelSmall,
                color = if (elegido) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Punto(color: Color) = Box(Modifier.size(6.dp).background(color, CircleShape))

@Composable
private fun Anillo() = Box(Modifier.size(6.dp).border(1.5.dp, MaterialTheme.colorScheme.tertiary, CircleShape))

@Composable
private fun Leyenda() {
    val colores = LocalColores.current
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ElementoLeyenda("Ingresos") { Punto(colores.serieIngresos) }
        ElementoLeyenda("Gastos") { Punto(colores.serieGastos) }
        ElementoLeyenda("Por venir") { Anillo() }
    }
}

@Composable
private fun ElementoLeyenda(nombre: String, marca: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        marca()
        Text(nombre, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DetalleDia(
    dia: LocalDate,
    movimientos: List<Movimiento>,
    eventos: List<EventoCalendario>,
    estado: FinanzasEstado,
    abrir: (Dialogo) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Subtitulo(
            when (dia) {
                estado.hoy -> "Hoy"
                estado.hoy.minusDays(1) -> "Ayer"
                estado.hoy.plusDays(1) -> "Mañana"
                else -> dia.format(TITULO_DIA).replaceFirstChar { it.titlecase(ESPANOL) }
            }
        )
        if (movimientos.isEmpty() && eventos.isEmpty()) {
            Text(
                "Sin movimientos este día.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (movimientos.isNotEmpty()) {
            val ingresos = movimientos.filter { it.tipo == Tipo.INGRESO }.sumOf { it.monto }
            val gastos = movimientos.filter { it.tipo == Tipo.GASTO }.sumOf { it.monto }
            Text(
                listOfNotNull(
                    "Ingresos ${dinero(ingresos)}".takeIf { ingresos > 0 },
                    "Gastos ${dinero(gastos)}".takeIf { gastos > 0 },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Tarjeta {
                movimientos.forEach { movimiento ->
                    FilaMovimiento(movimiento, estado.nombresCuentas[movimiento.cuentaId]) {
                        abrir(Dialogo.EditarMovimiento(movimiento))
                    }
                }
            }
        }
        if (eventos.isNotEmpty()) {
            Text("Por venir", style = MaterialTheme.typography.titleSmall)
            Tarjeta {
                eventos.forEach { evento -> FilaEvento(evento, estado, abrir) }
            }
        }
        FilledTonalButton(onClick = { abrir(Dialogo.EditarMovimiento(null, dia)) }) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(18.dp))
            Text("Agregar movimiento este día", Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun FilaEvento(evento: EventoCalendario, estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    val vencido = evento.fecha.isBefore(estado.hoy)
    val (detalle, icono) = when (evento.tipo) {
        TipoEvento.PAGO -> (if (vencido) "Pago vencido" else "Pago fijo por pagar") to Icons.Outlined.EventRepeat
        TipoEvento.INGRESO_FIJO -> "Ingreso fijo: se anota solo" to Icons.Outlined.Payments
        TipoEvento.DEUDA_DEBO -> "Vence lo que le debes" to Icons.Outlined.CallMade
        TipoEvento.DEUDA_ME_DEBEN -> "Vence lo que te debe" to Icons.Outlined.CallReceived
    }
    val ingreso = evento.tipo == TipoEvento.INGRESO_FIJO || evento.tipo == TipoEvento.DEUDA_ME_DEBEN
    FilaMonto(
        evento.titulo,
        if (ingreso) "+${dinero(evento.monto)}" else dinero(evento.monto),
        detalle,
        icono = icono,
        colorMonto = when {
            vencido && !ingreso -> MaterialTheme.colorScheme.error
            ingreso -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.selectable(selected = false) {
            evento.compromiso?.let { abrir(Dialogo.EditarCompromiso(it)) }
            evento.deuda?.let { abrir(Dialogo.EditarDeuda(it)) }
        }.padding(vertical = 4.dp),
    )
}
