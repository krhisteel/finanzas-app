package cl.finanzas.app.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.PedalBike
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import cl.finanzas.app.domain.Categoria
import cl.finanzas.app.domain.TipoCuenta

private val ICONOS_PREDEFINIDAS: Map<Categoria, ImageVector> = mapOf(
    Categoria.ALIMENTACION to Icons.Outlined.ShoppingCart,
    Categoria.VIVIENDA to Icons.Outlined.Home,
    Categoria.CUENTAS to Icons.AutoMirrored.Outlined.ReceiptLong,
    Categoria.TRANSPORTE to Icons.Outlined.DirectionsBus,
    Categoria.SALUD to Icons.Outlined.HealthAndSafety,
    Categoria.EDUCACION to Icons.Outlined.School,
    Categoria.OCIO to Icons.Outlined.Movie,
    Categoria.ROPA to Icons.Outlined.Checkroom,
    Categoria.SUSCRIPCIONES to Icons.Outlined.Subscriptions,
    Categoria.OTROS_GASTOS to Icons.Outlined.Category,
    Categoria.SUELDO to Icons.Outlined.Payments,
    Categoria.HONORARIOS to Icons.Outlined.WorkOutline,
    Categoria.BECAS to Icons.Outlined.WorkspacePremium,
    Categoria.VENTAS to Icons.Outlined.Storefront,
    Categoria.OTROS_INGRESOS to Icons.AutoMirrored.Outlined.TrendingUp,
)

/** Íconos para elegir en una categoría propia. El nombre es lo que se guarda: no renombrar. */
val ICONOS_PROPIOS: List<Pair<String, ImageVector>> = listOf(
    "etiqueta" to Icons.Outlined.Sell,
    "comida" to Icons.Outlined.Restaurant,
    "cafe" to Icons.Outlined.LocalCafe,
    "mascota" to Icons.Outlined.Pets,
    "deporte" to Icons.Outlined.FitnessCenter,
    "bicicleta" to Icons.Outlined.PedalBike,
    "auto" to Icons.Outlined.DirectionsCar,
    "viaje" to Icons.Outlined.Flight,
    "regalo" to Icons.Outlined.CardGiftcard,
    "fiesta" to Icons.Outlined.Celebration,
    "bebe" to Icons.Outlined.ChildCare,
    "belleza" to Icons.Outlined.Spa,
    "salud" to Icons.Outlined.LocalHospital,
    "telefono" to Icons.Outlined.PhoneAndroid,
    "tecnologia" to Icons.Outlined.Computer,
    "juegos" to Icons.Outlined.SportsEsports,
    "musica" to Icons.Outlined.MusicNote,
    "libro" to Icons.Outlined.Book,
    "hogar" to Icons.Outlined.Weekend,
    "plantas" to Icons.Outlined.LocalFlorist,
    "trabajo" to Icons.Outlined.Work,
    "ahorro" to Icons.Outlined.Savings,
    "dinero" to Icons.Outlined.AttachMoney,
    "ayuda" to Icons.Outlined.VolunteerActivism,
)
private val ICONOS_POR_NOMBRE = ICONOS_PROPIOS.toMap()

val Categoria.imagen: ImageVector
    get() = ICONOS_PREDEFINIDAS[this] ?: ICONOS_POR_NOMBRE[icono] ?: Icons.Outlined.Sell

/** Colores para elegir en una categoría propia: fondo y tinta del ícono, en modo claro y oscuro. */
enum class ColorCategoria(val nombre: String, val fondo: Color, val tinta: Color, val fondoOscuro: Color, val tintaOscura: Color) {
    ROSA("rosa", Color(0xFFF9D8E5), Color(0xFF5C1F3C), Color(0xFF5C2A40), Color(0xFFFFD9E5)),
    CORAL("coral", Color(0xFFFFDAD2), Color(0xFF6B2416), Color(0xFF6B3326), Color(0xFFFFDAD2)),
    AMBAR("ambar", Color(0xFFFBE3B0), Color(0xFF5A3F00), Color(0xFF5A4310), Color(0xFFFFE1A6)),
    VERDE("verde", Color(0xFFD3EDC4), Color(0xFF1F4A12), Color(0xFF2E4A24), Color(0xFFCFEFC0)),
    MENTA("menta", Color(0xFFC9EEE4), Color(0xFF0F4A3E), Color(0xFF1F4A40), Color(0xFFC4F0E3)),
    AZUL("azul", Color(0xFFD6E3FF), Color(0xFF17386B), Color(0xFF2A3F66), Color(0xFFD6E3FF)),
    LAVANDA("lavanda", Color(0xFFE8DDFF), Color(0xFF3D2A6B), Color(0xFF45396B), Color(0xFFE8DDFF)),
    GRIS("gris", Color(0xFFE6E0E2), Color(0xFF3F3A3C), Color(0xFF4A4446), Color(0xFFEAE2E4));

    companion object {
        fun de(nombre: String?) = entries.find { it.nombre == nombre }
    }
}

/** Fondo y tinta del ícono de una categoría propia; null para las predefinidas (usan los del tema). */
@Composable
fun Categoria.colores(): Pair<Color, Color>? {
    val color = ColorCategoria.de(color) ?: return null
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (oscuro) color.fondoOscuro to color.tintaOscura else color.fondo to color.tinta
}

val TipoCuenta.icono: ImageVector
    get() = when (this) {
        TipoCuenta.EFECTIVO -> Icons.Outlined.Wallet
        TipoCuenta.BANCO -> Icons.Outlined.AccountBalance
        TipoCuenta.AHORRO -> Icons.Outlined.Savings
        TipoCuenta.CREDITO -> Icons.Outlined.CreditCard
    }
