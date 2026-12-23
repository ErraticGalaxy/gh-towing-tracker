package com.ghtowing.tracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NavyBg = Color(0xFF0B1220)
val NavySurface = Color(0xFF111A2E)
val NavySurfaceVariant = Color(0xFF1A2640)
val MaritimeBlue = Color(0xFF38BDF8)
val MaritimeBlueStrong = Color(0xFF0284C7)
val MooredGreen = Color(0xFF22C55E)
val UnderwayAmber = Color(0xFFF59E0B)
val OfflineGray = Color(0xFF64748B)
val TextPrimary = Color(0xFFE6EDF7)
val TextMuted = Color(0xFF93A4BF)

private val MaritimeDarkScheme = darkColorScheme(
  primary = MaritimeBlue,
  onPrimary = Color(0xFF06131F),
  primaryContainer = MaritimeBlueStrong,
  onPrimaryContainer = Color.White,
  secondary = MooredGreen,
  onSecondary = Color(0xFF052E16),
  background = NavyBg,
  onBackground = TextPrimary,
  surface = NavySurface,
  onSurface = TextPrimary,
  surfaceVariant = NavySurfaceVariant,
  onSurfaceVariant = TextMuted,
  outline = Color(0xFF2A3B5E),
)

@Composable
fun GHTowingTrackerTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MaritimeDarkScheme,
    content = content,
  )
}
