package com.example.murmur.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.murmur.domain.model.AudioRetention
import com.example.murmur.domain.model.CleanupStyle
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.murmurDataStore: DataStore<Preferences> by preferencesDataStore(name = "murmur_settings")

data class LanguageOption(
  val tag: String,
  val displayName: String,
  val detail: String,
)

val SupportedLanguages = listOf(
  LanguageOption("en-US", "English (US)", "System on-device / fast offline"),
  LanguageOption("en-IN", "English / Hinglish (India)", "Code-switched speech friendly"),
  LanguageOption("es-US", "Spanish / Spanglish", "Bilingual US & Latin America"),
  LanguageOption("hi-IN", "Hindi (हिन्दी)", "Devanagari & Hinglish"),
  LanguageOption("fr-FR", "French (Français)", "Standard offline pack"),
  LanguageOption("de-DE", "German (Deutsch)", "Standard offline pack"),
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val LANGUAGE_TAG = stringPreferencesKey("language_tag")
    val AUDIO_RETENTION = stringPreferencesKey("audio_retention")
    val CLEANUP_STYLE = stringPreferencesKey("cleanup_style")
    val RESURFACE_ENABLED = booleanPreferencesKey("resurface_enabled")
    val RESURFACE_HOUR = intPreferencesKey("resurface_hour")
    val RESURFACE_MINUTE = intPreferencesKey("resurface_minute")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val ASKED_NOTIFICATION_PERMISSION = booleanPreferencesKey("asked_notification_permission")
  }

  val settings: Flow<MurmurSettings> = context.murmurDataStore.data.map { prefs ->
    MurmurSettings(
      languageTag = prefs[Keys.LANGUAGE_TAG] ?: "en-US",
      audioRetention = prefs[Keys.AUDIO_RETENTION]?.let {
        runCatching { AudioRetention.valueOf(it) }.getOrNull()
      } ?: AudioRetention.DAYS_7,
      cleanupStyle = prefs[Keys.CLEANUP_STYLE]?.let {
        runCatching { CleanupStyle.valueOf(it) }.getOrNull()
      } ?: CleanupStyle.FULL,
      resurfaceEnabled = prefs[Keys.RESURFACE_ENABLED] ?: true,
      resurfaceHour = prefs[Keys.RESURFACE_HOUR] ?: 9,
      resurfaceMinute = prefs[Keys.RESURFACE_MINUTE] ?: 0,
      themeMode = prefs[Keys.THEME_MODE]?.let {
        runCatching { ThemeMode.valueOf(it) }.getOrNull()
      } ?: ThemeMode.DARK,
      dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
      hasAskedNotificationPermission = prefs[Keys.ASKED_NOTIFICATION_PERMISSION] ?: false,
    )
  }

  suspend fun setLanguageTag(tag: String) {
    context.murmurDataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
  }

  suspend fun setAudioRetention(retention: AudioRetention) {
    context.murmurDataStore.edit { it[Keys.AUDIO_RETENTION] = retention.name }
  }

  suspend fun setCleanupStyle(style: CleanupStyle) {
    context.murmurDataStore.edit { it[Keys.CLEANUP_STYLE] = style.name }
  }

  suspend fun setResurfaceEnabled(enabled: Boolean) {
    context.murmurDataStore.edit { it[Keys.RESURFACE_ENABLED] = enabled }
  }

  suspend fun setResurfaceTime(hour: Int, minute: Int) {
    context.murmurDataStore.edit {
      it[Keys.RESURFACE_HOUR] = hour.coerceIn(0, 23)
      it[Keys.RESURFACE_MINUTE] = minute.coerceIn(0, 59)
    }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.murmurDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDynamicColor(enabled: Boolean) {
    context.murmurDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun markNotificationPermissionAsked() {
    context.murmurDataStore.edit { it[Keys.ASKED_NOTIFICATION_PERMISSION] = true }
  }
}
