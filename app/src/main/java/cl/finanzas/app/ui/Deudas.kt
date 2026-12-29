package cl.finanzas.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMade
import androidx.compose.material.icons.outlined.CallReceived
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.AbonoDeuda
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.EstadoDeuda
import cl.finanzas.app.domain.TipoCuenta
import cl.finanzas.app.domain.TipoDeuda
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.pesos
import cl.finanzas.app.domain.resumirDeudas
import java.util.UUID

private val TipoDeuda.titulo get() = if (this == TipoDeuda.DEBO) "Lo que debes" else "Lo que te deben"

/** En Inicio: cuánto se debe y cuánto le deben, si hay algo pendiente. */
fun LazyListScope.resumenDeudas(estado: FinanzasEstado, verDeudas: () -> Unit) {
    val resumen = resumirDeudas(estado.estadoDeudas)
    if (!resumen.hay) return
    val vencidas = estado.estadoDeudas.count { it.vencida(estado.hoy) }
    item(key = "resumen-deudas") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Subtitulo("Deudas", "Ver todas", verDeudas)
            Tarjeta(alTocar = verDeudas) {
                Row(Modifier.fillMaxWidth()) {
                    CifraDeuda("Debes", dinero(resumen.debo), Modifier.weight(1f))
                    CifraDeuda("Te deben", dinero(resumen.meDeben), Modifier.weight(1f))
                }
                if (vencidas > 0) {
                    Text(
                        if (vencidas == 1) "1 deuda vencida" else "$vencidas deudas vencidas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun CifraDeuda(nombre: String, valor: String, modifier: Modifier) {
    Column(modifier) {
        Text(nombre, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.titleLarge)
    }
}

/** La vista Deudas de Plan: lo que se debe, lo que le deben y las ya saldadas. */
fun LazyListScope.deudas(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    val estados = estado.estadoDeudas
    if (estados.isEmpty()) {
        if (!estado.cargando && estado.errorCarga == null) {
            item {
                Vacio(
                    Icons.Outlined.Handshake, "Sin deudas ni préstamos",
                    "Anota lo que le prestaste a alguien o lo que debes, y registra cada pago hasta saldarlo.",
                )
            }
        }
        return
    }
    val resumen = resumirDeudas(estados)
    item(key = "totales") {
        Tarjeta {
            Row(Modifier.fillMaxWidth()) {
                CifraDeuda("Debes", dinero(resumen.debo), Modifier.weight(1f))
                CifraDeuda("Te deben", dinero(resumen.meDeben), Modifier.weight(1f))
            }
        }
    }
    val pendientes = estados.filter { !it.saldada }
    TipoDeuda.entries.forEach { tipo ->
        val delTipo = pendientes.filter { it.deuda.tipo == tipo }
        if (delTipo.isNotEmpty()) {
            item(key = "titulo-$tipo") { Subtitulo(tipo.titulo) }
            items(delTipo, key = { it.deuda.id }) { TarjetaDeuda(it, estado, abrir) }
        }
    }
    val saldadas = estados.filter { it.saldada }
    if (saldadas.isNotEmpty()) {
        item(key = "titulo-saldadas") { Subtitulo("Saldadas") }
        items(saldadas, key = { it.deuda.id }) { saldada ->
            Tarjeta(alTocar = { abrir(Dialogo.EditarDeuda(saldada.deuda)) }) {
                FilaMonto(
                    saldada.deuda.persona, dinero(saldada.deuda.monto),
                    if (saldada.deuda.tipo == TipoDeuda.DEBO) "Pagaste todo" else "Te pagaron todo",
                    icono = saldada.deuda.tipo.icono,
                )
            }
        }
    }
}

private val TipoDeuda.icono get() = if (this == TipoDeuda.DEBO) Icons.Outlined.CallMade else Icons.Outlined.CallReceived

@Composable
private fun TarjetaDeuda(estado: EstadoDeuda, finanzas: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    val deuda = estado.deuda
    Tarjeta(alTocar = { abrir(Dialogo.EditarDeuda(deuda)) }) {
        FilaMonto(
            deuda.persona,
            dinero(estado.pendiente),
            listOfNotNull(
                "de ${dinero(deuda.monto)}",
                deuda.nota.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
            icono = deuda.tipo.icono,
            colorMonto = if (deuda.tipo == TipoDeuda.ME_DEBEN) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Barra(estado.avance)
        val vence = deuda.vence
        val (texto, color) = when {
            estado.vencida(finanzas.hoy) -> "Venció el ${vence!!.corta()}" to MaterialTheme.colorScheme.error
            vence != null -> "Vence el ${vence.corta()}" to MaterialTheme.colorScheme.onSurfaceVariant
            estado.pagado > 0 -> "Van ${dinero(estado.pagado)} pagados" to MaterialTheme.colorScheme.onSurfaceVariant
            else -> "Desde el ${deuda.fecha.corta()}" to MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = color)
        FilledTonalButton(onClick = { abrir(Dialogo.AbonarDeuda(deuda)) }) {
            Text(if (deuda.tipo == TipoDeuda.DEBO) "Registrar un pago" else "Me pagaron")
        }
    }
}

/** Cuentas en las que puede entrar o salir el dinero: no las tarjetas de crédito, salvo la ya elegida. */
private fun cuentasParaDeuda(estado: FinanzasEstado, elegida: String?) =
    estado.cuentasActivas.filter { it.tipo != TipoCuenta.CREDITO || it.id == elegida }

@Composable
fun FormDeuda(actual: Deuda?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    var tipo by rememberSaveable { mutableStateOf(actual?.tipo ?: TipoDeuda.ME_DEBEN) }
    var persona by rememberSaveable { mutableStateOf(actual?.persona.orEmpty()) }
    var monto by rememberSaveable { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var fecha by rememberSaveable { mutableStateOf(actual?.fecha ?: estado.hoy) }
    var conVencimiento by rememberSaveable { mutableStateOf(actual?.vence != null) }
    var vence by rememberSaveable { mutableStateOf(actual?.vence ?: estado.hoy.plusMonths(1)) }
    var nota by rememberSaveable { mutableStateOf(actual?.nota.orEmpty()) }
    var conCuenta by rememberSaveable { mutableStateOf(actual?.cuentaId != null) }
    var cuentaId by rememberSaveable { mutableStateOf(actual?.cuentaId ?: cuentasParaDeuda(estado, null).firstOrNull()?.id) }
    var abonoPorBorrar by rememberSaveable { mutableStateOf<AbonoDeuda?>(null) }
    val estadoActual = estado.estadoDeudas.find { it.deuda.id == actual?.id }
    val pagado = estadoActual?.pagado ?: 0
    val valor = monto.toLongOrNull() ?: 0
    val menorQuePagado = actual != null && valor in 1 until pagado
    val debo = tipo == TipoDeuda.DEBO
    val cuentas = cuentasParaDeuda(estado, cuentaId)

    Formulario(
        titulo = if (actual == null) "Nueva deuda" else "Editar deuda",
        estado = estado,
        valido = persona.isNotBlank() && valor > 0 && !menorQuePagado && (!conVencimiento || !vence.isBefore(fecha)),
        alGuardar = {
            acciones.guardarDeuda(
                Deuda(
                    id, tipo, persona.trim(), valor, fecha, if (conVencimiento) vence else null, nota.trim(),
                    if (conCuenta) cuentaId else null,
                ),
                alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarDeuda(it.id, alCerrar) } },
        avisoBorrar = "Se borrará la deuda con todos sus pagos. Si movieron una cuenta, su saldo vuelve atrás.",
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(TipoDeuda.ME_DEBEN to "Me deben", TipoDeuda.DEBO to "Debo").forEachIndexed { i, (opcion, texto) ->
                SegmentedButton(
                    selected = tipo == opcion,
                    onClick = { tipo = opcion },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(texto) }
            }
        }
        CampoTexto(persona, { persona = it }, if (debo) "¿A quién le debes?" else "¿Quién te debe?", maximo = 60)
        CampoMonto(monto, { monto = it }, if (debo) "Monto que debes" else "Monto que te deben")
        if (menorQuePagado) AvisoError("Ya hay ${pesos(pagado)} pagados: el monto no puede ser menor.")
        CampoFecha(fecha, { fecha = it }, if (debo) "Fecha en que te prestaron" else "Fecha en que prestaste")
        Interruptor("Tiene fecha para pagar", conVencimiento) { conVencimiento = it }
        if (conVencimiento) {
            CampoFecha(vence, { vence = it }, "Fecha límite")
            if (vence.isBefore(fecha)) AvisoError("La fecha límite no puede ser antes del préstamo.")
        }
        if (cuentas.isNotEmpty()) {
            Interruptor(
                if (debo) "El dinero llegó a una de mis cuentas" else "El dinero salió de una de mis cuentas",
                conCuenta,
            ) { conCuenta = it }
            if (conCuenta) {
                CampoCuenta("Cuenta", cuentaId, cuentas) { cuentaId = it.id }
                Text(
                    "Su saldo cambia, pero no cuenta como gasto ni ingreso del mes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        CampoTexto(nota, { nota = it }, "Nota (opcional)", maximo = 200)

        if (estadoActual != null && estadoActual.abonos.isNotEmpty()) {
            Subtitulo("Pagos registrados")
            Tarjeta {
                estadoActual.abonos.forEach { abono ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            FilaMonto(abono.fecha.corta(), dinero(abono.monto), estado.nombresCuentas[abono.cuentaId])
                        }
                        IconButton(onClick = { abonoPorBorrar = abono }, enabled = !estado.guardando) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Borrar pago del ${abono.fecha.corta()}")
                        }
                    }
                }
            }
            Text(
                "Quedan ${pesos(estadoActual.pendiente)} de ${pesos(estadoActual.deuda.monto)}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    abonoPorBorrar?.let { abono ->
        AlertDialog(
            onDismissRequest = { abonoPorBorrar = null },
            title = { Text("¿Borrar este pago?") },
            text = { Text("Se borrará el pago de ${pesos(abono.monto)} del ${abono.fecha.corta()}.") },
            confirmButton = {
                TextButton(onClick = {
                    abonoPorBorrar = null
                    acciones.borrarAbonoDeuda(abono.id) {}
                }) { Text("Sí, borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { abonoPorBorrar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun FormAbonoDeuda(deuda: Deuda, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(null)
    val pendiente = estado.estadoDeudas.find { it.deuda.id == deuda.id }?.pendiente ?: deuda.monto
    var monto by rememberSaveable { mutableStateOf(pendiente.toString()) }
    var fecha by rememberSaveable { mutableStateOf(estado.hoy) }
    var conCuenta by rememberSaveable { mutableStateOf(deuda.cuentaId != null) }
    var cuentaId by rememberSaveable { mutableStateOf(deuda.cuentaId ?: cuentasParaDeuda(estado, null).firstOrNull()?.id) }
    val valor = monto.toLongOrNull() ?: 0
    val excede = valor > pendiente
    val debo = deuda.tipo == TipoDeuda.DEBO
    val cuentas = cuentasParaDeuda(estado, cuentaId)
    Formulario(
        titulo = if (debo) "Pago a ${deuda.persona}" else "Pago de ${deuda.persona}",
        estado = estado,
        valido = valor > 0 && !excede,
        textoGuardar = "Registrar pago",
        alGuardar = {
            acciones.guardarAbonoDeuda(AbonoDeuda(id, deuda.id, valor, fecha, if (conCuenta) cuentaId else null), alCerrar)
        },
        alCerrar = alCerrar,
    ) {
        CampoMonto(monto, { monto = it }, "Monto del pago")
        Text(
            when {
                excede -> "Solo quedan ${pesos(pendiente)} por pagar."
                valor == pendiente -> "Con este pago la deuda queda saldada."
                else -> "Quedan ${pesos(pendiente)}. Después de este pago quedarán ${pesos(pendiente - valor)}."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (excede) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CampoFecha(fecha, { fecha = it })
        if (cuentas.isNotEmpty()) {
            Interruptor(if (debo) "Pagué desde una de mis cuentas" else "Llegó a una de mis cuentas", conCuenta) { conCuenta = it }
            if (conCuenta) CampoCuenta("Cuenta", cuentaId, cuentas) { cuentaId = it.id }
        }
    }
}

@Composable
private fun Interruptor(texto: String, valor: Boolean, alCambiar: (Boolean) -> Unit) {
    // Toda la fila se puede tocar, no solo el interruptor.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = valor, role = Role.Switch, onValueChange = alCambiar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = valor, onCheckedChange = null)
    }
}
