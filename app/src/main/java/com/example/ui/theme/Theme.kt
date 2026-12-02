package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = ObsidianBasalt,
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = FrostWhite,
    secondary = SafeEmerald,
    onSecondary = ObsidianBasalt,
    secondaryContainer = SafeEmeraldContainer,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AmberAlert,
    onTertiary = ObsidianBasalt,
    tertiaryContainer = AmberAlertContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = CrimsonSiren,
    onError = Color.White,
    errorContainer = CrimsonSirenContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = ObsidianBasalt,
    onBackground = FrostWhite,
    surface = SlateSurface,
    onSurface = FrostWhite,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = SlateMuted,
    outline = SlateOutline,
    outlineVariant = Color(0xFF1A2531)
)

private val InstrumentLightColorScheme = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun TarakanQuakeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TacticalDarkColorScheme else InstrumentLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
