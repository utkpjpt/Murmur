package com.example.murmur.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.murmur.AppContainer
import com.example.murmur.data.backup.BackupManager
import com.example.murmur.data.settings.SupportedLanguages
import com.example.murmur.domain.model.AudioRetention
import com.example.murmur.domain.model.CleanupStyle
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.domain.model.ThemeMode
import com.example.murmur.ui.components.AmbientLiquidBackground
import com.example.murmur.ui.components.LiquidGlassSurface
import com.example.murmur.ui.components.LiquidGlassSwitch
import com.example.murmur.ui.components.LocalLiquidGlassBackdrop
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.components.liquidGlassBackdropSource
import com.example.murmur.ui.components.rememberLiquidGlassBackdropState
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.iosPressBounce
import com.example.murmur.ui.theme.rememberIosOverscrollEffect
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  container: AppContainer,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val backdropState = rememberLiquidGlassBackdropState()
  val iosOverscroll = rememberIosOverscrollEffect()

  val settings by container.settingsRepository.settings.collectAsState(initial = MurmurSettings())
  val notes by container.noteRepository.notes.collectAsState(initial = emptyList())
  val savedViews by container.noteRepository.savedViews.collectAsState(initial = emptyList())

  val onDeviceReady = remember { container.captureController.isOnDeviceAvailable() }
  val audioDirBytes = remember(notes) {
    val dir = File(context.filesDir, "audio")
    dir.listFiles()?.sumOf { it.length() } ?: 0L
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { _ ->
    scope.launch { container.settingsRepository.markNotificationPermissionAsked() }
  }

  val exportJsonLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val json = BackupManager.exportBackupJson(notes, savedViews)
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        snackbarHostState.showSnackbar("Backup exported (${notes.size} notes)")
      }.onFailure {
        snackbarHostState.showSnackbar("Export failed: ${it.localizedMessage}")
      }
    }
  }

  val exportMarkdownLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/markdown"),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val md = BackupManager.exportAllMarkdown(notes)
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(md.toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        snackbarHostState.showSnackbar("Markdown exported")
      }.onFailure {
        snackbarHostState.showSnackbar("Export failed: ${it.localizedMessage}")
      }
    }
  }

  val restoreBackupLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val raw = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.getOrNull()
      if (raw.isNullOrBlank()) {
        snackbarHostState.showSnackbar("Could not read backup file")
        return@launch
      }
      BackupManager.parseBackupJson(raw)
        .onSuccess { (restoredNotes, restoredViews) ->
          container.noteRepository.importBackup(restoredNotes, restoredViews)
          snackbarHostState.showSnackbar("Restored ${restoredNotes.size} notes")
        }
        .onFailure {
          snackbarHostState.showSnackbar("Invalid Murmur backup file")
        }
    }
  }

  CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdropSource(
              state = backdropState,
              surfaceColor = MaterialTheme.colorScheme.background,
            ),
        ) {
          AmbientLiquidBackground()

          Column(
            modifier = Modifier
              .fillMaxSize()
              .navigationBarsPadding()
              .verticalScroll(rememberScrollState(), overscrollEffect = iosOverscroll)
              .padding(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 72.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            SettingsGlassSection(
              title = "Transcription language & engine",
              subtitle = if (onDeviceReady) {
                "On-device offline recognizer is ready (streaming 240+ WPM)."
              } else {
                "Uses system speech recognizer with continuous streaming."
              },
            ) {
              SupportedLanguages.forEach { option ->
                val selected = settings.languageTag == option.tag
                LiquidGlassSurface(
                  shape = RoundedCornerShape(14.dp),
                  tintColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else null,
                  accentTint = if (selected) Mint else MaterialTheme.colorScheme.primary,
                  enableBackdropBlur = false,
                  modifier = Modifier
                    .fillMaxWidth()
                    .iosPressBounce()
                    .clickable { scope.launch { container.settingsRepository.setLanguageTag(option.tag) } },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(option.displayName, style = MaterialTheme.typography.bodyLarge)
                      Text(
                        option.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (selected) {
                      Icon(MurmurIcons.Check, contentDescription = "Selected", tint = Mint)
                    }
                  }
                }
              }
            }

            SettingsGlassSection(
              title = "Keep audio",
              subtitle = "Keep original audio for word-level playback (${formatBytes(audioDirBytes)} used).",
            ) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                AudioRetention.entries.forEach { retention ->
                  FilterChip(
                    selected = settings.audioRetention == retention,
                    onClick = {
                      scope.launch {
                        container.settingsRepository.setAudioRetention(retention)
                        container.noteRepository.pruneExpiredAudio(retention)
                      }
                    },
                    label = { Text(retention.label) },
                    modifier = Modifier.iosPressBounce(),
                  )
                }
              }
              if (audioDirBytes > 0L) {
                TextButton(
                  onClick = {
                    scope.launch {
                      val pruned = container.noteRepository.pruneExpiredAudio(AudioRetention.OFF)
                      snackbarHostState.showSnackbar("Removed audio from $pruned notes")
                    }
                  },
                ) {
                  Text("Delete all saved audio now", color = MaterialTheme.colorScheme.error)
                }
              }
            }

            SettingsGlassSection(
              title = "Clean-up style",
              subtitle = "Raw transcripts are always kept so you can toggle Clean / Raw or undo.",
            ) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CleanupStyle.entries.forEach { style ->
                  FilterChip(
                    selected = settings.cleanupStyle == style,
                    onClick = { scope.launch { container.settingsRepository.setCleanupStyle(style) } },
                    label = { Text("${style.label} · ${style.description}") },
                    modifier = Modifier.iosPressBounce(),
                  )
                }
              }
            }

            SettingsGlassSection(
              title = "Resurface",
              subtitle = "One quiet daily card for unfinished tasks and forgotten ideas.",
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Daily Resurface card & notification", style = MaterialTheme.typography.bodyLarge)
                LiquidGlassSwitch(
                  checked = settings.resurfaceEnabled,
                  onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                      notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    scope.launch {
                      container.settingsRepository.setResurfaceEnabled(enabled)
                      container.reminderScheduler.scheduleDailyResurface(
                        settings.resurfaceHour,
                        settings.resurfaceMinute,
                        enabled,
                      )
                    }
                  },
                )
              }

              if (settings.resurfaceEnabled) {
                val presets = listOf(8 to 0, 9 to 0, 12 to 30, 19 to 0)
                val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  presets.forEach { (h, m) ->
                    val label = LocalTime.of(h, m).format(fmt)
                    FilterChip(
                      selected = settings.resurfaceHour == h && settings.resurfaceMinute == m,
                      onClick = {
                        scope.launch {
                          container.settingsRepository.setResurfaceTime(h, m)
                          container.reminderScheduler.scheduleDailyResurface(h, m, true)
                        }
                      },
                      label = { Text(label) },
                      modifier = Modifier.iosPressBounce(),
                    )
                  }
                }
              }
            }

            SettingsGlassSection(
              title = "Theme",
              subtitle = "Ink dark & Paper light palette, or Android 12+ dynamic color.",
            ) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                  FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { scope.launch { container.settingsRepository.setThemeMode(mode) } },
                    label = { Text(mode.label) },
                    modifier = Modifier.iosPressBounce(),
                  )
                }
              }
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Use wallpaper dynamic color", style = MaterialTheme.typography.bodyLarge)
                  LiquidGlassSwitch(
                    checked = settings.dynamicColor,
                    onCheckedChange = { scope.launch { container.settingsRepository.setDynamicColor(it) } },
                  )
                }
              }
            }

            SettingsGlassSection(
              title = "Backup & restore",
              subtitle = "Notes are encrypted at rest with Android Keystore AES-256. No account, no cloud, no trackers.",
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = { exportJsonLauncher.launch("murmur-backup.json") },
                  colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF14141A)),
                  shape = RoundedCornerShape(999.dp),
                  modifier = Modifier
                    .weight(1f)
                    .iosPressBounce(),
                ) {
                  Text("Back up (.json)")
                }
                OutlinedButton(
                  onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                  shape = RoundedCornerShape(999.dp),
                  modifier = Modifier
                    .weight(1f)
                    .iosPressBounce(),
                ) {
                  Text("Restore")
                }
              }
              OutlinedButton(
                onClick = { exportMarkdownLauncher.launch("murmur-notes.md") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .iosPressBounce(),
              ) {
                Text("Export all as Markdown (.md)")
              }
            }

            LiquidGlassSurface(
              shape = RoundedCornerShape(20.dp),
              enableBackdropBlur = false,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text("Instant capture surfaces", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Add the Murmur Quick Settings tile from your notification shade, or place the 1×1 Mic, 4×1 Recent, or 2×2 Checklist widget on your home or lock screen.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Floating Liquid Glass Top Header
        Row(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassSurface(
            shape = CircleShape,
            blurRadius = 20.dp,
            enableLensRefraction = true,
            modifier = Modifier
              .size(46.dp)
              .iosPressBounce(),
          ) {
            IconButton(onClick = onBack, modifier = Modifier.size(46.dp)) {
              Icon(MurmurIcons.ArrowBack, contentDescription = "Back")
            }
          }

          LiquidGlassSurface(
            shape = RoundedCornerShape(999.dp),
            blurRadius = 20.dp,
            enableLensRefraction = true,
          ) {
            Text(
              text = "Settings",
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsGlassSection(
  title: String,
  subtitle: String,
  content: @Composable () -> Unit,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(22.dp),
    enableBackdropBlur = false,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      content()
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.1f MB", mb)
}
