package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldPrimary,
    secondary = AmberWarm,
    onSecondary = Color.White,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = Color(0xFF5A2E08),
    tertiary = EmeraldMid,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = IvorySurface,
    onSurface = InkPrimary,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineVariant,
    error = StatusOverdue,
    onError = Color.White,
    errorContainer = StatusOverdueBg,
    onErrorContainer = Color(0xFF7A1710),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCFBF8),
    surfaceContainer = IvorySurfaceVariant,
    surfaceContainerHigh = Color(0xFFE5E1D6),
    surfaceContainerHighest = Color(0xFFDCD7CA),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF062C26),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldSoft,
    secondary = AmberBright,
    onSecondary = Color(0xFF3E2004),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberSoft,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF05302A),
    background = SlateDarkBackground,
    onBackground = SnowInk,
    surface = SlateDarkSurface,
    onSurface = SnowInk,
    surfaceVariant = SlateDarkSurfaceVariant,
    onSurfaceVariant = SnowInkSecondary,
    outline = SlateDarkOutline,
    outlineVariant = SlateDarkOutlineVariant,
    error = StatusOverdueDark,
    onError = Color(0xFF431815),
    errorContainer = StatusOverdueDarkBg,
    onErrorContainer = StatusOverdueDark,
    surfaceContainerLowest = Color(0xFF08100E),
    surfaceContainerLow = Color(0xFF101C1A),
    surfaceContainer = SlateDarkSurface,
    surfaceContainerHigh = SlateDarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF243B36),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RentLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
