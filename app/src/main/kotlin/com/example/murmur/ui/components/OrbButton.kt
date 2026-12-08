package com.example.murmur.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.rememberReducedMotion
import kotlin.math.abs

/**
 * Murmur's signature Orb mic control.
 * - Idle: soft breathing glow.
 * - Recording: Ember pulse reactive to [rmsLevel].
 * - Gestures: tap to toggle, or hold to talk (drag up to lock hands-free, drag left to cancel).
 */
@Composable
fun OrbButton(
  isRecording: Boolean,
  isSaving: Boolean = false,
  rmsLevel: Float = 0f,
  size: Dp = 76.dp,
  onTapToggle: () -> Unit,
  onHoldStart: () -> Unit,
  onHoldReleaseSave: () -> Unit,
  onSwipeUpLock: () -> Unit,
  onSwipeLeftCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberReducedMotion()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val lockThresholdPx = with(density) { 64.dp.toPx() }
  val cancelThresholdPx = with(density) { 76.dp.toPx() }

  val infiniteTransition = rememberInfiniteTransition(label = "orb_breath")
  val breath by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "breath",
  )

  val animatedRms by animateFloatAsState(
    targetValue = if (isRecording) rmsLevel.coerceIn(0f, 1f) else 0f,
    animationSpec = spring(stiffness = 500f),
    label = "rms",
  )

  val collapseScale by animateFloatAsState(
    targetValue = if (isSaving) 0.5f else 1f,
    animationSpec = tween(220),
    label = "collapse",
  )

  val idleCoreColor = MaterialTheme.colorScheme.surfaceContainerHigh
  val coreColor by animateColorAsState(
    targetValue = if (isRecording) Ember else idleCoreColor,
    animationSpec = tween(200),
    label = "core_color",
  )
  val glowColor = if (isRecording) Ember else Mint

  Box(
    modifier = modifier
      .size(size + 36.dp)
      .semantics {
        role = Role.Button
        contentDescription = if (isRecording) "Stop recording" else "Start voice note"
      }
      .pointerInput(isRecording) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val startPos = down.position
          val downTime = System.currentTimeMillis()
          var holdTriggered = false
          var lockedBySwipe = false
          var cancelledBySwipe = false

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: break
            if (!change.pressed) {
              if (cancelledBySwipe || lockedBySwipe) {
                break
              }
              val heldMs = System.currentTimeMillis() - downTime
              if (holdTriggered && heldMs >= 320L) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onHoldReleaseSave()
              } else {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTapToggle()
              }
              break
            }

            val heldMs = System.currentTimeMillis() - downTime
            if (!holdTriggered && !isRecording && heldMs >= 260L) {
              holdTriggered = true
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onHoldStart()
            }

            val dx = change.position.x - startPos.x
            val dy = change.position.y - startPos.y

            if ((isRecording || holdTriggered) && !lockedBySwipe && dy < -lockThresholdPx && abs(dy) > abs(dx)) {
              lockedBySwipe = true
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onSwipeUpLock()
            } else if ((isRecording || holdTriggered) && !cancelledBySwipe && dx < -cancelThresholdPx && abs(dx) > abs(dy)) {
              cancelledBySwipe = true
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onSwipeLeftCancel()
            }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size + 36.dp)) {
      val center = this.center
      val baseRadius = (size.toPx() / 2f) * collapseScale
      val activePulse = if (reducedMotion) 0f else if (isRecording) animatedRms * 18.dp.toPx() else breath * 7.dp.toPx()

      // Outer breathing / voice-reactive halo
      val outerRadius = baseRadius + 10.dp.toPx() + activePulse
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            glowColor.copy(alpha = if (isRecording) 0.36f else 0.20f),
            Color.Transparent,
          ),
          center = center,
          radius = outerRadius,
        ),
        radius = outerRadius,
        center = center,
      )

      if (isRecording && !reducedMotion) {
        val rippleRadius = baseRadius + 4.dp.toPx() + animatedRms * 10.dp.toPx()
        drawCircle(
          color = Ember.copy(alpha = 0.28f),
          radius = rippleRadius,
          center = center,
        )
      }

      // Main tactile Orb sphere
      drawCircle(
        color = coreColor,
        radius = baseRadius,
        center = center,
      )

      if (!isRecording) {
        drawCircle(
          color = Mint.copy(alpha = 0.45f),
          radius = baseRadius,
          center = center,
          style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
        )
      }
    }

    Icon(
      imageVector = if (isRecording) MurmurIcons.Stop else MurmurIcons.Mic,
      contentDescription = null,
      tint = if (isRecording) Color.White else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.size(if (isRecording) 26.dp else 28.dp),
    )
  }
}
