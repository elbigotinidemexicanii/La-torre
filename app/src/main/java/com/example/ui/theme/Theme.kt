package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LaTorreColorScheme = darkColorScheme(
    primary = TungstenAmber,
    onPrimary = ObsidianVoid,
    primaryContainer = DimBrass,
    onPrimaryContainer = AgedParchment,
    secondary = MateoStripeBlue,
    onSecondary = ObsidianVoid,
    secondaryContainer = AgedWallSurface,
    onSecondaryContainer = AgedParchment,
    tertiary = DustyRoseElena,
    onTertiary = AgedParchment,
    background = ObsidianVoid,
    onBackground = AgedParchment,
    surface = CharredUmber,
    onSurface = AgedParchment,
    surfaceVariant = DustyPlasterDark,
    onSurfaceVariant = MutedAsh,
    outline = WarmWoodOutline,
    outlineVariant = AgedWallSurface,
    error = TensionCrimson,
    onError = AgedParchment,
    errorContainer = TensionCrimsonSoft,
    onErrorContainer = AgedParchment,
)

private val LaTorreShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
)

@Composable
fun LaTorreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LaTorreColorScheme,
        typography = LaTorreTypography,
        shapes = LaTorreShapes,
        content = content,
    )
}
