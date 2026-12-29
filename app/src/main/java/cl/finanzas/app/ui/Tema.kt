package cl.finanzas.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.finanzas.app.R
import cl.finanzas.app.data.Apariencia

// Rosa pastel: superficies rosadas muy suaves, rosa frambuesa en lo interactivo y ciruela en lo destacado.
private val Claro = lightColorScheme(
    primary = Color(0xFF9C3D63), onPrimary = Color.White,
    primaryContainer = Color(0xFFFBD9E5), onPrimaryContainer = Color(0xFF3F0A22),
    secondary = Color(0xFF725763), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6DDE7), onSecondaryContainer = Color(0xFF2A151E),
    tertiary = Color(0xFF8A5A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B0), onTertiaryContainer = Color(0xFF5C3B00),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFADCD9), onErrorContainer = Color(0xFF7A1610),
    background = Color(0xFFFFF8F9), onBackground = Color(0xFF22191C),
    surface = Color(0xFFFFF8F9), onSurface = Color(0xFF22191C),
    surfaceVariant = Color(0xFFF2DDE3), onSurfaceVariant = Color(0xFF524348),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFBEEF1), surfaceContainerHigh = Color(0xFFF7E8EC),
    surfaceContainerHighest = Color(0xFFF2DDE3),
    outline = Color(0xFF847378), outlineVariant = Color(0xFFD7C1C7),
    inverseSurface = Color(0xFF382E31), inverseOnSurface = Color(0xFFFDEDF0), inversePrimary = Color(0xFFFFB1C8),
)

private val Oscuro = darkColorScheme(
    primary = Color(0xFFFFB1C8), onPrimary = Color(0xFF5E1133),
    primaryContainer = Color(0xFF7B2949), onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFE2BDC9), onSecondary = Color(0xFF422932),
    secondaryContainer = Color(0xFF5A3F49), onSecondaryContainer = Color(0xFFFFD9E3),
    tertiary = Color(0xFFF2C14E), onTertiary = Color(0xFF432C00),
    tertiaryContainer = Color(0xFF5C3F00), onTertiaryContainer = Color(0xFFFFE3B0),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7A1610), onErrorContainer = Color(0xFFFADCD9),
    background = Color(0xFF191113), onBackground = Color(0xFFEFDFE2),
    surface = Color(0xFF191113), onSurface = Color(0xFFEFDFE2),
    surfaceVariant = Color(0xFF524348), onSurfaceVariant = Color(0xFFD7C1C7),
    surfaceContainerLowest = Color(0xFF130C0E), surfaceContainerLow = Color(0xFF22191C),
    surfaceContainer = Color(0xFF261D20), surfaceContainerHigh = Color(0xFF31282A),
    surfaceContainerHighest = Color(0xFF3C3235),
    outline = Color(0xFFA08C91), outlineVariant = Color(0xFF524348),
    inverseSurface = Color(0xFFEFDFE2), inverseOnSurface = Color(0xFF382E31), inversePrimary = Color(0xFF9C3D63),
)

/** Colores que Material no define. Los del gráfico se eligieron para distinguirse también con daltonismo. */
@Immutable
data class ColoresFinanzas(
    val serieIngresos: Color,
    val serieGastos: Color,
    val destacado: Color = Color(0xFF5C1F3C),
    val sobreDestacado: Color = Color.White,
    val sobreDestacadoSuave: Color = Color(0xFFF5C6D6),
)

private val ColoresClaro = ColoresFinanzas(serieIngresos = Color(0xFF3E6FB0), serieGastos = Color(0xFFC2477A))
private val ColoresOscuro = ColoresFinanzas(serieIngresos = Color(0xFF6F9BE0), serieGastos = Color(0xFFE0789E))

val LocalColores = staticCompositionLocalOf { ColoresClaro }

@OptIn(ExperimentalTextApi::class)
private fun manrope(peso: FontWeight) =
    Font(R.font.manrope, peso, variationSettings = FontVariation.Settings(FontVariation.weight(peso.weight)))

private val Manrope = FontFamily(
    manrope(FontWeight.Normal), manrope(FontWeight.Medium), manrope(FontWeight.SemiBold), manrope(FontWeight.Bold),
)

private fun estilo(tamano: Int, linea: Int, peso: FontWeight, espacio: Double = 0.0) = TextStyle(
    fontFamily = Manrope, fontSize = tamano.sp, lineHeight = linea.sp, fontWeight = peso, letterSpacing = espacio.sp,
    fontFeatureSettings = "tnum", // cifras del mismo ancho, para que los montos queden alineados
)

private val Tipografia = Typography(
    displaySmall = estilo(38, 46, FontWeight.Bold, -0.8),
    headlineLarge = estilo(30, 38, FontWeight.Bold, -0.5),
    headlineMedium = estilo(26, 34, FontWeight.Bold, -0.4),
    headlineSmall = estilo(22, 30, FontWeight.Bold, -0.2),
    titleLarge = estilo(20, 28, FontWeight.Bold, -0.2),
    titleMedium = estilo(16, 24, FontWeight.SemiBold),
    titleSmall = estilo(14, 20, FontWeight.SemiBold),
    bodyLarge = estilo(16, 24, FontWeight.Medium),
    bodyMedium = estilo(14, 20, FontWeight.Normal),
    bodySmall = estilo(12, 16, FontWeight.Normal),
    labelLarge = estilo(14, 20, FontWeight.SemiBold),
    labelMedium = estilo(12, 16, FontWeight.SemiBold),
    labelSmall = estilo(11, 16, FontWeight.Medium),
)

private val Formas = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun esOscuro(apariencia: Apariencia) = when (apariencia) {
    Apariencia.SISTEMA -> isSystemInDarkTheme()
    Apariencia.CLARA -> false
    Apariencia.OSCURA -> true
}

@Composable
fun TemaFinanzas(oscuro: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) {
    CompositionLocalProvider(LocalColores provides if (oscuro) ColoresOscuro else ColoresClaro) {
        MaterialTheme(if (oscuro) Oscuro else Claro, Formas, Tipografia, contenido)
    }
}
