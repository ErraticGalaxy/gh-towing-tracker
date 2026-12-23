package com.ghtowing.tracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val key: String, val label: String) {
  BLACK("black", "Black"),
  LIGHT("light", "Light"),
  SYSTEM("system", "System");

  companion object {
    fun fromKey(key: String?): AppThemeMode =
      entries.firstOrNull { it.key == key } ?: BLACK
  }
}

// Brand & status accents
val AccentBlue = Color(0xFF38BDF8)
val AccentBlueStrong = Color(0xFF0284C7)
val MooredGreenDark = Color(0xFF22C55E)
val MooredGreenLight = Color(0xFF15803D)
val UnderwayAmberDark = Color(0xFFF59E0B)
val UnderwayAmberLight = Color(0xFFB45309)
val OfflineGray = Color(0xFF64748B)

private val PureBlackColorScheme = darkColorScheme(
  primary = AccentBlue,
  onPrimary = Color(0xFF00141F),
  primaryContainer = AccentBlueStrong,
  onPrimaryContainer = Color.White,
  secondary = MooredGreenDark,
  onSecondary = Color(0xFF052E16),
  background = Color(0xFF000000),
  onBackground = Color(0xFFF4F6F9),
  surface = Color(0xFF0A0B0E),
  onSurface = Color(0xFFF4F6F9),
  surfaceVariant = Color(0xFF15181F),
  onSurfaceVariant = Color(0xFF9AA4B2),
  outline = Color(0xFF2A2F3A),
)

private val CrispLightColorScheme = lightColorScheme(
  primary = AccentBlueStrong,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F2FE),
  onPrimaryContainer = Color(0xFF0C4A6E),
  secondary = MooredGreenLight,
  onSecondary = Color.White,
  background = Color(0xFFF3F5F8),
  onBackground = Color(0xFF0F172A),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFE8EEF5),
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFFCBD5E1),
)

@Composable
fun GHTowingTrackerTheme(
  themeMode: AppThemeMode = AppThemeMode.BLACK,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    AppThemeMode.BLACK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  MaterialTheme(
    colorScheme = if (useDark) PureBlackColorScheme else CrispLightColorScheme,
    content = content,
  )
}
