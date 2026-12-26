package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MessSemanticColors(
    val pabeText: Color,
    val pabeContainer: Color,
    val pabeBorder: Color,
    val dibeText: Color,
    val dibeContainer: Color,
    val dibeBorder: Color,
    val mealAccent: Color,
    val mealContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val subtleSurface: Color
)

private val LightMessColors = MessSemanticColors(
    pabeText = Emerald700,
    pabeContainer = Emerald50,
    pabeBorder = Emerald200,
    dibeText = Rose600,
    dibeContainer = Rose50,
    dibeBorder = Rose200,
    mealAccent = Amber600,
    mealContainer = Amber100,
    cardBorder = Slate200,
    heroStart = Color(0xFF065F46),
    heroEnd = Color(0xFF0F766E),
    subtleSurface = Slate100
)

private val DarkMessColors = MessSemanticColors(
    pabeText = Emerald400,
    pabeContainer = Emerald950,
    pabeBorder = Emerald900,
    dibeText = Rose400,
    dibeContainer = Rose950,
    dibeBorder = Color(0xFF881337),
    mealAccent = Amber400,
    mealContainer = Amber950,
    cardBorder = Slate800,
    heroStart = Color(0xFF064E3B),
    heroEnd = Color(0xFF115E59),
    subtleSurface = Slate800
)

val LocalMessColors = staticCompositionLocalOf { LightMessColors }

private val LightColorScheme = lightColorScheme(
    primary = Emerald700,
    onPrimary = PureWhite,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Teal700,
    onSecondary = PureWhite,
    secondaryContainer = Teal100,
    onSecondaryContainer = Slate900,
    tertiary = Amber600,
    onTertiary = PureWhite,
    tertiaryContainer = Amber100,
    onTertiaryContainer = Slate900,
    error = Rose600,
    onError = PureWhite,
    errorContainer = Rose100,
    onErrorContainer = Rose950,
    background = Slate50,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = Slate200
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald950,
    primaryContainer = Emerald900,
    onPrimaryContainer = Emerald100,
    secondary = Color(0xFF2DD4BF),
    onSecondary = Slate950,
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Teal100,
    tertiary = Amber400,
    onTertiary = Slate950,
    tertiaryContainer = Amber950,
    onTertiaryContainer = Amber100,
    error = Rose400,
    onError = Rose950,
    errorContainer = Rose950,
    onErrorContainer = Rose100,
    background = Slate950,
    onBackground = Slate50,
    surface = Slate900,
    onSurface = Slate50,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    outlineVariant = Slate800
)

@Composable
fun MessHisabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkMessColors else LightMessColors

    CompositionLocalProvider(LocalMessColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MessTypography,
            content = content
        )
    }
}
