package com.example.murmur.capture

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.murmur.MurmurApplication
import com.example.murmur.domain.model.AudioRetention
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.ui.components.LiquidGlassSurface
import com.example.murmur.ui.components.RecordingSheetContent
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.MurmurTheme
import com.example.murmur.ui.theme.iosPressBounce
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dedicated instant-capture surface launched from the lock screen, Quick Settings tile, or widgets.
 * Works without unlocking the device and saves straight into the Stream.
 */
class CaptureActivity : ComponentActivity() {

  private var stopReceiver: BroadcastReceiver? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    }
    enableEdgeToEdge()

    val app = application as MurmurApplication
    val container = app.container

    setContent {
      val settings by container.settingsRepository.settings.collectAsState(initial = MurmurSettings())
      val captureState by container.captureController.state.collectAsState()
      val scope = rememberCoroutineScope()
      var hasMicPermission by remember {
        mutableStateOf(
          ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED,
        )
      }

      val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
      ) { granted ->
        hasMicPermission = granted
        if (granted) {
          container.captureController.start(
            languageTag = settings.languageTag,
            keepAudio = settings.audioRetention != AudioRetention.OFF,
            handsFreeLocked = true,
          )
        }
      }

      LaunchedEffect(hasMicPermission) {
        if (hasMicPermission) {
          container.captureController.start(
            languageTag = settings.languageTag,
            keepAudio = settings.audioRetention != AudioRetention.OFF,
            handsFreeLocked = true,
          )
        }
      }

      fun saveAndClose() {
        val snapshot = container.captureController.stopAndCollect()
        val text = snapshot.fullLiveTranscript.trim()
        if (text.isBlank()) {
          container.captureController.cancelAndDiscard()
          finish()
          return
        }
        scope.launch {
          val note = container.noteRepository.createVoiceNote(
            rawTranscript = text,
            cleanupStyle = settings.cleanupStyle,
            audioFilePath = snapshot.audioFilePath,
            audioDurationMs = snapshot.elapsedMs,
            wordTimestamps = snapshot.wordTimestamps,
          )
          note.reminderAtMillis?.let { at ->
            container.reminderScheduler.scheduleReminder(note.id, at)
          }
          delay(220L)
          container.captureController.resetToIdle()
          Toast.makeText(this@CaptureActivity, "Saved: ${note.title}", Toast.LENGTH_SHORT).show()
          finish()
        }
      }

      LaunchedEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
          override fun onReceive(context: Context?, intent: Intent?) {
            saveAndClose()
          }
        }
        stopReceiver = receiver
        ContextCompat.registerReceiver(
          this@CaptureActivity,
          receiver,
          IntentFilter(VoiceCaptureService.BROADCAST_STOP_CAPTURE),
          ContextCompat.RECEIVER_NOT_EXPORTED,
        )
      }

      MurmurTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              if (!hasMicPermission) finish()
            },
          contentAlignment = Alignment.BottomCenter,
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              ),
          ) {
            if (!hasMicPermission) {
              LiquidGlassSurface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                enableBackdropBlur = false,
                modifier = Modifier.fillMaxWidth(),
              ) {
                PermissionPrompt(
                  onAllow = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                  onCancel = { finish() },
                )
              }
            } else {
              RecordingSheetContent(
                state = captureState,
                onPauseResume = {
                  if (captureState.phase == CapturePhase.LISTENING) {
                    container.captureController.pause()
                  } else {
                    container.captureController.resume()
                  }
                },
                onStopAndSave = { saveAndClose() },
                onDiscard = {
                  container.captureController.cancelAndDiscard()
                  finish()
                },
                onToggleHandsFreeLock = {
                  container.captureController.setHandsFreeLocked(!captureState.isHandsFreeLocked)
                },
                onManualTranscriptChange = {
                  container.captureController.updateManualTranscript(it)
                },
              )
            }
          }
        }
      }
    }
  }

  override fun onDestroy() {
    stopReceiver?.let { runCatching { unregisterReceiver(it) } }
    super.onDestroy()
  }
}

@Composable
private fun PermissionPrompt(
  onAllow: () -> Unit,
  onCancel: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(24.dp),
  ) {
    Text(
      text = "Allow microphone access",
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(8.dp))
    Text(
      text = "Murmur transcribes on your device with no account and no tracking. Microphone permission is the only setup step.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))
    Button(
      onClick = onAllow,
      colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = Color.White),
      shape = RoundedCornerShape(999.dp),
      modifier = Modifier
        .fillMaxWidth()
        .iosPressBounce(),
    ) {
      Text("Enable microphone")
    }
    TextButton(
      onClick = onCancel,
      modifier = Modifier.align(Alignment.CenterHorizontally),
    ) {
      Text("Cancel")
    }
  }
}
