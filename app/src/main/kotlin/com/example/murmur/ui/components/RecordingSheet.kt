package com.example.murmur.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.murmur.capture.CapturePhase
import com.example.murmur.capture.CaptureUiState
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.LiveTranscriptStyle
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.TabularTimerStyle
import com.example.murmur.ui.theme.iosPressBounce
import com.example.murmur.ui.theme.rememberReducedMotion
import java.util.Locale

@Composable
fun RecordingSheetContent(
  state: CaptureUiState,
  onPauseResume: () -> Unit,
  onStopAndSave: () -> Unit,
  onDiscard: () -> Unit,
  onToggleHandsFreeLock: () -> Unit,
  onManualTranscriptChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
  val waveformHistory = remember { mutableStateListOf<Float>() }
  LaunchedEffect(state.rmsLevel, state.phase) {
    if (state.phase == CapturePhase.LISTENING) {
      waveformHistory += state.rmsLevel.coerceIn(0.06f, 1f)
      if (waveformHistory.size > 48) {
        waveformHistory.removeAt(0)
      }
    }
  }

  val sheetAccent by animateColorAsState(
    targetValue = if (state.phase == CapturePhase.LISTENING) Ember else Mint,
    animationSpec = IosMotion.standard(),
    label = "sheet_accent",
  )

  LiquidGlassSurface(
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    tintColor = if (isDark) Color(0xFF1E1E28).copy(alpha = 0.84f) else Color(0xFFFAF7F2).copy(alpha = 0.88f),
    accentTint = sheetAccent,
    blurRadius = 24.dp,
    enableLensRefraction = true,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // iOS grabber pill
      Box(
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .width(38.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)),
      )

      // Top status bar: listening badge + live WPM/word counter + timer
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(
                when (state.phase) {
                  CapturePhase.LISTENING -> Ember
                  CapturePhase.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
                  CapturePhase.CLEANING_UP -> Mint
                  else -> MaterialTheme.colorScheme.error
                },
              ),
          )
          Text(
            text = when (state.phase) {
              CapturePhase.LISTENING -> if (state.isOnDeviceEngine) "Listening · On-device" else "Listening · Stream"
              CapturePhase.PAUSED -> "Paused"
              CapturePhase.CLEANING_UP -> "Cleaning up…"
              CapturePhase.ERROR -> "Mic unavailable"
              CapturePhase.IDLE -> "Ready"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (state.wordCount > 0) {
            LiquidGlassSurface(
              shape = RoundedCornerShape(999.dp),
              accentTint = Mint,
              enableBackdropBlur = false,
            ) {
              val wpmLabel = if (state.wordsPerMinute > 0) "${state.wordCount}w · ${state.wordsPerMinute} wpm" else "${state.wordCount}w"
              Text(
                text = wpmLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          if (state.isHandsFreeLocked) {
            LiquidGlassSurface(
              shape = RoundedCornerShape(999.dp),
              accentTint = Mint,
              enableBackdropBlur = false,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = MurmurIcons.Lock,
                  contentDescription = "Hands-free locked",
                  tint = Mint,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "Locked",
                  style = MaterialTheme.typography.labelSmall,
                  color = Mint,
                )
              }
            }
          }

          Text(
            text = formatElapsed(state.elapsedMs),
            style = TabularTimerStyle,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      // Live fluid waveform
      LiveWaveformBar(
        samples = waveformHistory,
        isListening = state.phase == CapturePhase.LISTENING,
        isCleaningUp = state.phase == CapturePhase.CLEANING_UP,
      )

      // Large relaxed SF Pro live transcript (supports long continuous 240 WPM speech)
      val scrollState = rememberScrollState()
      LaunchedEffect(state.fullLiveTranscript) {
        scrollState.animateScrollTo(scrollState.maxValue)
      }

      if (state.phase == CapturePhase.CLEANING_UP) {
        CleaningUpShimmer(transcript = state.fullLiveTranscript)
      } else if (!state.recognizerAvailable || state.phase == CapturePhase.ERROR) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          state.errorMessage?.let { msg ->
            Text(
              text = msg,
              style = MaterialTheme.typography.bodyMedium,
              color = Ember,
            )
          }
          OutlinedTextField(
            value = state.transcript,
            onValueChange = onManualTranscriptChange,
            placeholder = {
              Text("Speak or type naturally, e.g. \"Groceries: milk, eggs, and remind me tomorrow at 6\"")
            },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 120.dp, max = 240.dp),
            shape = RoundedCornerShape(18.dp),
          )
        }
      } else {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp, max = 260.dp)
            .verticalScroll(scrollState),
        ) {
          val text = state.fullLiveTranscript
          if (text.isBlank()) {
            Text(
              text = "Speak naturally…\n\"Buy milk, eggs and bread, and remind me Friday at 6\"",
              style = LiveTranscriptStyle,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
            )
          } else {
            Text(
              text = text,
              style = LiveTranscriptStyle,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
        AnimatedVisibility(
          visible = state.errorMessage != null,
          enter = fadeIn(IosMotion.fade()),
          exit = fadeOut(IosMotion.fade()),
        ) {
          Text(
            text = state.errorMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = Ember,
          )
        }
      }

      // Liquid Glass Controls: Discard | Pause/Resume | Lock | Stop & Save
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        LiquidGlassSurface(
          shape = CircleShape,
          enableBackdropBlur = false,
          modifier = Modifier
            .size(48.dp)
            .iosPressBounce(),
        ) {
          IconButton(onClick = onDiscard, modifier = Modifier.size(48.dp)) {
            Icon(
              imageVector = MurmurIcons.Delete,
              contentDescription = "Discard recording",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (state.recognizerAvailable && state.phase != CapturePhase.ERROR) {
            LiquidGlassSurface(
              shape = CircleShape,
              enableBackdropBlur = false,
              modifier = Modifier
                .size(48.dp)
                .iosPressBounce(),
            ) {
              IconButton(onClick = onPauseResume, modifier = Modifier.size(48.dp)) {
                Icon(
                  imageVector = if (state.phase == CapturePhase.LISTENING) MurmurIcons.Pause else MurmurIcons.Play,
                  contentDescription = if (state.phase == CapturePhase.LISTENING) "Pause" else "Resume",
                )
              }
            }

            LiquidGlassSurface(
              shape = CircleShape,
              accentTint = if (state.isHandsFreeLocked) Mint else MaterialTheme.colorScheme.primary,
              enableBackdropBlur = false,
              modifier = Modifier
                .size(48.dp)
                .iosPressBounce(),
            ) {
              IconButton(onClick = onToggleHandsFreeLock, modifier = Modifier.size(48.dp)) {
                Icon(
                  imageVector = MurmurIcons.Lock,
                  contentDescription = "Toggle hands-free lock",
                  tint = if (state.isHandsFreeLocked) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Button(
          onClick = onStopAndSave,
          enabled = state.phase != CapturePhase.CLEANING_UP,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (state.phase == CapturePhase.LISTENING) Ember else Mint,
            contentColor = Color.White,
          ),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier
            .height(48.dp)
            .iosPressBounce(),
        ) {
          Icon(
            imageVector = MurmurIcons.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("Save", fontWeight = FontWeight.SemiBold)
        }
      }

      if (state.phase == CapturePhase.LISTENING && !state.isHandsFreeLocked) {
        Text(
          text = "Tip: Swipe up on the Orb to lock hands-free · Swipe left to cancel",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
      }
    }
  }
}

@Composable
private fun LiveWaveformBar(
  samples: List<Float>,
  isListening: Boolean,
  isCleaningUp: Boolean,
) {
  val accent by animateColorAsState(
    targetValue = if (isCleaningUp) Mint else if (isListening) Ember else MaterialTheme.colorScheme.outline,
    animationSpec = IosMotion.standard(),
    label = "wave_accent",
  )
  val levelScale by animateFloatAsState(
    targetValue = if (isListening) 1f else 0.35f,
    animationSpec = IosMotion.standard(),
    label = "wave_scale",
  )
  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(30.dp),
  ) {
    val barCount = 48
    val step = size.width / barCount
    val centerY = size.height / 2f

    for (i in 0 until barCount) {
      val sample = (samples.getOrNull(i) ?: 0.08f) * levelScale
      val barHalf = (sample * (size.height * 0.45f)).coerceAtLeast(2.dp.toPx())
      val x = i * step + step / 2f
      drawLine(
        color = accent.copy(alpha = if (i < samples.size) 0.92f else 0.22f),
        start = Offset(x, centerY - barHalf),
        end = Offset(x, centerY + barHalf),
        strokeWidth = (step * 0.46f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
private fun CleaningUpShimmer(transcript: String) {
  val reducedMotion = rememberReducedMotion()
  val infinite = rememberInfiniteTransition(label = "cleanup_shimmer")
  val alpha by infinite.animateFloat(
    initialValue = 0.45f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
    label = "alpha",
  )
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 140.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = MurmurIcons.Sparkles,
        contentDescription = null,
        tint = Mint.copy(alpha = if (reducedMotion) 1f else alpha),
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = "Structuring & cleaning up…",
        style = MaterialTheme.typography.titleMedium,
        color = Mint,
      )
    }
    if (transcript.isNotBlank()) {
      Text(
        text = transcript,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

fun formatElapsed(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%d:%02d", min, sec)
}
