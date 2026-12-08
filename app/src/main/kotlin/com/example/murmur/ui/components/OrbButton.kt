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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.rememberReducedMotion
import kotlin.math.abs

/**
 * Murmur's signature Liquid Glass Orb mic control.
 * - Idle: soft glass dome with breathing Mint aura and specular rim arc.
 * - Recording: fluid Ember core with multi-ring voice-reactive ripples.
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
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
  val lockThresholdPx = with(density) { 64.dp.toPx() }
  val cancelThresholdPx = with(density) { 76.dp.toPx() }

  var isPressed by remember { mutableStateOf(false) }

  val infiniteTransition = rememberInfiniteTransition(label = "orb_breath")
  val breath by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "breath",
  )

  val animatedRms by animateFloatAsState(
    targetValue = if (isRecording) rmsLevel.coerceIn(0f, 1f) else 0f,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 540f),
    label = "rms",
  )

  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.92f else 1f,
    animationSpec = IosMotion.gate(reducedMotion, IosMotion.press()),
    label = "press_scale",
  )

  val collapseScale by animateFloatAsState(
    targetValue = if (isSaving) 0.5f else 1f,
    animationSpec = IosMotion.gate(reducedMotion, IosMotion.expressive()),
    label = "collapse",
  )

  val idleCoreColor = if (isDark) Color(0xFF282834) else Color(0xFFFDFBF8)
  val coreColor by animateColorAsState(
    targetValue = if (isRecording) Ember else idleCoreColor,
    animationSpec = IosMotion.gate(reducedMotion, IosMotion.emphasis()),
    label = "core_color",
  )
  val glowColor = if (isRecording) Ember else Mint

  Box(
    modifier = modifier
      .size(size + 40.dp)
      .graphicsLayer {
        val s = pressScale * collapseScale
        scaleX = s
        scaleY = s
      }
      .semantics {
        role = Role.Button
        contentDescription = if (isRecording) "Stop recording" else "Start voice note"
      }
      .pointerInput(isRecording) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          isPressed = true
          val startPos = down.position
          val downTime = System.currentTimeMillis()
          var holdTriggered = false
          var lockedBySwipe = false
          var cancelledBySwipe = false

          try {
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull() ?: break
              if (!change.pressed) {
                if (cancelledBySwipe || lockedBySwipe) break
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
          } finally {
            isPressed = false
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size + 40.dp)) {
      val center = this.center
      val baseRadius = size.toPx() / 2f
      val activePulse = if (reducedMotion) 0f else if (isRecording) animatedRms * 20.dp.toPx() else breath * 8.dp.toPx()

      // Outer breathing / voice-reactive radial halo
      val outerRadius = baseRadius + 12.dp.toPx() + activePulse
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            glowColor.copy(alpha = if (isRecording) 0.42f else 0.24f),
            Color.Transparent,
          ),
          center = center,
          radius = outerRadius,
        ),
        radius = outerRadius,
        center = center,
      )

      if (isRecording && !reducedMotion) {
        val ripple1 = baseRadius + 5.dp.toPx() + animatedRms * 11.dp.toPx()
        val ripple2 = baseRadius + 10.dp.toPx() + animatedRms * 17.dp.toPx()
        drawCircle(color = Ember.copy(alpha = 0.26f), radius = ripple1, center = center)
        drawCircle(
          color = Ember.copy(alpha = 0.14f),
          radius = ripple2,
          center = center,
          style = Stroke(width = 1.5.dp.toPx()),
        )
      }

      // Main Liquid Glass Orb dome
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            coreColor.copy(alpha = if (isRecording) 1f else 0.92f),
            coreColor,
          ),
          center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.32f),
          radius = baseRadius * 1.4f,
        ),
        radius = baseRadius,
        center = center,
      )

      // Top glass specular sheen gradient inside the orb
      drawCircle(
        brush = Brush.linearGradient(
          colors = listOf(
            Color.White.copy(alpha = if (isRecording) 0.32f else if (isDark) 0.22f else 0.85f),
            Color.Transparent,
            glowColor.copy(alpha = 0.14f),
          ),
          start = Offset(center.x - baseRadius, center.y - baseRadius),
          end = Offset(center.x + baseRadius, center.y + baseRadius),
        ),
        radius = baseRadius,
        center = center,
      )

      // Specular bevel ring
      drawCircle(
        brush = Brush.linearGradient(
          colors = listOf(
            Color.White.copy(alpha = if (isRecording) 0.55f else if (isDark) 0.40f else 0.90f),
            glowColor.copy(alpha = if (isRecording) 0.45f else 0.50f),
          ),
          start = Offset(center.x - baseRadius, center.y - baseRadius),
          end = Offset(center.x + baseRadius, center.y + baseRadius),
        ),
        radius = baseRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx()),
      )

      // Subtle curved specular highlight arc on upper-left rim
      drawArc(
        color = Color.White.copy(alpha = if (isRecording) 0.45f else 0.35f),
        startAngle = 205f,
        sweepAngle = 75f,
        useCenter = false,
        topLeft = Offset(center.x - baseRadius + 4.dp.toPx(), center.y - baseRadius + 4.dp.toPx()),
        size = Size((baseRadius - 4.dp.toPx()) * 2f, (baseRadius - 4.dp.toPx()) * 2f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    Icon(
      imageVector = if (isRecording) MurmurIcons.Stop else MurmurIcons.Mic,
      contentDescription = null,
      tint = if (isRecording) Color.White else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.size(if (isRecording) 26.dp else 28.dp),
    )
  }
}
