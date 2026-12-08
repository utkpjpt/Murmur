package com.example.murmur.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.theme.Mint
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

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack) {
          Icon(MurmurIcons.ArrowBack, contentDescription = "Back")
        }
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineSmall,
        )
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // 1. Transcription language and model
      SettingsSection(
        title = "Transcription language & engine",
        subtitle = if (onDeviceReady) {
          "On-device offline recognizer is ready on this phone."
        } else {
          "Uses system speech recognizer with offline preference."
        },
      ) {
        SupportedLanguages.forEach { option ->
          val selected = settings.languageTag == option.tag
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { scope.launch { container.settingsRepository.setLanguageTag(option.tag) } },
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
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

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 2. Keep audio
      SettingsSection(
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

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 3. Clean-up style
      SettingsSection(
        title = "Clean-up style",
        subtitle = "Raw transcripts are always kept so you can toggle Clean / Raw or undo.",
      ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CleanupStyle.entries.forEach { style ->
            FilterChip(
              selected = settings.cleanupStyle == style,
              onClick = { scope.launch { container.settingsRepository.setCleanupStyle(style) } },
              label = { Text("${style.label} · ${style.description}") },
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 4. Resurface
      SettingsSection(
        title = "Resurface",
        subtitle = "One quiet daily card for unfinished tasks and forgotten ideas.",
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Daily Resurface card & notification", style = MaterialTheme.typography.bodyLarge)
          Switch(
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
          val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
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
              )
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 5. Theme
      SettingsSection(
        title = "Theme",
        subtitle = "Ink dark & Paper light palette, or Android 12+ dynamic color.",
      ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.themeMode == mode,
              onClick = { scope.launch { container.settingsRepository.setThemeMode(mode) } },
              label = { Text(mode.label) },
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
            Switch(
              checked = settings.dynamicColor,
              onCheckedChange = { scope.launch { container.settingsRepository.setDynamicColor(it) } },
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 6. Backup and restore
      SettingsSection(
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
            modifier = Modifier.weight(1f),
          ) {
            Text("Back up (.json)")
          }
          OutlinedButton(
            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text("Restore")
          }
        }
        OutlinedButton(
          onClick = { exportMarkdownLauncher.launch("murmur-notes.md") },
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Export all as Markdown (.md)")
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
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

      Spacer(Modifier.height(24.dp))
    }
  }
}

@Composable
private fun SettingsSection(
  title: String,
  subtitle: String,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.1f MB", mb)
}
