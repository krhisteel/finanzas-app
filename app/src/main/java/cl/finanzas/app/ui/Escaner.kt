package cl.finanzas.app.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import cl.finanzas.app.domain.Boleta
import cl.finanzas.app.domain.LineaLeida
import cl.finanzas.app.domain.corta
import cl.finanzas.app.domain.leerBoleta
import cl.finanzas.app.domain.pesos
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Saca el texto de una foto. Se puede cambiar en las pruebas, donde no hay reconocimiento real. */
fun interface LectorTexto {
    suspend fun leer(contexto: Context, foto: Uri): List<LineaLeida>
}

/** Reconocimiento de texto de ML Kit: corre en el teléfono, la foto no sale de él. */
object LectorMlKit : LectorTexto {
    override suspend fun leer(contexto: Context, foto: Uri): List<LineaLeida> {
        val imagen = withContext(Dispatchers.IO) { InputImage.fromFilePath(contexto, foto) }
        val reconocedor = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { continuacion ->
                reconocedor.process(imagen)
                    .addOnSuccessListener { texto ->
                        val lineas = texto.textBlocks.flatMap { it.lines }.map { linea ->
                            val caja = linea.boundingBox
                            LineaLeida(
                                linea.text,
                                caja?.top?.toFloat() ?: 0f,
                                caja?.bottom?.toFloat() ?: 0f,
                                caja?.left?.toFloat() ?: 0f,
                            )
                        }
                        continuacion.resume(lineas.sortedWith(compareBy({ it.arriba }, { it.izquierda })))
                    }
                    .addOnFailureListener { continuacion.resumeWithException(it) }
            }
        } finally {
            reconocedor.close()
        }
    }
}

val LocalLectorTexto = staticCompositionLocalOf<LectorTexto> { LectorMlKit }

/** Botón para llenar el formulario desde la foto de una boleta, con cámara o galería. */
@Composable
fun EscanearBoleta(hoy: LocalDate, alLeer: (Boleta) -> Unit) {
    val contexto = LocalContext.current
    val lector = LocalLectorTexto.current
    val alcance = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var leyendo by remember { mutableStateOf(false) }
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    var bien by rememberSaveable { mutableStateOf(false) }
    val archivo = remember { File(contexto.cacheDir, "boletas/boleta.jpg") }

    fun procesar(foto: Uri, borrarDespues: Boolean) {
        leyendo = true
        aviso = null
        alcance.launch {
            try {
                val boleta = leerBoleta(lector.leer(contexto, foto), hoy)
                if (boleta.vacia) {
                    bien = false
                    aviso = "No pudimos leer la boleta. Prueba con más luz, la boleta estirada y entera en la foto."
                } else {
                    alLeer(boleta)
                    bien = boleta.monto != null
                    aviso = resumenLectura(boleta)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                bien = false
                aviso = "No pudimos abrir la foto. Inténtalo de nuevo."
            } finally {
                leyendo = false
                // La foto ya no se necesita: no se guardan boletas en el teléfono.
                if (borrarDespues) archivo.delete()
            }
        }
    }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (tomada) procesar(Uri.fromFile(archivo), borrarDespues = true)
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { foto ->
        if (foto != null) procesar(foto, borrarDespues = false)
    }

    Box {
        OutlinedButton(
            onClick = { menu = true },
            enabled = !leyendo,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (leyendo) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Leyendo la boleta…")
                } else {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null)
                    Text("Escanear boleta")
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Tomar foto") },
                leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                onClick = {
                    menu = false
                    archivo.parentFile?.mkdirs()
                    camara.launch(FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo))
                },
            )
            DropdownMenuItem(
                text = { Text("Elegir de la galería") },
                leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                onClick = {
                    menu = false
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
        }
    }
    aviso?.let { texto ->
        Surface(
            color = if (bien) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (bien) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(texto, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun resumenLectura(boleta: Boleta): String {
    val partes = listOfNotNull(
        boleta.monto?.let { "total ${pesos(it)}" },
        boleta.fecha?.corta(),
        boleta.comercio,
    )
    val falta = if (boleta.monto == null) " No encontramos el total: escríbelo tú." else ""
    return "Leímos ${partes.joinToString(" · ")}. Revisa los datos antes de guardar.$falta"
}
