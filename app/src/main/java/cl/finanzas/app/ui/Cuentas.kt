package cl.finanzas.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.TipoCuenta
import cl.finanzas.app.domain.Transferencia
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.cuentaSugerida
import cl.finanzas.app.domain.patrimonio

/** Lo que se ve en Inicio: el dinero disponible y el saldo de cada cuenta. */
@Composable
fun ResumenCuentas(estado: FinanzasEstado, abrir: (Dialogo) -> Unit) {
    val hayCuentas = estado.cuentasActivas.isNotEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Subtitulo("Mis cuentas", if (hayCuentas) "Administrar" else null) { abrir(Dialogo.VerCuentas) }
        Tarjeta(alTocar = { abrir(Dialogo.VerCuentas) }) {
            if (hayCuentas) {
                estado.cuentasActivas.forEach { FilaCuenta(it) }
            } else {
                Text("¿Cuánto tienes y dónde?", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Agrega tu efectivo, banco o tarjeta para ver el saldo de cada uno.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Agregar cuentas", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun FilaCuenta(cuenta: Cuenta, modifier: Modifier = Modifier) {
    val debe = cuenta.tipo == TipoCuenta.CREDITO && cuenta.saldo < 0
    FilaMonto(
        titulo = cuenta.nombre,
        detalle = if (debe) "Tarjeta · por pagar" else cuenta.tipo.etiqueta,
        monto = dinero(cuenta.saldo),
        icono = cuenta.tipo.icono,
        colorMonto = if (cuenta.saldo < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(vertical = 4.dp),
    )
}

@Composable
fun PantallaCuentas(estado: FinanzasEstado, abrir: (Dialogo) -> Unit, alCerrar: () -> Unit) {
    val activas = estado.cuentasActivas
    PantallaSecundaria(
        "Mis cuentas", alCerrar,
        pie = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (activas.size >= 2) {
                    OutlinedButton(
                        onClick = { abrir(Dialogo.EditarTransferencia(null)) },
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) { Text("Transferir") }
                }
                Button(
                    onClick = { abrir(Dialogo.EditarCuenta(null)) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Nueva cuenta") }
            }
        },
    ) {
        estado.errorCarga?.let { AvisoError(it) }
        if (estado.cuentas.isEmpty()) {
            if (!estado.cargando && estado.errorCarga == null) {
                Vacio(
                    Icons.Outlined.AccountBalance, "Aún no tienes cuentas",
                    "Crea una por cada lugar donde tienes dinero: tu billetera, tu banco o tu tarjeta.",
                )
            }
            return@PantallaSecundaria
        }
        val total = patrimonio(estado.cuentas)
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Disponible", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dinero(total.disponible), style = MaterialTheme.typography.headlineMedium)
            }
            if (total.deuda > 0) {
                Column(Modifier.weight(1f)) {
                    Text("Deuda en tarjetas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(dinero(total.deuda), style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        if (activas.isNotEmpty()) ListaCuentas(activas, abrir)

        if (estado.sinCuenta > 0 && activas.isNotEmpty()) {
            Tarjeta {
                FilaMonto("Movimientos sin cuenta", "${estado.sinCuenta}", icono = Icons.AutoMirrored.Outlined.HelpOutline)
                Text(
                    "No están sumados en ningún saldo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { abrir(Dialogo.AsignarSinCuenta) }) { Text("Asignar a una cuenta") }
            }
        }
        if (estado.transferencias.isNotEmpty()) {
            Subtitulo("Transferencias recientes")
            Tarjeta {
                estado.transferencias.forEach {
                    FilaMonto(
                        "${estado.nombresCuentas[it.origenId]} → ${estado.nombresCuentas[it.destinoId]}",
                        dinero(it.monto), it.fecha.corta(), icono = Icons.Outlined.SyncAlt,
                        modifier = Modifier.clickable { abrir(Dialogo.EditarTransferencia(it)) }.padding(vertical = 4.dp),
                    )
                }
            }
        }
        val archivadas = estado.cuentas.filter { it.archivada }
        if (archivadas.isNotEmpty()) {
            Subtitulo("Archivadas")
            ListaCuentas(archivadas, abrir)
        }
    }
}

@Composable
private fun ListaCuentas(cuentas: List<Cuenta>, abrir: (Dialogo) -> Unit) = Tarjeta {
    cuentas.forEach { FilaCuenta(it, Modifier.clickable { abrir(Dialogo.EditarCuenta(it)) }) }
}

@Composable
fun FormCuenta(actual: Cuenta?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    var nombre by rememberSaveable { mutableStateOf(actual?.nombre.orEmpty()) }
    var tipo by rememberSaveable { mutableStateOf(actual?.tipo ?: TipoCuenta.BANCO) }
    val credito = tipo == TipoCuenta.CREDITO
    val signo = if (credito) -1 else 1
    // El campo no admite signo: un saldo contrario al habitual se deja en blanco y solo cambia si se escribe otro.
    val previo = actual?.let { if (it.saldo * signo >= 0) (it.saldo * signo).toString() else "" }.orEmpty()
    var saldo by rememberSaveable { mutableStateOf(previo) }

    fun resultado(): Cuenta {
        val base = actual ?: Cuenta(id, "", tipo, 0, 0)
        val cuenta = base.copy(nombre = nombre.trim())
        return if (saldo == previo) cuenta else cuenta.conSaldo((saldo.toLongOrNull() ?: 0) * signo)
    }

    Formulario(
        titulo = if (actual == null) "Nueva cuenta" else "Editar cuenta",
        estado = estado,
        valido = nombre.isNotBlank(),
        alGuardar = { acciones.guardarCuenta(resultado(), alCerrar) },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarCuenta(it.id, alCerrar) } },
        avisoBorrar = "Solo se puede eliminar una cuenta sin movimientos. Si ya la usaste, archívala.",
        accionExtra = {
            if (actual != null) {
                TextButton(
                    onClick = { acciones.guardarCuenta(actual.copy(archivada = !actual.archivada), alCerrar) },
                    enabled = !estado.guardando,
                ) { Text(if (actual.archivada) "Reactivar" else "Archivar") }
            }
        },
    ) {
        if (actual == null) {
            CampoOpciones("Tipo", tipo, TipoCuenta.entries, { it.etiqueta }, { it.icono }) { tipo = it }
        }
        CampoTexto(nombre, { nombre = it }, "Nombre", maximo = 40)
        CampoMonto(saldo, { saldo = it }, if (credito) "Deuda actual" else "Saldo actual", permitirCero = true)
        Text(
            when {
                actual != null && previo.isEmpty() ->
                    "Hoy tiene ${dinero(actual.saldo)}. Escribe un monto solo si quieres corregirlo."
                credito -> "Lo que debes hoy. Cuando pagues la tarjeta, regístralo como una transferencia desde tu banco."
                else -> "Lo que hay hoy en esta cuenta. Corregirlo no crea un ingreso ni un gasto."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FormTransferencia(actual: Transferencia?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    val opciones = estado.cuentas.filter { !it.archivada || it.id == actual?.origenId || it.id == actual?.destinoId }
    var origen by rememberSaveable {
        mutableStateOf(actual?.origenId ?: cuentaSugerida(estado.cuentas, estado.historial)?.id)
    }
    var destino by rememberSaveable { mutableStateOf(actual?.destinoId) }
    var monto by rememberSaveable { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var fecha by rememberSaveable { mutableStateOf(actual?.fecha ?: estado.hoy) }
    val desde = origen
    val hacia = destino
    Formulario(
        titulo = if (actual == null) "Transferir" else "Editar transferencia",
        estado = estado,
        valido = monto.isNotEmpty() && desde != null && hacia != null && desde != hacia,
        alGuardar = {
            if (desde != null && hacia != null) {
                acciones.guardarTransferencia(Transferencia(id, desde, hacia, monto.toLong(), fecha), alCerrar)
            }
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarTransferencia(it.id, alCerrar) } },
        avisoBorrar = "El dinero volverá a la cuenta de origen.",
    ) {
        CampoMonto(monto, { monto = it })
        CampoCuenta("Desde", origen, opciones) {
            origen = it.id
            if (destino == it.id) destino = null
        }
        CampoCuenta("Hacia", destino, opciones.filter { it.id != origen }) { destino = it.id }
        CampoFecha(fecha, { fecha = it })
        Text(
            "Mover dinero entre tus cuentas no cuenta como ingreso ni gasto.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FormAsignar(estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    var cuentaId by rememberSaveable { mutableStateOf(estado.cuentasActivas.singleOrNull()?.id) }
    Formulario(
        titulo = "Asignar movimientos",
        estado = estado,
        valido = cuentaId != null,
        textoGuardar = "Asignar",
        alGuardar = { cuentaId?.let { acciones.asignarSinCuenta(it, alCerrar) } },
        alCerrar = alCerrar,
    ) {
        CampoCuenta("Cuenta", cuentaId, estado.cuentasActivas) { cuentaId = it.id }
        Text(
            "Los ${estado.sinCuenta} movimientos sin cuenta pasarán a la que elijas y cambiarán su saldo. " +
                "Si después no coincide con el real, corrígelo editando la cuenta.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
