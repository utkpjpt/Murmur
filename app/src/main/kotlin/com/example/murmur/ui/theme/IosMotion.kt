package com.example.murmur.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.draw.drawWithContent
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * iOS-inspired spring physics & motion curves adapted from Melora's MotionTokens / IosOverscroll.
 * Springs preserve velocity on interruption so gestures and transitions feel liquid and continuous.
 */
object IosMotion {
  const val StandardStiffness = 158f
  const val SheetStiffness = 360f
  const val SelectStiffness = 750f
  const val PressStiffness = 1220f
  const val AppearStiffness = 450f
  const val PushMillis = 300
  const val PushParallax = 0.28f

  val PushEasing: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
  val MorphEasing: Easing = CubicBezierEasing(0.3f, 0.5f, 0.4f, 1f)

  fun <T> standard(): FiniteAnimationSpec<T> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = StandardStiffness)

  fun <T> emphasis(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.82f, stiffness = StandardStiffness)

  fun <T> expressive(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.74f, stiffness = 240f)

  fun <T> select(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.76f, stiffness = SelectStiffness)

  fun <T> press(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.72f, stiffness = PressStiffness)

  fun <T> appear(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.84f, stiffness = AppearStiffness)

  fun <T> sheet(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.86f, stiffness = SheetStiffness)

  fun <T> push(): FiniteAnimationSpec<T> =
    tween(durationMillis = PushMillis, easing = PushEasing)

  fun pushOffset(): FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = PushMillis, easing = PushEasing)

  fun <T> fade(): FiniteAnimationSpec<T> =
    tween(durationMillis = 200, easing = MorphEasing)

  fun <T> gate(reduceMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (reduceMotion) snap() else spec

  fun parallaxOffset(fullWidth: Int): Int = -(fullWidth * PushParallax).toInt()
}

/**
 * Adds tactile iOS press scale-down + subtle liquid sheen highlight centered at the finger.
 */
fun Modifier.iosPressBounce(
  enabled: Boolean = true,
  pressedScale: Float = 0.968f,
  sheenAlpha: Float = 0.12f,
): Modifier = composed {
  if (!enabled) return@composed this
  val reduceMotion = rememberReducedMotion()
  val scope = rememberCoroutineScope()
  val scaleAnim = remember { Animatable(1f) }
  val sheenAnim = remember { Animatable(0f) }
  val touchPoint = remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }

  this
    .graphicsLayer {
      scaleX = scaleAnim.value
      scaleY = scaleAnim.value
    }
    .drawWithContent {
      drawContent()
      val alpha = sheenAnim.value
      if (alpha > 0.01f) {
        val center = if (touchPoint.value == Offset.Zero) this.center else touchPoint.value
        val radius = (size.maxDimension * 0.75f).coerceAtLeast(1f)
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(
              Color.White.copy(alpha = sheenAlpha * alpha),
              Color.Transparent,
            ),
            center = center,
            radius = radius,
          ),
          blendMode = BlendMode.Plus,
        )
      }
    }
    .pointerInput(reduceMotion) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        touchPoint.value = down.position
        scope.launch {
          launch {
            scaleAnim.animateTo(
              if (reduceMotion) 1f else pressedScale,
              IosMotion.gate(reduceMotion, IosMotion.press()),
            )
          }
          launch { sheenAnim.animateTo(1f, tween(120)) }
        }
        do {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          event.changes.firstOrNull()?.let { touchPoint.value = it.position }
        } while (event.changes.any { it.pressed })
        scope.launch {
          launch {
            scaleAnim.animateTo(
              1f,
              IosMotion.gate(reduceMotion, IosMotion.expressive()),
            )
          }
          launch { sheenAnim.animateTo(0f, tween(220)) }
        }
      }
    }
}

private const val RubberBandConstant = 0.55f
private const val FallbackContainerPx = 2000f
private const val BounceSpringStiffness = 247f
private const val HighVelocityThreshold = 5000f
private const val HighVelocityBounceStiffness = 130f

private fun rubberBand(rawDistance: Float, containerPx: Float): Float {
  val dim = if (containerPx > 0f) containerPx else FallbackContainerPx
  val d = abs(rawDistance)
  val banded = (1f - 1f / (d * RubberBandConstant / dim + 1f)) * dim / RubberBandConstant
  return banded * sign(rawDistance)
}

@Composable
fun rememberIosOverscrollEffect(): OverscrollEffect? {
  val reduceMotion = rememberReducedMotion()
  if (reduceMotion) return null
  return remember { IosOverscrollEffect() }
}

/**
 * UIKit rubber-band list overscroll for LazyColumn / scrollable containers.
 */
class IosOverscrollEffect : OverscrollEffect {
  private val rawPullY = mutableFloatStateOf(0f)
  private val returnPullY = mutableFloatStateOf(0f)
  private var containerHeightPx = 0f
  private var gestureGeneration = 0L
  private var reboundGeneration = 0L
  private var reboundJob: Job? = null

  private val drawOffsetY: Float
    get() = rubberBand(rawPullY.floatValue + returnPullY.floatValue, containerHeightPx)

  override val isInProgress: Boolean
    get() = rawPullY.floatValue != 0f

  override fun applyToScroll(
    delta: Offset,
    source: NestedScrollSource,
    performScroll: (Offset) -> Offset,
  ): Offset {
    if (source == NestedScrollSource.UserInput) {
      gestureGeneration++
      if (reboundJob == null && returnPullY.floatValue != 0f) startRebound(0f)
    }
    val payDownY = payDown(rawPullY, delta.y)
    val remaining = Offset(delta.x, delta.y - payDownY)
    val consumed = performScroll(remaining)
    val leftover = remaining - consumed
    var stretchY = 0f
    if (source == NestedScrollSource.UserInput && leftover.y != 0f) {
      rawPullY.floatValue += leftover.y
      stretchY = leftover.y
    }
    return Offset(consumed.x, consumed.y + payDownY + stretchY)
  }

  private fun payDown(pull: androidx.compose.runtime.MutableFloatState, delta: Float): Float {
    val current = pull.floatValue
    if (current == 0f || delta == 0f || sign(delta) == sign(current)) return 0f
    val target = current + delta
    val settled = if (sign(target) != sign(current)) 0f else target
    pull.floatValue = settled
    return settled - current
  }

  override suspend fun applyToFling(
    velocity: Velocity,
    performFling: suspend (Velocity) -> Velocity,
  ) {
    val releasedGesture = gestureGeneration
    val consumed = performFling(velocity)
    if (releasedGesture != gestureGeneration || !overscrollNode.isAttached) return
    val leftoverY = velocity.y - consumed.y
    if (rawPullY.floatValue == 0f && returnPullY.floatValue == 0f && leftoverY == 0f) return
    startRebound(leftoverY)
  }

  private fun startRebound(leftoverVelocity: Float) {
    if (!overscrollNode.isAttached) return
    reboundGeneration++
    reboundJob?.cancel()
    returnPullY.floatValue += rawPullY.floatValue
    rawPullY.floatValue = 0f
    val gen = reboundGeneration
    reboundJob = overscrollNode.coroutineScope.launch {
      try {
        coroutineScope {
          val seed = leftoverVelocity.coerceIn(-8000f, 8000f)
          val stiffness = if (abs(seed) > HighVelocityThreshold) HighVelocityBounceStiffness else BounceSpringStiffness
          animate(
            initialValue = returnPullY.floatValue,
            targetValue = 0f,
            initialVelocity = seed,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness),
          ) { v, _ -> returnPullY.floatValue = v }
        }
      } finally {
        if (gen == reboundGeneration) {
          returnPullY.floatValue = 0f
          reboundJob = null
        }
      }
    }
  }

  private val overscrollNode = object : Modifier.Node(), LayoutModifierNode, PointerInputModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
      val placeable = measurable.measure(constraints)
      containerHeightPx = placeable.height.toFloat()
      return layout(placeable.width, placeable.height) {
        placeable.placeRelativeWithLayer(0, 0) {
          val y = drawOffsetY
          if (y != 0f) translationY = y
        }
      }
    }

    override fun onPointerEvent(
      pointerEvent: androidx.compose.ui.input.pointer.PointerEvent,
      pass: PointerEventPass,
      bounds: IntSize,
    ) {
      if (pass != PointerEventPass.Initial) return
      if (pointerEvent.changes.any { it.pressed && !it.previousPressed }) {
        gestureGeneration++
        reboundGeneration++
        reboundJob?.cancel()
        reboundJob = null
        returnPullY.floatValue += rawPullY.floatValue
        rawPullY.floatValue = 0f
      } else if (pointerEvent.changes.none { it.pressed } && rawPullY.floatValue == 0f && returnPullY.floatValue != 0f) {
        if (reboundJob == null) startRebound(0f)
      }
    }

    override fun onCancelPointerInput() = Unit
  }

  override val node: DelegatableNode get() = overscrollNode
}
