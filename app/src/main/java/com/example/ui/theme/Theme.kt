package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkStudioColorScheme = darkColorScheme(
  primary = StudioCyan,
  onPrimary = Color(0xFF06131F),
  primaryContainer = Color(0xFF17314A),
  onPrimaryContainer = Color(0xFFC5EBFF),
  secondary = StudioIndigo,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFF282B4E),
  onSecondaryContainer = Color(0xFFDADCFB),
  tertiary = StudioRecordRed,
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFF4A1322),
  onTertiaryContainer = Color(0xFFFFD9DF),
  background = StudioDarkBg,
  onBackground = StudioDarkText,
  surface = StudioDarkSurface,
  onSurface = StudioDarkText,
  surfaceVariant = StudioDarkSurfaceAlt,
  onSurfaceVariant = StudioDarkTextMuted,
  surfaceContainerHighest = StudioDarkSurfaceElevated,
  outline = StudioDarkOutline,
  outlineVariant = Color(0xFF242936),
  error = StudioRecordRed,
  onError = Color.White,
)

private val LightStudioColorScheme = lightColorScheme(
  primary = Color(0xFF0284C7),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFDDF3FF),
  onPrimaryContainer = Color(0xFF082F49),
  secondary = Color(0xFF4F46E5),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE5E7FF),
  onSecondaryContainer = Color(0xFF1E1B4B),
  tertiary = StudioRecordRed,
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFFE4E9),
  onTertiaryContainer = Color(0xFF5A0A1B),
  background = StudioLightBg,
  onBackground = StudioLightText,
  surface = StudioLightSurface,
  onSurface = StudioLightText,
  surfaceVariant = StudioLightSurfaceAlt,
  onSurfaceVariant = StudioLightTextMuted,
  surfaceContainerHighest = StudioLightSurfaceElevated,
  outline = StudioLightOutline,
  outlineVariant = Color(0xFFE3E8F0),
  error = StudioRecordRedDark,
  onError = Color.White,
)

val StudioShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun MotionCraftTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkStudioColorScheme else LightStudioColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = StudioTypography,
    shapes = StudioShapes,
    content = content,
  )
}
