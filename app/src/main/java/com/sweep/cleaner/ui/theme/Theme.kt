package com.sweep.cleaner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Utilitarian warm-stone & vermilion palette (no neon gradients)
val StoneCanvasLight = Color(0xFFF4F3EF)
val StoneSurfaceLight = Color(0xFFFFFFFF)
val StoneSubtleLight = Color(0xFFECEAE3)
val StoneBorderLight = Color(0xFFE2DFD7)
val InkPrimaryLight = Color(0xFF171715)
val InkSecondaryLight = Color(0xFF68665F)
val VermilionLight = Color(0xFFD94E28)
val ForestSafeLight = Color(0xFF1F6F4E)

val ObsidianCanvasDark = Color(0xFF121210)
val ObsidianSurfaceDark = Color(0xFF1B1B18)
val ObsidianSubtleDark = Color(0xFF242420)
val ObsidianBorderDark = Color(0xFF2B2B26)
val InkPrimaryDark = Color(0xFFF2F1EC)
val InkSecondaryDark = Color(0xFF9E9C94)
val VermilionDark = Color(0xFFE85D35)

private val LightColors = lightColorScheme(
    primary = VermilionLight,
    onPrimary = Color.White,
    background = StoneCanvasLight,
    onBackground = InkPrimaryLight,
    surface = StoneSurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = StoneSubtleLight,
    onSurfaceVariant = InkSecondaryLight,
    outlineVariant = StoneBorderLight
)

private val DarkColors = darkColorScheme(
    primary = VermilionDark,
    onPrimary = Color.White,
    background = ObsidianCanvasDark,
    onBackground = InkPrimaryDark,
    surface = ObsidianSurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = ObsidianSubtleDark,
    onSurfaceVariant = InkSecondaryDark,
    outlineVariant = ObsidianBorderDark
)

@Composable
fun SweepTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
