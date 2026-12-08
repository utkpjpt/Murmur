package com.example.murmur.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.murmur.domain.model.ThemeMode

private val MurmurDarkColorScheme = darkColorScheme(
  primary = Mint,
  onPrimary = Ink,
  primaryContainer = Color(0xFF1F3834),
  onPrimaryContainer = Mint,
  secondary = Ember,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFF3A2220),
  onSecondaryContainer = Ember,
  tertiary = Color(0xFF8FB4FF),
  background = Ink,
  onBackground = InkText,
  surface = InkSurface,
  onSurface = InkText,
  surfaceVariant = InkCard,
  onSurfaceVariant = InkTextMuted,
  surfaceContainer = InkCard,
  surfaceContainerHigh = InkElevated,
  outline = InkOutline,
  error = DangerRed,
)

private val MurmurLightColorScheme = lightColorScheme(
  primary = Color(0xFF188C6B),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD7F5EC),
  onPrimaryContainer = Color(0xFF0A4735),
  secondary = Ember,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFFFE5DF),
  onSecondaryContainer = Color(0xFF7D2512),
  tertiary = Color(0xFF375AA8),
  background = Paper,
  onBackground = PaperText,
  surface = PaperSurface,
  onSurface = PaperText,
  surfaceVariant = PaperCard,
  onSurfaceVariant = PaperTextMuted,
  surfaceContainer = PaperCard,
  surfaceContainerHigh = PaperElevated,
  outline = PaperOutline,
  error = Color(0xFFC93B34),
)

@Composable
fun rememberReducedMotion(): Boolean {
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }
}

@Composable
fun MurmurTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val darkTheme = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> MurmurDarkColorScheme
    else -> MurmurLightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
