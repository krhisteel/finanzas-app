package cl.finanzas.app.ui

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

val Categoria.icono: ImageVector
    get() = when (this) {
        Categoria.ALIMENTACION -> Icons.Outlined.ShoppingCart
        Categoria.VIVIENDA -> Icons.Outlined.Home
        Categoria.CUENTAS -> Icons.AutoMirrored.Outlined.ReceiptLong
        Categoria.TRANSPORTE -> Icons.Outlined.DirectionsBus
        Categoria.SALUD -> Icons.Outlined.HealthAndSafety
        Categoria.EDUCACION -> Icons.Outlined.School
        Categoria.OCIO -> Icons.Outlined.Movie
        Categoria.ROPA -> Icons.Outlined.Checkroom
        Categoria.SUSCRIPCIONES -> Icons.Outlined.Subscriptions
        Categoria.OTROS_GASTOS -> Icons.Outlined.Category
        Categoria.SUELDO -> Icons.Outlined.Payments
        Categoria.HONORARIOS -> Icons.Outlined.WorkOutline
        Categoria.BECAS -> Icons.Outlined.WorkspacePremium
        Categoria.VENTAS -> Icons.Outlined.Storefront
        Categoria.OTROS_INGRESOS -> Icons.AutoMirrored.Outlined.TrendingUp
    }

val TipoCuenta.icono: ImageVector
    get() = when (this) {
        TipoCuenta.EFECTIVO -> Icons.Outlined.Wallet
        TipoCuenta.BANCO -> Icons.Outlined.AccountBalance
        TipoCuenta.AHORRO -> Icons.Outlined.Savings
        TipoCuenta.CREDITO -> Icons.Outlined.CreditCard
    }
