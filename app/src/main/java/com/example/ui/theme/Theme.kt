package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOutlineSubtle = BorderHairline.copy(alpha = 0.65f)

private val ResonTengDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBg,
    primaryContainer = ChampagneGoldDark,
    onPrimaryContainer = ChampagneGoldLight,
    secondary = AzureAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = AzureDarkContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = TaiwanGainRed,
    onTertiary = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedCardSurface,
    surfaceContainerHigh = SubtleSurfaceHigh,
    surfaceContainerHighest = SubtleSurfaceHigh,
    outline = BorderHairline,
    outlineVariant = ColorOutlineSubtle,
    error = TaiwanGainRed,
    onError = TextPrimary,
    errorContainer = TaiwanGainRedContainer,
    onErrorContainer = TaiwanGainRed
)

private val ResonTengShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ResonTengTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ResonTengDarkColorScheme,
        typography = Typography,
        shapes = ResonTengShapes,
        content = content
    )
}
