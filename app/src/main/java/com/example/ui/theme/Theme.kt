package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors

data class NotesPalette(
    val isDark: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val groupedBackground: Color,
    val elevatedCard: Color,
    val paper: Color,
    val separator: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val destructive: Color,
    val ruledLine: Color,
)

private val LightPalette = NotesPalette(
    isDark = false,
    accent = NotesGoldLight,
    accentSoft = NotesAmberSoft,
    groupedBackground = IosLightGroupedBackground,
    elevatedCard = IosLightElevatedCard,
    paper = IosLightPaper,
    separator = IosLightSeparator,
    label = IosLightLabel,
    secondaryLabel = IosLightSecondaryLabel,
    tertiaryLabel = IosLightTertiaryLabel,
    destructive = IosLightDestructive,
    ruledLine = IosLightRuledLine,
)

private val DarkPalette = NotesPalette(
    isDark = true,
    accent = NotesGoldDark,
    accentSoft = NotesAmberDarkTint,
    groupedBackground = IosDarkGroupedBackground,
    elevatedCard = IosDarkElevatedCard,
    paper = IosDarkPaper,
    separator = IosDarkSeparator,
    label = IosDarkLabel,
    secondaryLabel = IosDarkSecondaryLabel,
    tertiaryLabel = IosDarkTertiaryLabel,
    destructive = IosDarkDestructive,
    ruledLine = IosDarkRuledLine,
)

private val LightMaterialColors: ColorScheme = lightColorScheme(
    primary = NotesGoldLight,
    onPrimary = Color.White,
    primaryContainer = NotesAmberSoft,
    onPrimaryContainer = Color(0xFF4A3400),
    secondary = IosPinOrange,
    onSecondary = Color.White,
    background = IosLightGroupedBackground,
    onBackground = IosLightLabel,
    surface = IosLightElevatedCard,
    onSurface = IosLightLabel,
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = IosLightSecondaryLabel,
    outline = IosLightSeparator,
    error = IosLightDestructive,
    onError = Color.White,
)

private val DarkMaterialColors: ColorScheme = darkColorScheme(
    primary = NotesGoldDark,
    onPrimary = Color(0xFF1C1600),
    primaryContainer = NotesAmberDarkTint,
    onPrimaryContainer = NotesGoldDark,
    secondary = IosPinOrange,
    onSecondary = Color.Black,
    background = IosDarkGroupedBackground,
    onBackground = IosDarkLabel,
    surface = IosDarkElevatedCard,
    onSurface = IosDarkLabel,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = IosDarkSecondaryLabel,
    outline = IosDarkSeparator,
    error = IosDarkDestructive,
    onError = Color.Black,
)

val LocalNotesPalette = staticCompositionLocalOf { LightPalette }

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Composable
fun GlassNotesTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val palette = if (isDark) DarkPalette else LightPalette
    val colorScheme = if (isDark) DarkMaterialColors else LightMaterialColors
    val glassColors = defaultGlassColors(
        isDark = isDark,
        accent = palette.accent,
    )

    CompositionLocalProvider(LocalNotesPalette provides palette) {
        GlasmioTheme(
            isDark = isDark,
            colorScheme = colorScheme,
            typography = AppTypography,
            colors = glassColors,
            content = content,
        )
    }
}

object NotesTheme {
    val palette: NotesPalette
        @Composable get() = LocalNotesPalette.current
}
