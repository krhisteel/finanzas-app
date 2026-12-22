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

private val Claro = lightColorScheme(
    primary = Color(0xFF0B5D4B), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE8DE), onPrimaryContainer = Color(0xFF05382D),
    secondary = Color(0xFF4B635A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E8DF), onSecondaryContainer = Color(0xFF0A1F18),
    tertiary = Color(0xFF8A5A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B0), onTertiaryContainer = Color(0xFF5C3B00),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFADCD9), onErrorContainer = Color(0xFF7A1610),
    background = Color(0xFFF6F9F7), onBackground = Color(0xFF18201D),
    surface = Color(0xFFF6F9F7), onSurface = Color(0xFF18201D),
    surfaceVariant = Color(0xFFDFE7E3), onSurfaceVariant = Color(0xFF47534E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFECF2EF), surfaceContainerHigh = Color(0xFFE8EFEB),
    surfaceContainerHighest = Color(0xFFDFE7E3),
    outline = Color(0xFF76837D), outlineVariant = Color(0xFFC6D0CB),
)

private val Oscuro = darkColorScheme(
    primary = Color(0xFF8AD6BE), onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF12503F), onPrimaryContainer = Color(0xFFCDE8DE),
    secondary = Color(0xFFB4CCC1), onSecondary = Color(0xFF20352D),
    secondaryContainer = Color(0xFF364B43), onSecondaryContainer = Color(0xFFD5E8DF),
    tertiary = Color(0xFFF2C14E), onTertiary = Color(0xFF432C00),
    tertiaryContainer = Color(0xFF5C3F00), onTertiaryContainer = Color(0xFFFFE3B0),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7A1610), onErrorContainer = Color(0xFFFADCD9),
    background = Color(0xFF101614), onBackground = Color(0xFFDFE5E2),
    surface = Color(0xFF101614), onSurface = Color(0xFFDFE5E2),
    surfaceVariant = Color(0xFF3B4642), onSurfaceVariant = Color(0xFFBBC7C1),
    surfaceContainerLowest = Color(0xFF0B100E), surfaceContainerLow = Color(0xFF1A221F),
    surfaceContainer = Color(0xFF1C2421), surfaceContainerHigh = Color(0xFF26302C),
    surfaceContainerHighest = Color(0xFF313B37),
    outline = Color(0xFF85918B), outlineVariant = Color(0xFF3F4A46),
)

/** Colores que Material no define. Los del gráfico se eligieron para distinguirse también con daltonismo. */
@Immutable
data class ColoresFinanzas(
    val serieIngresos: Color,
    val serieGastos: Color,
    val destacado: Color = Color(0xFF0A3D33),
    val sobreDestacado: Color = Color.White,
    val sobreDestacadoSuave: Color = Color(0xFFB9D6CC),
)

private val ColoresClaro = ColoresFinanzas(serieIngresos = Color(0xFF12805F), serieGastos = Color(0xFFD97706))
private val ColoresOscuro = ColoresFinanzas(serieIngresos = Color(0xFF2FA583), serieGastos = Color(0xFFD07A2A))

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
