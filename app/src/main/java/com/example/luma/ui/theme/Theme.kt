package com.example.luma.ui.theme
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.luma.data.LumaApplication
import com.example.luma.data.local.ColorBlindnessMode

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

private val mediumContrastLightColorScheme = lightColorScheme(
    primary = primaryLightMediumContrast,
    onPrimary = onPrimaryLightMediumContrast,
    primaryContainer = primaryContainerLightMediumContrast,
    onPrimaryContainer = onPrimaryContainerLightMediumContrast,
    secondary = secondaryLightMediumContrast,
    onSecondary = onSecondaryLightMediumContrast,
    secondaryContainer = secondaryContainerLightMediumContrast,
    onSecondaryContainer = onSecondaryContainerLightMediumContrast,
    tertiary = tertiaryLightMediumContrast,
    onTertiary = onTertiaryLightMediumContrast,
    tertiaryContainer = tertiaryContainerLightMediumContrast,
    onTertiaryContainer = onTertiaryContainerLightMediumContrast,
    error = errorLightMediumContrast,
    onError = onErrorLightMediumContrast,
    errorContainer = errorContainerLightMediumContrast,
    onErrorContainer = onErrorContainerLightMediumContrast,
    background = backgroundLightMediumContrast,
    onBackground = onBackgroundLightMediumContrast,
    surface = surfaceLightMediumContrast,
    onSurface = onSurfaceLightMediumContrast,
    surfaceVariant = surfaceVariantLightMediumContrast,
    onSurfaceVariant = onSurfaceVariantLightMediumContrast,
    outline = outlineLightMediumContrast,
    outlineVariant = outlineVariantLightMediumContrast,
    scrim = scrimLightMediumContrast,
    inverseSurface = inverseSurfaceLightMediumContrast,
    inverseOnSurface = inverseOnSurfaceLightMediumContrast,
    inversePrimary = inversePrimaryLightMediumContrast,
    surfaceDim = surfaceDimLightMediumContrast,
    surfaceBright = surfaceBrightLightMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestLightMediumContrast,
    surfaceContainerLow = surfaceContainerLowLightMediumContrast,
    surfaceContainer = surfaceContainerLightMediumContrast,
    surfaceContainerHigh = surfaceContainerHighLightMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestLightMediumContrast,
)

private val highContrastLightColorScheme = lightColorScheme(
    primary = primaryLightHighContrast,
    onPrimary = onPrimaryLightHighContrast,
    primaryContainer = primaryContainerLightHighContrast,
    onPrimaryContainer = onPrimaryContainerLightHighContrast,
    secondary = secondaryLightHighContrast,
    onSecondary = onSecondaryLightHighContrast,
    secondaryContainer = secondaryContainerLightHighContrast,
    onSecondaryContainer = onSecondaryContainerLightHighContrast,
    tertiary = tertiaryLightHighContrast,
    onTertiary = onTertiaryLightHighContrast,
    tertiaryContainer = tertiaryContainerLightHighContrast,
    onTertiaryContainer = onTertiaryContainerLightHighContrast,
    error = errorLightHighContrast,
    onError = onErrorLightHighContrast,
    errorContainer = errorContainerLightHighContrast,
    onErrorContainer = onErrorContainerLightHighContrast,
    background = backgroundLightHighContrast,
    onBackground = onBackgroundLightHighContrast,
    surface = surfaceLightHighContrast,
    onSurface = onSurfaceLightHighContrast,
    surfaceVariant = surfaceVariantLightHighContrast,
    onSurfaceVariant = onSurfaceVariantLightHighContrast,
    outline = outlineLightHighContrast,
    outlineVariant = outlineVariantLightHighContrast,
    scrim = scrimLightHighContrast,
    inverseSurface = inverseSurfaceLightHighContrast,
    inverseOnSurface = inverseOnSurfaceLightHighContrast,
    inversePrimary = inversePrimaryLightHighContrast,
    surfaceDim = surfaceDimLightHighContrast,
    surfaceBright = surfaceBrightLightHighContrast,
    surfaceContainerLowest = surfaceContainerLowestLightHighContrast,
    surfaceContainerLow = surfaceContainerLowLightHighContrast,
    surfaceContainer = surfaceContainerLightHighContrast,
    surfaceContainerHigh = surfaceContainerHighLightHighContrast,
    surfaceContainerHighest = surfaceContainerHighestLightHighContrast,
)

private val mediumContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkMediumContrast,
    onPrimary = onPrimaryDarkMediumContrast,
    primaryContainer = primaryContainerDarkMediumContrast,
    onPrimaryContainer = onPrimaryContainerDarkMediumContrast,
    secondary = secondaryDarkMediumContrast,
    onSecondary = onSecondaryDarkMediumContrast,
    secondaryContainer = secondaryContainerDarkMediumContrast,
    onSecondaryContainer = onSecondaryContainerDarkMediumContrast,
    tertiary = tertiaryDarkMediumContrast,
    onTertiary = onTertiaryDarkMediumContrast,
    tertiaryContainer = tertiaryContainerDarkMediumContrast,
    onTertiaryContainer = onTertiaryContainerDarkMediumContrast,
    error = errorDarkMediumContrast,
    onError = onErrorDarkMediumContrast,
    errorContainer = errorContainerDarkMediumContrast,
    onErrorContainer = onErrorContainerDarkMediumContrast,
    background = backgroundDarkMediumContrast,
    onBackground = onBackgroundDarkMediumContrast,
    surface = surfaceDarkMediumContrast,
    onSurface = onSurfaceDarkMediumContrast,
    surfaceVariant = surfaceVariantDarkMediumContrast,
    onSurfaceVariant = onSurfaceVariantDarkMediumContrast,
    outline = outlineDarkMediumContrast,
    outlineVariant = outlineVariantDarkMediumContrast,
    scrim = scrimDarkMediumContrast,
    inverseSurface = inverseSurfaceDarkMediumContrast,
    inverseOnSurface = inverseOnSurfaceDarkMediumContrast,
    inversePrimary = inversePrimaryDarkMediumContrast,
    surfaceDim = surfaceDimDarkMediumContrast,
    surfaceBright = surfaceBrightDarkMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkMediumContrast,
    surfaceContainerLow = surfaceContainerLowDarkMediumContrast,
    surfaceContainer = surfaceContainerDarkMediumContrast,
    surfaceContainerHigh = surfaceContainerHighDarkMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkMediumContrast,
)

private val highContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkHighContrast,
    onPrimary = onPrimaryDarkHighContrast,
    primaryContainer = primaryContainerDarkHighContrast,
    onPrimaryContainer = onPrimaryContainerDarkHighContrast,
    secondary = secondaryDarkHighContrast,
    onSecondary = onSecondaryDarkHighContrast,
    secondaryContainer = secondaryContainerDarkHighContrast,
    onSecondaryContainer = onSecondaryContainerDarkHighContrast,
    tertiary = tertiaryDarkHighContrast,
    onTertiary = onTertiaryDarkHighContrast,
    tertiaryContainer = tertiaryContainerDarkHighContrast,
    onTertiaryContainer = onTertiaryContainerDarkHighContrast,
    error = errorDarkHighContrast,
    onError = onErrorDarkHighContrast,
    errorContainer = errorContainerDarkHighContrast,
    onErrorContainer = onErrorContainerDarkHighContrast,
    background = backgroundDarkHighContrast,
    onBackground = onBackgroundDarkHighContrast,
    surface = surfaceDarkHighContrast,
    onSurface = onSurfaceDarkHighContrast,
    surfaceVariant = surfaceVariantDarkHighContrast,
    onSurfaceVariant = onSurfaceVariantDarkHighContrast,
    outline = outlineDarkHighContrast,
    outlineVariant = outlineVariantDarkHighContrast,
    scrim = scrimDarkHighContrast,
    inverseSurface = inverseSurfaceDarkHighContrast,
    inverseOnSurface = inverseOnSurfaceDarkHighContrast,
    inversePrimary = inversePrimaryDarkHighContrast,
    surfaceDim = surfaceDimDarkHighContrast,
    surfaceBright = surfaceBrightDarkHighContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkHighContrast,
    surfaceContainerLow = surfaceContainerLowDarkHighContrast,
    surfaceContainer = surfaceContainerDarkHighContrast,
    surfaceContainerHigh = surfaceContainerHighDarkHighContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkHighContrast,
)

@Immutable
data class ColorFamily(
    val color: Color,
    val onColor: Color,
    val colorContainer: Color,
    val onColorContainer: Color
)

val unspecified_scheme = ColorFamily(
    Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified
)

private val protanopiaLightScheme = lightScheme.copy(
    primary = protanopiaPrimaryLight,
    onPrimary = protanopiaOnPrimaryLight,
    primaryContainer = protanopiaPrimaryContainerLight,
    onPrimaryContainer = protanopiaOnPrimaryContainerLight,
    secondary = protanopiaSecondaryLight,
    onSecondary = protanopiaOnSecondaryLight,
    secondaryContainer = protanopiaSecondaryContainerLight,
    onSecondaryContainer = protanopiaOnSecondaryContainerLight,
    tertiary = protanopiaTertiaryLight,
    onTertiary = protanopiaOnTertiaryLight,
    tertiaryContainer = protanopiaTertiaryContainerLight,
    onTertiaryContainer = protanopiaOnTertiaryContainerLight,
    error = protanopiaErrorLight,
    onError = protanopiaOnErrorLight,
    errorContainer = protanopiaErrorContainerLight,
    onErrorContainer = protanopiaOnErrorContainerLight
)

private val protanopiaDarkScheme = darkScheme.copy(
    primary = protanopiaPrimaryDark,
    onPrimary = protanopiaOnPrimaryDark,
    primaryContainer = protanopiaPrimaryContainerDark,
    onPrimaryContainer = protanopiaOnPrimaryContainerDark,
    secondary = protanopiaSecondaryDark,
    onSecondary = protanopiaOnSecondaryDark,
    secondaryContainer = protanopiaSecondaryContainerDark,
    onSecondaryContainer = protanopiaOnSecondaryContainerDark,
    tertiary = protanopiaTertiaryDark,
    onTertiary = protanopiaOnTertiaryDark,
    tertiaryContainer = protanopiaTertiaryContainerDark,
    onTertiaryContainer = protanopiaOnTertiaryContainerDark,
    error = protanopiaErrorDark,
    onError = protanopiaOnErrorDark,
    errorContainer = protanopiaErrorContainerDark,
    onErrorContainer = protanopiaOnErrorContainerDark
)

private val deuteranopiaLightScheme = lightScheme.copy(
    primary = deuteranopiaPrimaryLight,
    onPrimary = deuteranopiaOnPrimaryLight,
    primaryContainer = deuteranopiaPrimaryContainerLight,
    onPrimaryContainer = deuteranopiaOnPrimaryContainerLight,
    secondary = deuteranopiaSecondaryLight,
    onSecondary = deuteranopiaOnSecondaryLight,
    secondaryContainer = deuteranopiaSecondaryContainerLight,
    onSecondaryContainer = deuteranopiaOnSecondaryContainerLight,
    tertiary = deuteranopiaTertiaryLight,
    onTertiary = deuteranopiaOnTertiaryLight,
    tertiaryContainer = deuteranopiaTertiaryContainerLight,
    onTertiaryContainer = deuteranopiaOnTertiaryContainerLight,
    error = deuteranopiaErrorLight,
    onError = deuteranopiaOnErrorLight,
    errorContainer = deuteranopiaErrorContainerLight,
    onErrorContainer = deuteranopiaOnErrorContainerLight
)

private val deuteranopiaDarkScheme = darkScheme.copy(
    primary = deuteranopiaPrimaryDark,
    onPrimary = deuteranopiaOnPrimaryDark,
    primaryContainer = deuteranopiaPrimaryContainerDark,
    onPrimaryContainer = deuteranopiaOnPrimaryContainerDark,
    secondary = deuteranopiaSecondaryDark,
    onSecondary = deuteranopiaOnSecondaryDark,
    secondaryContainer = deuteranopiaSecondaryContainerDark,
    onSecondaryContainer = deuteranopiaOnSecondaryContainerDark,
    tertiary = deuteranopiaTertiaryDark,
    onTertiary = deuteranopiaOnTertiaryDark,
    tertiaryContainer = deuteranopiaTertiaryContainerDark,
    onTertiaryContainer = deuteranopiaOnTertiaryContainerDark,
    error = deuteranopiaErrorDark,
    onError = deuteranopiaOnErrorDark,
    errorContainer = deuteranopiaErrorContainerDark,
    onErrorContainer = deuteranopiaOnErrorContainerDark
)

private val tritanopiaLightScheme = lightScheme.copy(
    primary = tritanopiaPrimaryLight,
    onPrimary = tritanopiaOnPrimaryLight,
    primaryContainer = tritanopiaPrimaryContainerLight,
    onPrimaryContainer = tritanopiaOnPrimaryContainerLight,
    secondary = tritanopiaSecondaryLight,
    onSecondary = tritanopiaOnSecondaryLight,
    secondaryContainer = tritanopiaSecondaryContainerLight,
    onSecondaryContainer = tritanopiaOnSecondaryContainerLight,
    tertiary = tritanopiaTertiaryLight,
    onTertiary = tritanopiaOnTertiaryLight,
    tertiaryContainer = tritanopiaTertiaryContainerLight,
    onTertiaryContainer = tritanopiaOnTertiaryContainerLight,
    error = tritanopiaErrorLight,
    onError = tritanopiaOnErrorLight,
    errorContainer = tritanopiaErrorContainerLight,
    onErrorContainer = tritanopiaOnErrorContainerLight
)

private val tritanopiaDarkScheme = darkScheme.copy(
    primary = tritanopiaPrimaryDark,
    onPrimary = tritanopiaOnPrimaryDark,
    primaryContainer = tritanopiaPrimaryContainerDark,
    onPrimaryContainer = tritanopiaOnPrimaryContainerDark,
    secondary = tritanopiaSecondaryDark,
    onSecondary = tritanopiaOnSecondaryDark,
    secondaryContainer = tritanopiaSecondaryContainerDark,
    onSecondaryContainer = tritanopiaOnSecondaryContainerDark,
    tertiary = tritanopiaTertiaryDark,
    onTertiary = tritanopiaOnTertiaryDark,
    tertiaryContainer = tritanopiaTertiaryContainerDark,
    onTertiaryContainer = tritanopiaOnTertiaryContainerDark,
    error = tritanopiaErrorDark,
    onError = tritanopiaOnErrorDark,
    errorContainer = tritanopiaErrorContainerDark,
    onErrorContainer = tritanopiaOnErrorContainerDark
)

internal fun resolveColorScheme(
    mode: ColorBlindnessMode,
    darkTheme: Boolean,
    dynamicScheme: ColorScheme? = null
): ColorScheme = when (mode) {
    ColorBlindnessMode.Protanopia -> if (darkTheme) protanopiaDarkScheme else protanopiaLightScheme
    ColorBlindnessMode.Deuteranopia -> if (darkTheme) deuteranopiaDarkScheme else deuteranopiaLightScheme
    ColorBlindnessMode.Tritanopia -> if (darkTheme) tritanopiaDarkScheme else tritanopiaLightScheme
    ColorBlindnessMode.None -> dynamicScheme ?: if (darkTheme) darkScheme else lightScheme
}

@Composable
fun LumaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable() () -> Unit
) {
  val context = LocalContext.current
  val settingsRepository = (context.applicationContext as? LumaApplication)
      ?.container
      ?.settingsRepository
  val settingsNightMode = settingsRepository
      ?.nightMode
      ?.collectAsStateWithLifecycle()
      ?.value
  val selectedColorBlindness = settingsRepository
      ?.selectedColorBlindness
      ?.collectAsStateWithLifecycle()
      ?.value
  val effectiveDarkTheme = settingsNightMode ?: darkTheme
  val colorBlindnessMode = ColorBlindnessMode.fromLabel(selectedColorBlindness)

  val dynamicScheme = if (
      colorBlindnessMode == ColorBlindnessMode.None &&
      dynamicColor &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  ) {
      if (effectiveDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  } else {
      null
  }

  val colorScheme = resolveColorScheme(
      mode = colorBlindnessMode,
      darkTheme = effectiveDarkTheme,
      dynamicScheme = dynamicScheme
  )

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    content = content
  )
}

