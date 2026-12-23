package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkScheme = darkColorScheme(
  primary = TacticalAmber,
  onPrimary = OnAmber,
  primaryContainer = TacticalAmberDim,
  onPrimaryContainer = TacticalAmber,
  secondary = HudCyan,
  onSecondary = OnCyan,
  secondaryContainer = HudCyanDim,
  onSecondaryContainer = HudCyan,
  tertiary = SignalEmerald,
  onTertiary = ObsidianBg,
  tertiaryContainer = SignalEmeraldDim,
  onTertiaryContainer = SignalEmerald,
  error = AlertCrimson,
  onError = TextPrimary,
  errorContainer = AlertCrimsonDim,
  onErrorContainer = AlertCrimson,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = GunmetalSurface,
  onSurface = TextPrimary,
  surfaceVariant = ArmoredElevated,
  onSurfaceVariant = TextSecondary,
  outline = SlateOutline,
  outlineVariant = SlateOutlineStrong
)

val TacticalShapes = Shapes(
  small = RoundedCornerShape(6.dp),
  medium = RoundedCornerShape(10.dp),
  large = RoundedCornerShape(14.dp),
  extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun KeyStrikeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = TacticalDarkScheme,
    typography = AppTypography,
    shapes = TacticalShapes,
    content = content
  )
}
