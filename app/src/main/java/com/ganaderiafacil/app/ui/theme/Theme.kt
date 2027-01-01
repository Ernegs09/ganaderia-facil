package com.ganaderiafacil.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object GanaderiaColors {
    val PurchaseGreen = Color(0xFF14532D)
    val PurchaseGreenLight = Color(0xFFDCFCE7)
    val SaleBlue = Color(0xFF1E3A8A)
    val SaleBlueLight = Color(0xFFDBEAFE)
    val RentalAmber = Color(0xFF92400E)
    val RentalAmberLight = Color(0xFFFEF3C7)
    val InventorySlate = Color(0xFF1E293B)
    val InventorySlateLight = Color(0xFFE2E8F0)

    val SyncGreen = Color(0xFF16A34A)
    val SyncAmber = Color(0xFFD97706)
    val DebtRed = Color(0xFFB91C1C)
    val DebtRedBg = Color(0xFFFEE2E2)
    val ProfitGreen = Color(0xFF15803D)
    val ProfitGreenBg = Color(0xFFDCFCE7)

    val SurfaceBg = Color(0xFFF8FAFC)
    val CardWhite = Color(0xFFFFFFFF)
    val InkPrimary = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF334155)
    val BorderNormal = Color(0xFF94A3B8)
    val BorderHighContrast = Color(0xFF0F172A)
}

@Immutable
data class HandsBusySpecs(
    val isHandsBusy: Boolean,
    val minButtonHeight: Dp,
    val homeButtonHeight: Dp,
    val chipMinHeight: Dp,
    val cardPadding: Dp,
    val sectionSpacing: Dp,
    val borderWidth: Dp,
    val borderColor: Color
)

val LocalHandsBusySpecs = staticCompositionLocalOf {
    HandsBusySpecs(
        isHandsBusy = false,
        minButtonHeight = 56.dp,
        homeButtonHeight = 88.dp,
        chipMinHeight = 44.dp,
        cardPadding = 16.dp,
        sectionSpacing = 14.dp,
        borderWidth = 1.5.dp,
        borderColor = GanaderiaColors.BorderNormal
    )
}

private val HighContrastLightScheme = lightColorScheme(
    primary = GanaderiaColors.PurchaseGreen,
    onPrimary = Color.White,
    primaryContainer = GanaderiaColors.PurchaseGreenLight,
    onPrimaryContainer = GanaderiaColors.InkPrimary,
    secondary = GanaderiaColors.SaleBlue,
    onSecondary = Color.White,
    secondaryContainer = GanaderiaColors.SaleBlueLight,
    onSecondaryContainer = GanaderiaColors.InkPrimary,
    tertiary = GanaderiaColors.RentalAmber,
    onTertiary = Color.White,
    background = GanaderiaColors.SurfaceBg,
    onBackground = GanaderiaColors.InkPrimary,
    surface = GanaderiaColors.CardWhite,
    onSurface = GanaderiaColors.InkPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = GanaderiaColors.InkSecondary,
    outline = GanaderiaColors.BorderNormal,
    error = GanaderiaColors.DebtRed,
    onError = Color.White
)

private fun buildTypography(handsBusy: Boolean): Typography {
    val boost = if (handsBusy) 3f else 0f
    return Typography(
        headlineMedium = TextStyle(
            fontWeight = FontWeight.ExtraBold,
            fontSize = (24f + boost).sp,
            lineHeight = (30f + boost).sp,
            color = GanaderiaColors.InkPrimary
        ),
        titleLarge = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = (21f + boost).sp,
            lineHeight = (27f + boost).sp,
            color = GanaderiaColors.InkPrimary
        ),
        titleMedium = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = (18f + boost).sp,
            lineHeight = (24f + boost).sp,
            color = GanaderiaColors.InkPrimary
        ),
        bodyLarge = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = (17f + boost).sp,
            lineHeight = (23f + boost).sp,
            color = GanaderiaColors.InkPrimary
        ),
        bodyMedium = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = (15f + boost).sp,
            lineHeight = (21f + boost).sp,
            color = GanaderiaColors.InkSecondary
        ),
        labelLarge = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = (16f + boost).sp,
            lineHeight = (20f + boost).sp
        )
    )
}

@Composable
fun GanaderiaTheme(
    handsBusyMode: Boolean,
    content: @Composable () -> Unit
) {
    val specs = if (handsBusyMode) {
        HandsBusySpecs(
            isHandsBusy = true,
            minButtonHeight = 72.dp,
            homeButtonHeight = 108.dp,
            chipMinHeight = 56.dp,
            cardPadding = 18.dp,
            sectionSpacing = 18.dp,
            borderWidth = 2.5.dp,
            borderColor = GanaderiaColors.BorderHighContrast
        )
    } else {
        HandsBusySpecs(
            isHandsBusy = false,
            minButtonHeight = 56.dp,
            homeButtonHeight = 88.dp,
            chipMinHeight = 44.dp,
            cardPadding = 16.dp,
            sectionSpacing = 14.dp,
            borderWidth = 1.5.dp,
            borderColor = GanaderiaColors.BorderNormal
        )
    }

    CompositionLocalProvider(LocalHandsBusySpecs provides specs) {
        MaterialTheme(
            colorScheme = HighContrastLightScheme,
            typography = buildTypography(handsBusyMode),
            content = content
        )
    }
}
