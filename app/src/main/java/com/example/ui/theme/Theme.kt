package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Bento Color definition class for advanced custom styles
data class BentoColors(
    val bg: Color,
    val primary: Color,
    val textDark: Color,
    val secondary: Color,
    val tertiary: Color,
    val textMedium: Color,
    val textBodySmall: Color,
    val textDarkGrey: Color,
    val white: Color
)

val LightBentoColors = BentoColors(
    bg = BentoBg,
    primary = BentoPrimary,
    textDark = BentoTextDark,
    secondary = BentoSecondary,
    tertiary = BentoTertiary,
    textMedium = BentoTextMedium,
    textBodySmall = BentoTextBodySmall,
    textDarkGrey = BentoTextDarkGrey,
    white = BentoWhite
)

val DarkBentoColors = BentoColors(
    bg = Color(0xFF1B1412),          // Deep warm dark background
    primary = Color(0xFFFFB4A2),      // Soft peach dark accent
    textDark = Color(0xFFFCF8F7),     // Off-white text on dark
    secondary = Color(0xFF32231F),    // Dark warm secondary container
    tertiary = Color(0xFF3E2D28),     // Dark warm tertiary container
    textMedium = Color(0xFFB5A9A6),   // Muted gray-brown text
    textBodySmall = Color(0xFFD2C4C1),// Readability-focused text
    textDarkGrey = Color(0xFFFCF8F7), // Main white text in dark mode
    white = Color(0xFF261A17)         // Card surface in dark mode
)

val LocalBentoColors = staticCompositionLocalOf { LightBentoColors }

object BentoTheme {
    val colors: BentoColors
        @Composable
        get() = LocalBentoColors.current
}

private val DarkColorScheme =
  darkColorScheme(
    primary = Color(0xFFFFB4A2),
    onPrimary = Color(0xFF321107),
    primaryContainer = Color(0xFF3E2D28),
    onPrimaryContainer = Color(0xFFFFD9CE),
    secondary = Color(0xFF32231F),
    onSecondary = Color(0xFFFCF8F7),
    secondaryContainer = Color(0xFF2B1F1B),
    onSecondaryContainer = Color(0xFFF5E0DA),
    background = Color(0xFF1B1412),
    onBackground = Color(0xFFFCF8F7),
    surface = Color(0xFF261A17),
    onSurface = Color(0xFFFCF8F7),
    surfaceVariant = Color(0xFF3E2D28),
    onSurfaceVariant = Color(0xFFF5E0DA),
    outline = Color(0xFF7A7574),
    outlineVariant = Color(0xFF3E2D28)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BentoPrimary,
    onPrimary = BentoTextDark,
    primaryContainer = BentoPrimary,
    onPrimaryContainer = BentoTextDark,
    secondary = BentoSecondary,
    onSecondary = BentoTextDark,
    secondaryContainer = BentoSecondary,
    onSecondaryContainer = BentoTextDark,
    background = BentoBg,
    onBackground = BentoTextDarkGrey,
    surface = BentoWhite,
    onSurface = BentoTextDarkGrey,
    surfaceVariant = BentoSecondary,
    onSurfaceVariant = BentoTextDarkGrey,
    outline = BentoTextMedium,
    outlineVariant = BentoTertiary
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Disordered dynamicColor defaults to false to force gorgeous Bento design style
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val bentoColors = if (darkTheme) DarkBentoColors else LightBentoColors

  CompositionLocalProvider(LocalBentoColors provides bentoColors) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
