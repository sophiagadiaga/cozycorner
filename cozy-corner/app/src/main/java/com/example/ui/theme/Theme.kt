package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalCozyPalette = staticCompositionLocalOf { PeonyMatchaPalette }

val CozyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun CozyCornerTheme(
    themeId: PantoneThemeId = PantoneThemeId.PEONY_MATCHA,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(themeId)
    val colorScheme = lightColorScheme(
        primary = palette.primaryInk,
        onPrimary = palette.surfaceCard,
        primaryContainer = palette.accentPrimary,
        onPrimaryContainer = palette.primaryInk,
        secondary = palette.secondaryAccent,
        onSecondary = Color.White,
        secondaryContainer = palette.accentSecondary,
        onSecondaryContainer = palette.primaryInk,
        tertiary = palette.accentSecondary,
        onTertiary = palette.primaryInk,
        background = palette.background,
        onBackground = palette.primaryInk,
        surface = palette.surfaceCard,
        onSurface = palette.primaryInk,
        surfaceVariant = palette.innerShelfBg,
        onSurfaceVariant = palette.mutedInk,
        outline = palette.borderSubtle,
        outlineVariant = palette.borderSubtle.copy(alpha = 0.6f),
    )

    CompositionLocalProvider(LocalCozyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CozyTypography,
            shapes = CozyShapes,
            content = content,
        )
    }
}
