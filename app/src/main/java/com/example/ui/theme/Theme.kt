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

private val SkLightColorScheme = lightColorScheme(
    primary = SkGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = SkGreenContainer,
    onPrimaryContainer = SkGreenOnContainer,
    secondary = SkOrangeSecondary,
    onSecondary = Color.White,
    secondaryContainer = SkOrangeContainer,
    onSecondaryContainer = SkOrangeOnContainer,
    tertiary = SkTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SkTertiaryContainer,
    onTertiaryContainer = Color.White,
    background = SkLightBackground,
    onBackground = SkLightOnSurface,
    surface = SkLightSurface,
    onSurface = SkLightOnSurface,
    surfaceVariant = SkLightSurfaceContainer,
    onSurfaceVariant = SkLightOnSurfaceVariant,
    surfaceContainerLowest = SkLightSurfaceLowest,
    surfaceContainerLow = SkLightSurfaceLow,
    surfaceContainer = SkLightSurfaceContainer,
    surfaceContainerHigh = SkLightSurfaceHigh,
    surfaceContainerHighest = SkLightSurfaceHighest,
    outline = SkLightOutline,
    outlineVariant = SkLightOutlineVariant,
    error = SkError,
    onError = Color.White,
    errorContainer = SkErrorContainer,
    onErrorContainer = SkOnErrorContainer
)

private val SkDarkColorScheme = darkColorScheme(
    primary = SkGreenDarkPrimary,
    onPrimary = SkGreenDarkOnPrimary,
    primaryContainer = SkGreenContainer,
    onPrimaryContainer = SkGreenFixed,
    secondary = SkOrangeFixedDim,
    onSecondary = Color(0xFF552100),
    secondaryContainer = SkOrangeContainer,
    onSecondaryContainer = Color(0xFF280B00),
    tertiary = Color(0xFFC8C6C8),
    onTertiary = Color(0xFF303032),
    tertiaryContainer = SkTertiaryContainer,
    onTertiaryContainer = Color(0xFFE4E2E4),
    background = SkDarkBackground,
    onBackground = SkDarkOnSurface,
    surface = SkDarkSurface,
    onSurface = SkDarkOnSurface,
    surfaceVariant = SkDarkSurfaceContainer,
    onSurfaceVariant = SkDarkOnSurfaceVariant,
    surfaceContainerLowest = SkDarkSurfaceLowest,
    surfaceContainerLow = SkDarkSurfaceLow,
    surfaceContainer = SkDarkSurfaceContainer,
    surfaceContainerHigh = SkDarkSurfaceHigh,
    surfaceContainerHighest = SkDarkSurfaceHighest,
    outline = SkDarkOutline,
    outlineVariant = SkDarkOutlineVariant,
    error = SkDarkError,
    onError = Color(0xFF690005),
    errorContainer = SkDarkErrorContainer,
    onErrorContainer = SkDarkOnErrorContainer
)

val SkShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SkShopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SkDarkColorScheme else SkLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SkShopTypography,
        shapes = SkShapes,
        content = content
    )
}
