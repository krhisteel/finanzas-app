package cl.finanzas.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Cuenta
import cl.finanzas.app.domain.Deuda
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.TipoCuenta
import cl.finanzas.app.domain.Transferencia
import cl.finanzas.app.domain.cuentaSugerida
import cl.finanzas.app.domain.pesos
import java.io.Serializable
import java.time.YearMonth
import java.time.LocalDate
import java.util.UUID

/** Con null se crea algo nuevo; con un valor, se edita. */
sealed interface Dialogo : Serializable {
    /** Falso si se muestra como un aviso sobre la pantalla actual. */
    val pantallaCompleta: Boolean get() = true

    /** [fecha]: la fecha con que se abre un movimiento nuevo, por ejemplo desde el calendario. */
    data class EditarMovimiento(val actual: Movimiento?, val fecha: LocalDate? = null) : Dialogo
    data class EditarPresupuesto(val actual: Presupuesto?) : Dialogo
    data class EditarMeta(val actual: Meta?) : Dialogo
    data class Abonar(val meta: Meta, val retiro: Boolean) : Dialogo
    data class EditarCompromiso(val actual: Compromiso?) : Dialogo
    data object VerCuentas : Dialogo { private fun readResolve(): Any = VerCuentas }
    data class EditarCuenta(val actual: Cuenta?) : Dialogo
    data class EditarTransferencia(val actual: Transferencia?) : Dialogo
    data object AsignarSinCuenta : Dialogo { private fun readResolve(): Any = AsignarSinCuenta }
    data class Pagar(val pago: ProximoPago) : Dialogo {
        override val pantallaCompleta get() = false
    }
    data object VerPerfil : Dialogo { private fun readResolve(): Any = VerPerfil }
    data object CambiarClave : Dialogo { private fun readResolve(): Any = CambiarClave }
    data object VerCategorias : Dialogo { private fun readResolve(): Any = VerCategorias }
    data class EditarDeuda(val actual: Deuda?) : Dialogo
    data class AbonarDeuda(val deuda: Deuda) : Dialogo
}

@Composable
fun MostrarPantalla(
    dialogo: Dialogo,
    estado: FinanzasEstado,
    acciones: Acciones,
    perfil: Perfil,
    avisos: SnackbarHostState,
    abrir: (Dialogo) -> Unit,
    alCerrar: () -> Unit,
) = when (dialogo) {
    is Dialogo.EditarMovimiento -> FormMovimiento(dialogo.actual, estado, acciones, alCerrar, dialogo.fecha)
    is Dialogo.EditarPresupuesto -> FormPresupuesto(dialogo.actual, estado, acciones, alCerrar)
    is Dialogo.EditarMeta -> FormMeta(dialogo.actual, estado, acciones, alCerrar)
    is Dialogo.Abonar -> FormAbono(dialogo.meta, dialogo.retiro, estado, acciones, alCerrar)
    is Dialogo.EditarCompromiso -> FormCompromiso(dialogo.actual, estado, acciones, alCerrar)
    Dialogo.VerPerfil -> PantallaPerfil(
        perfil, acciones, avisos, { abrir(Dialogo.CambiarClave) }, alCerrar, alVerCategorias = { abrir(Dialogo.VerCategorias) },
    )
    Dialogo.VerCategorias -> PantallaCategorias(estado, acciones, alCerrar = { abrir(Dialogo.VerPerfil) })
    Dialogo.CambiarClave -> PantallaCambiarClave(perfil, alCerrar = { abrir(Dialogo.VerPerfil) })
    Dialogo.VerCuentas -> PantallaCuentas(estado, abrir, alCerrar)
    is Dialogo.EditarCuenta -> FormCuenta(dialogo.actual, estado, acciones) { abrir(Dialogo.VerCuentas) }
    is Dialogo.EditarTransferencia -> FormTransferencia(dialogo.actual, estado, acciones) { abrir(Dialogo.VerCuentas) }
    Dialogo.AsignarSinCuenta -> FormAsignar(estado, acciones) { abrir(Dialogo.VerCuentas) }
    is Dialogo.EditarDeuda -> FormDeuda(dialogo.actual, estado, acciones, alCerrar)
    is Dialogo.AbonarDeuda -> FormAbonoDeuda(dialogo.deuda, estado, acciones, alCerrar)
    is Dialogo.Pagar -> Unit
}

@Composable
fun ConfirmarPago(pago: ProximoPago, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    var cuentaId by rememberSaveable { mutableStateOf(cuentaSugerida(estado.cuentas, estado.historial)?.id) }
    AlertDialog(
        onDismissRequest = { if (!estado.guardando) alCerrar() },
        title = { Text("¿Registrar el pago?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Se anotará un gasto de ${pesos(pago.compromiso.monto)} por ${pago.compromiso.nombre} con fecha de hoy.")
                CampoCuenta("Pagado con", cuentaId, estado.cuentasActivas) { cuentaId = it.id }
                estado.errorOperacion?.let { AvisoError(it) }
            }
        },
        confirmButton = {
            Button(onClick = { acciones.pagar(pago, cuentaId, alCerrar) }, enabled = !estado.guardando) { Text("Registrar") }
        },
        dismissButton = { TextButton(onClick = alCerrar, enabled = !estado.guardando) { Text("Cancelar") } },
    )
}

/** El id se fija al abrir el formulario: si se corta la red y se reintenta, no se crea dos veces. */
@Composable
internal fun idEstable(actual: String?) = rememberSaveable { actual ?: UUID.randomUUID().toString() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormMovimiento(
    actual: Movimiento?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit, fechaInicial: LocalDate? = null,
) {
    val id = idEstable(actual?.id)
    var tipo by rememberSaveable { mutableStateOf(actual?.tipo ?: Tipo.GASTO) }
    var monto by rememberSaveable { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var categoria by rememberSaveable { mutableStateOf(actual?.categoria ?: Categoria.de(Tipo.GASTO).first()) }
    var cuentaId by rememberSaveable {
        mutableStateOf(if (actual != null) actual.cuentaId else cuentaSugerida(estado.cuentas, estado.historial)?.id)
    }
    var descripcion by rememberSaveable { mutableStateOf(actual?.descripcion.orEmpty()) }
    // Al mirar otro mes, lo normal es querer agregar en ese mes.
    var fecha by rememberSaveable {
        mutableStateOf(
            actual?.fecha ?: fechaInicial ?: if (estado.mes == YearMonth.from(estado.hoy)) estado.hoy else estado.mes.atDay(1)
        )
    }
    Formulario(
        titulo = if (actual == null) "Nuevo movimiento" else "Editar movimiento",
        estado = estado,
        valido = monto.isNotEmpty(),
        alGuardar = {
            acciones.guardarMovimiento(
                Movimiento(
                    id, tipo, monto.toLong(), categoria, descripcion.trim(), fecha,
                    actual?.compromisoId, actual?.periodo, cuentaId,
                ),
                alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarMovimiento(it.id, alCerrar) } },
        avisoBorrar = when {
            actual?.compromisoId == null -> "Esta acción no se puede deshacer."
            actual.tipo == Tipo.INGRESO ->
                "Es un ingreso fijo y se volverá a anotar solo. Para que no se anote más, elimina el ingreso fijo en Pagos."
            else -> "Este gasto es un pago programado: si lo eliminas, ese mes volverá a quedar pendiente."
        },
    ) {
        // Lo enlazado a un pago o ingreso fijo conserva su tipo.
        if (actual?.compromisoId == null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(Tipo.GASTO to "Gasto", Tipo.INGRESO to "Ingreso").forEachIndexed { i, (opcion, texto) ->
                    SegmentedButton(
                        selected = tipo == opcion,
                        onClick = {
                            if (tipo != opcion) {
                                tipo = opcion
                                categoria = Categoria.de(opcion).first()
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(texto) }
                }
            }
        }
        if (actual == null) {
            EscanearBoleta(estado.hoy) { boleta ->
                tipo = Tipo.GASTO
                boleta.monto?.let { monto = it.toString() }
                boleta.fecha?.let { fecha = it }
                boleta.comercio?.let { descripcion = it }
                categoria = boleta.categoria ?: if (categoria.tipo == Tipo.GASTO) categoria else Categoria.de(Tipo.GASTO).first()
            }
        }
        CampoMonto(monto, { monto = it })
        CampoCategoria(categoria, tipo, estado, acciones) { categoria = it }
        CampoCuenta(
            "Cuenta", cuentaId, estado.cuentas.filter { !it.archivada || it.id == actual?.cuentaId },
        ) { cuentaId = it.id }
        CampoTexto(descripcion, { descripcion = it }, "Descripción (opcional)")
        CampoFecha(fecha, { fecha = it })
    }
}

@Composable
private fun FormPresupuesto(actual: Presupuesto?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val libres = remember {
        estado.categorias(Tipo.GASTO) - estado.presupuestos.map { it.categoria }.toSet()
    }
    var categoria by rememberSaveable { mutableStateOf(actual?.categoria ?: libres.firstOrNull()) }
    var limite by rememberSaveable { mutableStateOf(actual?.limite?.toString().orEmpty()) }
    val elegida = categoria
    Formulario(
        titulo = if (actual == null) "Nuevo presupuesto" else "Presupuesto de ${actual.categoria.etiqueta}",
        estado = estado,
        valido = limite.isNotEmpty() && elegida != null,
        alGuardar = {
            if (elegida != null) acciones.guardarPresupuesto(Presupuesto(elegida, limite.toLong()), alCerrar)
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarPresupuesto(it.categoria, alCerrar) } },
        avisoBorrar = "Tus gastos no se borran, solo el límite.",
    ) {
        if (elegida == null) {
            Text("Todas las categorías ya tienen presupuesto. Toca uno para cambiarlo.")
        } else {
            if (actual == null) CampoCategoria(elegida, libres) { categoria = it }
            CampoMonto(limite, { limite = it }, "Límite mensual")
        }
    }
}

@Composable
private fun FormMeta(actual: Meta?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    var nombre by rememberSaveable { mutableStateOf(actual?.nombre.orEmpty()) }
    var objetivo by rememberSaveable { mutableStateOf(actual?.objetivo?.toString().orEmpty()) }
    var limite by rememberSaveable { mutableStateOf(actual?.fechaLimite) }
    Formulario(
        titulo = if (actual == null) "Nueva meta" else "Editar meta",
        estado = estado,
        valido = nombre.isNotBlank() && objetivo.isNotEmpty(),
        alGuardar = {
            acciones.guardarMeta(
                Meta(id, nombre.trim(), objetivo.toLong(), actual?.ahorrado ?: 0, limite), alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarMeta(it.id, alCerrar) } },
        avisoBorrar = "Se perderá el registro de lo que llevas ahorrado en esta meta.",
    ) {
        CampoTexto(nombre, { nombre = it }, "Nombre")
        CampoMonto(objetivo, { objetivo = it }, "Monto objetivo")
        CampoFecha(limite, { limite = it }, "Fecha límite (opcional)")
        if (limite != null) TextButton(onClick = { limite = null }) { Text("Quitar fecha límite") }
    }
}

@Composable
private fun FormAbono(
    meta: Meta, retiro: Boolean, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit,
) {
    var monto by rememberSaveable { mutableStateOf("") }
    val valor = monto.toLongOrNull() ?: 0
    val excede = retiro && valor > meta.ahorrado
    Formulario(
        titulo = if (retiro) "Retirar de ${meta.nombre}" else "Abonar a ${meta.nombre}",
        estado = estado,
        valido = valor > 0 && !excede,
        textoGuardar = if (retiro) "Retirar" else "Abonar",
        alGuardar = { acciones.abonarMeta(meta.id, if (retiro) -valor else valor, alCerrar) },
        alCerrar = alCerrar,
    ) {
        CampoMonto(monto, { monto = it })
        Text(
            if (excede) "Solo tienes ${pesos(meta.ahorrado)} en esta meta."
            else "Llevas ${pesos(meta.ahorrado)}. No cambia el saldo del mes."
        )
    }
}

@Composable
private fun FormCompromiso(actual: Compromiso?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    var tipo by rememberSaveable { mutableStateOf(actual?.tipo ?: Tipo.GASTO) }
    val ingreso = tipo == Tipo.INGRESO
    var nombre by rememberSaveable { mutableStateOf(actual?.nombre.orEmpty()) }
    var monto by rememberSaveable { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var categoria by rememberSaveable { mutableStateOf(actual?.categoria ?: Categoria.VIVIENDA) }
    var primerPago by rememberSaveable { mutableStateOf(actual?.primerPago ?: estado.hoy) }
    var cuentaId by rememberSaveable {
        mutableStateOf(actual?.cuentaId ?: estado.cuentasActivas.firstOrNull { it.tipo != TipoCuenta.CREDITO }?.id)
    }
    var enCuotas by rememberSaveable { mutableStateOf(actual?.cuotas != null) }
    var cuotas by rememberSaveable { mutableStateOf(actual?.cuotas?.toString().orEmpty()) }
    val numeroCuotas = cuotas.toIntOrNull()
    val nombreTipo = if (ingreso) "ingreso fijo" else "pago mensual"
    Formulario(
        titulo = if (actual == null) "Nuevo $nombreTipo" else "Editar $nombreTipo",
        estado = estado,
        valido = nombre.isNotBlank() && monto.isNotEmpty() && (!enCuotas || numeroCuotas in 1..MAX_CUOTAS),
        alGuardar = {
            acciones.guardarCompromiso(
                Compromiso(
                    id, nombre.trim(), monto.toLong(), categoria, primerPago,
                    if (enCuotas) numeroCuotas else null,
                    tipo, if (ingreso) cuentaId else null,
                ),
                alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarCompromiso(it.id, alCerrar) } },
        avisoBorrar = if (ingreso) {
            "Dejará de anotarse solo. Los meses ya anotados siguen en tu registro."
        } else "Dejarás de recibir recordatorios. Los pagos ya hechos siguen en tu registro.",
    ) {
        if (actual == null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(Tipo.GASTO to "Pago", Tipo.INGRESO to "Ingreso").forEachIndexed { i, (opcion, texto) ->
                    SegmentedButton(
                        selected = tipo == opcion,
                        onClick = {
                            if (tipo != opcion) {
                                tipo = opcion
                                categoria = if (opcion == Tipo.INGRESO) Categoria.SUELDO else Categoria.VIVIENDA
                                // Lo normal es que el ingreso de este mes ya esté anotado: se parte por el próximo.
                                primerPago = if (opcion == Tipo.INGRESO) estado.hoy.plusMonths(1) else estado.hoy
                                enCuotas = false
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(texto) }
                }
            }
        }
        CampoTexto(nombre, { nombre = it }, if (ingreso) "Nombre (por ejemplo, Sueldo)" else "Nombre")
        CampoMonto(monto, { monto = it }, if (ingreso) "Monto que recibes cada mes" else "Monto de cada mes")
        CampoCategoria(categoria, tipo, estado, acciones) { categoria = it }
        if (ingreso) {
            CampoCuenta(
                "Cuenta donde llega", cuentaId,
                estado.cuentasActivas.filter { it.tipo != TipoCuenta.CREDITO || it.id == cuentaId },
            ) { cuentaId = it.id }
        }
        CampoFecha(primerPago, { primerPago = it }, if (ingreso) "Próxima fecha en que lo recibes" else "Primer vencimiento por pagar")
        if (ingreso) {
            Text(
                if (!primerPago.isAfter(estado.hoy)) {
                    "Como esa fecha ya llegó, se anotará apenas guardes. Si ya lo anotaste este mes, elige la fecha del próximo."
                } else {
                    "Cada mes, ese mismo día, se anota solo en tu registro y te avisamos."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (ingreso) "Dura un número de meses" else "Es una compra en cuotas",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            )
            Switch(checked = enCuotas, onCheckedChange = { enCuotas = it })
        }
        if (enCuotas) {
            OutlinedTextField(
                value = cuotas,
                onValueChange = { texto -> cuotas = texto.filter { it in '0'..'9' }.take(3) },
                label = { Text(if (ingreso) "Meses que lo recibes" else "Cuotas por pagar") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val MAX_CUOTAS = 600
