package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RokadSemanticColors(
    val jama: Color,
    val jamaTint: Color,
    val jamaBorder: Color,
    val naam: Color,
    val naamTint: Color,
    val naamBorder: Color,
    val amber: Color,
    val amberTint: Color,
    val amberBorder: Color,
    val border: Color,
    val rowAlt: Color,
    val navyHeader: Color,
    val syncGreen: Color,
    val whatsApp: Color
)

val LocalRokadColors = staticCompositionLocalOf {
    RokadSemanticColors(
        jama = JamaEmerald,
        jamaTint = JamaEmeraldTint,
        jamaBorder = JamaEmeraldBorder,
        naam = NaamCrimson,
        naamTint = NaamCrimsonTint,
        naamBorder = NaamCrimsonBorder,
        amber = AlertAmber,
        amberTint = AlertAmberTint,
        amberBorder = AlertAmberBorder,
        border = BorderHairline,
        rowAlt = SurfaceRowAlt,
        navyHeader = MunimNavy,
        syncGreen = SyncOnlineGreen,
        whatsApp = WhatsAppGreen
    )
}

// Bespoke Daylight-First High-Contrast Color Scheme (NO Material 3 Dynamic Color)
private val DaylightFintechScheme = lightColorScheme(
    primary = MunimNavy,
    onPrimary = Color.White,
    primaryContainer = SurfaceMuted,
    onPrimaryContainer = InkSlate,
    secondary = JamaEmerald,
    onSecondary = Color.White,
    secondaryContainer = JamaEmeraldTint,
    onSecondaryContainer = JamaEmerald,
    tertiary = AlertAmber,
    onTertiary = Color.White,
    tertiaryContainer = AlertAmberTint,
    onTertiaryContainer = AlertAmber,
    background = AppBackground,
    onBackground = InkSlate,
    surface = SurfaceWhite,
    onSurface = InkSlate,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = MutedSlate,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = NaamCrimson,
    onError = Color.White,
    errorContainer = NaamCrimsonTint,
    onErrorContainer = NaamCrimson
)

// Sharp utilitarian geometry: 6.dp buttons/inputs, 8.dp cards, 12.dp sheets
private val FintechShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun RokadKhataTheme(
    language: AppLanguage = AppLanguage.EN,
    accountingMode: AccountingMode = AccountingMode.MAHAJANI,
    content: @Composable () -> Unit
) {
    val semantic = RokadSemanticColors(
        jama = JamaEmerald,
        jamaTint = JamaEmeraldTint,
        jamaBorder = JamaEmeraldBorder,
        naam = NaamCrimson,
        naamTint = NaamCrimsonTint,
        naamBorder = NaamCrimsonBorder,
        amber = AlertAmber,
        amberTint = AlertAmberTint,
        amberBorder = AlertAmberBorder,
        border = BorderHairline,
        rowAlt = SurfaceRowAlt,
        navyHeader = MunimNavy,
        syncGreen = SyncOnlineGreen,
        whatsApp = WhatsAppGreen
    )

    val strings = resolveBilingualStrings(language, accountingMode)

    CompositionLocalProvider(
        LocalRokadColors provides semantic,
        LocalStrings provides strings,
        LocalLanguage provides language,
        LocalAccountingMode provides accountingMode
    ) {
        MaterialTheme(
            colorScheme = DaylightFintechScheme,
            typography = appTypographyFor(language == AppLanguage.HI),
            shapes = FintechShapes,
            content = content
        )
    }
}
