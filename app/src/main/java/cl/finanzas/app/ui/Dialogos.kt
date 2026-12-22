package cl.finanzas.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.Compromiso
import cl.finanzas.app.domain.Meta
import cl.finanzas.app.domain.Movimiento
import cl.finanzas.app.domain.Presupuesto
import cl.finanzas.app.domain.ProximoPago
import cl.finanzas.app.domain.Tipo
import cl.finanzas.app.domain.pesos
import java.time.YearMonth
import java.util.UUID

/** Con null se crea algo nuevo; con un valor, se edita. */
sealed interface Dialogo {
    data class EditarMovimiento(val actual: Movimiento?) : Dialogo
    data class EditarPresupuesto(val actual: Presupuesto?) : Dialogo
    data class EditarMeta(val actual: Meta?) : Dialogo
    data class Abonar(val meta: Meta, val retiro: Boolean) : Dialogo
    data class EditarCompromiso(val actual: Compromiso?) : Dialogo
    data class Pagar(val pago: ProximoPago) : Dialogo
}

@Composable
fun MostrarDialogo(dialogo: Dialogo, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) =
    when (dialogo) {
        is Dialogo.EditarMovimiento -> FormMovimiento(dialogo.actual, estado, acciones, alCerrar)
        is Dialogo.EditarPresupuesto -> FormPresupuesto(dialogo.actual, estado, acciones, alCerrar)
        is Dialogo.EditarMeta -> FormMeta(dialogo.actual, estado, acciones, alCerrar)
        is Dialogo.Abonar -> FormAbono(dialogo.meta, dialogo.retiro, estado, acciones, alCerrar)
        is Dialogo.EditarCompromiso -> FormCompromiso(dialogo.actual, estado, acciones, alCerrar)
        is Dialogo.Pagar -> Formulario(
            titulo = "¿Registrar el pago?",
            estado = estado,
            valido = true,
            textoGuardar = "Pagado",
            alGuardar = { acciones.pagar(dialogo.pago, alCerrar) },
            alCerrar = alCerrar,
        ) {
            val compromiso = dialogo.pago.compromiso
            Text("Se anotará un gasto de ${pesos(compromiso.monto)} por ${compromiso.nombre} con fecha de hoy.")
        }
    }

/** El id se fija al abrir el formulario: si se corta la red y se reintenta, no se crea dos veces. */
@Composable
private fun idEstable(actual: String?) = remember { actual ?: UUID.randomUUID().toString() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormMovimiento(actual: Movimiento?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val id = idEstable(actual?.id)
    var tipo by remember { mutableStateOf(actual?.tipo ?: Tipo.GASTO) }
    var monto by remember { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var categoria by remember { mutableStateOf(actual?.categoria ?: Categoria.de(Tipo.GASTO).first()) }
    var descripcion by remember { mutableStateOf(actual?.descripcion.orEmpty()) }
    // Al mirar otro mes, lo normal es querer agregar en ese mes.
    var fecha by remember {
        mutableStateOf(
            actual?.fecha ?: if (estado.mes == YearMonth.from(estado.hoy)) estado.hoy else estado.mes.atDay(1)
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
                    actual?.compromisoId, actual?.periodo,
                ),
                alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarMovimiento(it.id, alCerrar) } },
        avisoBorrar = if (actual?.compromisoId != null) {
            "Este gasto es un pago programado: si lo eliminas, ese mes volverá a quedar pendiente."
        } else "Esta acción no se puede deshacer.",
    ) {
        // El pago de un compromiso siempre es un gasto.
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
        CampoMonto(monto, { monto = it })
        CampoCategoria(categoria, Categoria.de(tipo)) { categoria = it }
        CampoTexto(descripcion, { descripcion = it }, "Descripción (opcional)")
        CampoFecha(fecha, { fecha = it })
    }
}

@Composable
private fun FormPresupuesto(actual: Presupuesto?, estado: FinanzasEstado, acciones: Acciones, alCerrar: () -> Unit) {
    val libres = remember {
        Categoria.de(Tipo.GASTO) - estado.presupuestos.map { it.categoria }.toSet()
    }
    var categoria by remember { mutableStateOf(actual?.categoria ?: libres.firstOrNull()) }
    var limite by remember { mutableStateOf(actual?.limite?.toString().orEmpty()) }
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
    var nombre by remember { mutableStateOf(actual?.nombre.orEmpty()) }
    var objetivo by remember { mutableStateOf(actual?.objetivo?.toString().orEmpty()) }
    var limite by remember { mutableStateOf(actual?.fechaLimite) }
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
    var monto by remember { mutableStateOf("") }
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
    var nombre by remember { mutableStateOf(actual?.nombre.orEmpty()) }
    var monto by remember { mutableStateOf(actual?.monto?.toString().orEmpty()) }
    var categoria by remember { mutableStateOf(actual?.categoria ?: Categoria.VIVIENDA) }
    var primerPago by remember { mutableStateOf(actual?.primerPago ?: estado.hoy) }
    var enCuotas by remember { mutableStateOf(actual?.cuotas != null) }
    var cuotas by remember { mutableStateOf(actual?.cuotas?.toString().orEmpty()) }
    val numeroCuotas = cuotas.toIntOrNull()
    Formulario(
        titulo = if (actual == null) "Nuevo pago mensual" else "Editar pago mensual",
        estado = estado,
        valido = nombre.isNotBlank() && monto.isNotEmpty() && (!enCuotas || numeroCuotas in 1..MAX_CUOTAS),
        alGuardar = {
            acciones.guardarCompromiso(
                Compromiso(
                    id, nombre.trim(), monto.toLong(), categoria, primerPago,
                    if (enCuotas) numeroCuotas else null,
                ),
                alCerrar,
            )
        },
        alCerrar = alCerrar,
        alBorrar = actual?.let { { acciones.borrarCompromiso(it.id, alCerrar) } },
        avisoBorrar = "Dejarás de recibir recordatorios. Los pagos ya hechos siguen en tu registro.",
    ) {
        CampoTexto(nombre, { nombre = it }, "Nombre")
        CampoMonto(monto, { monto = it }, "Monto de cada mes")
        CampoCategoria(categoria, Categoria.de(Tipo.GASTO)) { categoria = it }
        CampoFecha(primerPago, { primerPago = it }, "Primer vencimiento por pagar")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Es una compra en cuotas", Modifier.weight(1f))
            Switch(checked = enCuotas, onCheckedChange = { enCuotas = it })
        }
        if (enCuotas) {
            OutlinedTextField(
                value = cuotas,
                onValueChange = { texto -> cuotas = texto.filter { it in '0'..'9' }.take(3) },
                label = { Text("Cuotas por pagar") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val MAX_CUOTAS = 600
