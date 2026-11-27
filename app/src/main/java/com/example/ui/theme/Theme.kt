package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShacharDarkColorScheme = darkColorScheme(
    primary = DawnGold,
    onPrimary = OnDawnGold,
    primaryContainer = DawnGoldContainer,
    onPrimaryContainer = DawnGoldBright,
    secondary = NatureTeal,
    onSecondary = OnNatureTeal,
    secondaryContainer = NatureTealContainer,
    onSecondaryContainer = NatureTeal,
    tertiary = DuskCoral,
    onTertiary = OnDuskCoral,
    tertiaryContainer = DuskCoralContainer,
    onTertiaryContainer = DuskCoral,
    background = TwilightAbyss,
    onBackground = Alabaster,
    surface = TwilightNight,
    onSurface = Alabaster,
    surfaceVariant = TwilightSurface,
    onSurfaceVariant = MutedStarlight,
    surfaceContainerLowest = TwilightAbyss,
    surfaceContainerLow = TwilightNight,
    surfaceContainer = TwilightSurface,
    surfaceContainerHigh = TwilightSurfaceElevated,
    surfaceContainerHighest = TwilightSurfaceHigh,
    outline = TwilightOutline,
    outlineVariant = TwilightOutlineSubtle
)

private val ShacharLightColorScheme = lightColorScheme(
    primary = MorningGoldPrimary,
    onPrimary = MorningParchment,
    primaryContainer = MorningGoldContainer,
    onPrimaryContainer = OnDawnGold,
    secondary = MorningTealSecondary,
    onSecondary = MorningParchment,
    secondaryContainer = MorningTealContainer,
    onSecondaryContainer = OnNatureTeal,
    tertiary = MorningCoralTertiary,
    onTertiary = MorningParchment,
    tertiaryContainer = DuskCoral,
    onTertiaryContainer = OnDuskCoral,
    background = MorningParchment,
    onBackground = MorningInk,
    surface = MorningParchment,
    onSurface = MorningInk,
    surfaceVariant = MorningSurface,
    onSurfaceVariant = MorningInkMuted,
    surfaceContainerLowest = MorningParchment,
    surfaceContainerLow = MorningSurface,
    surfaceContainer = MorningSurface,
    surfaceContainerHigh = MorningSurfaceElevated,
    surfaceContainerHighest = MorningSurfaceElevated,
    outline = MorningOutline,
    outlineVariant = MorningSurfaceElevated
)

val ShacharShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ShacharTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ShacharDarkColorScheme else ShacharLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ShacharTypography,
        shapes = ShacharShapes,
        content = content
    )
}
