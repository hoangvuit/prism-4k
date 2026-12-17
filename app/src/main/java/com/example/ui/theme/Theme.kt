package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
  DARK("Obsidian Dark"),
  LIGHT("Daylight"),
  SYSTEM("System Default"),
}

private val PrismDarkColorScheme =
  darkColorScheme(
    primary = PrismCyan,
    onPrimary = PrismOnCyan,
    primaryContainer = PrismCyanContainer,
    onPrimaryContainer = PrismOnCyanContainer,
    secondary = PrismIndigo,
    onSecondary = PrismOnIndigo,
    secondaryContainer = PrismIndigoContainer,
    onSecondaryContainer = PrismOnIndigoContainer,
    tertiary = PrismAmber,
    onTertiary = PrismOnAmber,
    tertiaryContainer = PrismAmberContainer,
    onTertiaryContainer = PrismOnAmberContainer,
    background = ObsidianBg,
    onBackground = OnObsidian,
    surface = ObsidianSurface,
    onSurface = OnObsidian,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = OnObsidianMuted,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    error = ErrorRedDark,
  )

private val PrismLightColorScheme =
  lightColorScheme(
    primary = PrismTealDeep,
    onPrimary = PrismOnTealDeep,
    primaryContainer = PrismTealContainer,
    onPrimaryContainer = PrismOnTealContainer,
    secondary = PrismIndigoDeep,
    onSecondary = PrismOnIndigoDeep,
    secondaryContainer = PrismIndigoLightContainer,
    onSecondaryContainer = PrismOnIndigoLightContainer,
    tertiary = PrismAmberDeep,
    onTertiary = PrismOnTealDeep,
    tertiaryContainer = PrismAmberLightContainer,
    onTertiaryContainer = PrismOnAmberLightContainer,
    background = DaylightBg,
    onBackground = OnDaylight,
    surface = DaylightSurface,
    onSurface = OnDaylight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = OnDaylightMuted,
    surfaceContainerHigh = DaylightSurfaceHigh,
    outline = DaylightOutline,
    error = ErrorRedLight,
  )

val PrismShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
  )

@Composable
fun Prism4KTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      useDark -> PrismDarkColorScheme
      else -> PrismLightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = PrismTypography,
    shapes = PrismShapes,
    content = content,
  )
}
