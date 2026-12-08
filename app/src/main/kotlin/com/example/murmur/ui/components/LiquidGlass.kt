package com.example.murmur.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.rememberReducedMotion
import kotlinx.coroutines.channels.Channel
import org.intellij.lang.annotations.Language

@Language("AGSL")
private const val LiquidLensShader = """
uniform shader content;
uniform float2 resolution;
uniform float refractionHeight;
uniform float refractionAmount;

half4 main(float2 coord) {
    float2 halfSize = resolution * 0.5;
    float2 centered = coord - halfSize;
    float r = min(halfSize.x, halfSize.y);
    float2 corner = abs(centered) - (halfSize - float2(r));
    float sd = length(max(corner, 0.0)) - r + min(max(corner.x, corner.y), 0.0);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float x = clamp(1.0 - (-sd / max(refractionHeight, 1.0)), 0.0, 1.0);
    float d = (1.0 - sqrt(max(0.0, 1.0 - x * x))) * refractionAmount;
    float2 grad = normalize(centered + float2(0.0001));
    float2 sampleCoord = clamp(coord + d * grad, float2(0.0), resolution - float2(1.0));
    return content.eval(sampleCoord);
}
"""

@Composable
internal fun rememberManagedGraphicsLayer(): GraphicsLayer {
  val graphicsContext = LocalGraphicsContext.current
  val layer = remember(graphicsContext) { graphicsContext.createGraphicsLayer() }
  DisposableEffect(graphicsContext, layer) {
    onDispose { graphicsContext.releaseGraphicsLayer(layer) }
  }
  return layer
}

@Stable
class LiquidGlassBackdropState internal constructor(
  internal val sourceLayer: GraphicsLayer,
) {
  internal var rootOffset: Offset = Offset.Zero
  internal var surfaceColor: Color = Color.Transparent
  private var nextTick = 0L
  internal var frameTick by mutableLongStateOf(0L)
  internal val frameSignal = Channel<Unit>(Channel.CONFLATED)

  internal fun notifyBackdropDrawn() {
    frameSignal.trySend(Unit)
  }

  internal fun advanceFrameTick() {
    frameTick = ++nextTick
  }
}

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
  val sourceLayer = rememberManagedGraphicsLayer()
  val state = remember(sourceLayer) { LiquidGlassBackdropState(sourceLayer) }
  LaunchedEffect(state) {
    for (ignored in state.frameSignal) {
      withFrameNanos {
        state.advanceFrameTick()
      }
    }
  }
  return state
}

fun supportsNativeGlassBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Records background content once per draw pass into [state] so floating Liquid Glass
 * pills, bars, and sheets blur & refract live content behind them at 120 Hz.
 */
@Composable
fun Modifier.liquidGlassBackdropSource(
  state: LiquidGlassBackdropState,
  surfaceColor: Color = Color.Transparent,
): Modifier {
  SideEffect {
    state.surfaceColor = surfaceColor
  }
  if (!supportsNativeGlassBlur()) return this
  return this
    .onGloballyPositioned { coords ->
      if (coords.isAttached) {
        state.rootOffset = coords.positionInRoot()
      }
    }
    .drawWithContent {
      state.sourceLayer.record {
        this@drawWithContent.drawContent()
      }
      drawLayer(state.sourceLayer)
      state.notifyBackdropDrawn()
    }
}

@Composable
fun LiquidGlassBackdropLayer(
  shape: Shape,
  modifier: Modifier = Modifier,
  blurRadius: Dp = 18.dp,
  enableLensRefraction: Boolean = false,
  backdrop: LiquidGlassBackdropState? = LocalLiquidGlassBackdrop.current,
) {
  val activeBackdrop = backdrop?.takeIf { supportsNativeGlassBlur() } ?: return
  val blurPx = with(LocalDensity.current) { blurRadius.toPx().coerceIn(2f, 56f) }
  var elementCoords by remember(activeBackdrop) { mutableStateOf<LayoutCoordinates?>(null) }

  val runtimeShader = remember(enableLensRefraction) {
    if (enableLensRefraction && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      runCatching { RuntimeShader(LiquidLensShader) }.getOrNull()
    } else {
      null
    }
  }

  val fallbackBlurEffect = remember(blurPx) {
    BlurEffect(blurPx, blurPx, TileMode.Clamp)
  }

  Box(
    modifier = modifier
      .onGloballyPositioned { coords ->
        elementCoords = if (coords.isAttached) coords else null
      }
      .graphicsLayer {
        clip = true
        this.shape = shape
        renderEffect = if (runtimeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && size.width > 1f && size.height > 1f) {
          runtimeShader.setFloatUniform("resolution", size.width, size.height)
          runtimeShader.setFloatUniform("refractionHeight", 14.dp.toPx())
          runtimeShader.setFloatUniform("refractionAmount", -10.dp.toPx())
          val blurNative = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
          val shaderNative = AndroidRenderEffect.createRuntimeShaderEffect(runtimeShader, "content")
          AndroidRenderEffect.createChainEffect(shaderNative, blurNative).asComposeRenderEffect()
        } else {
          fallbackBlurEffect
        }
      }
      .drawBehind {
        activeBackdrop.frameTick
        val elementOffset = elementCoords?.takeIf { it.isAttached }?.positionInRoot() ?: return@drawBehind
        if (activeBackdrop.surfaceColor.alpha > 0f) {
          drawRect(activeBackdrop.surfaceColor)
        }
        val dx = elementOffset.x - activeBackdrop.rootOffset.x
        val dy = elementOffset.y - activeBackdrop.rootOffset.y
        translate(left = -dx, top = -dy) {
          drawLayer(activeBackdrop.sourceLayer)
        }
      },
  )
}

/**
 * Apple Liquid Glass surface container:
 * - Real hardware backdrop blur (+ optional AGSL edge lens refraction on Android 13+)
 * - Translucent frosted fill
 * - Diagonal specular sheen + refractive bevel rim
 */
@Composable
fun LiquidGlassSurface(
  shape: Shape,
  modifier: Modifier = Modifier,
  tintColor: Color? = null,
  accentTint: Color = MaterialTheme.colorScheme.primary,
  borderWidth: Dp = 1.dp,
  blurRadius: Dp = 18.dp,
  sheenIntensity: Float = 1f,
  enableBackdropBlur: Boolean = true,
  enableLensRefraction: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
  val resolvedTint = tintColor ?: if (isDark) {
    Color(0xFF262632).copy(alpha = 0.62f)
  } else {
    Color(0xFFFFFFFF).copy(alpha = 0.72f)
  }

  val backdrop = if (enableBackdropBlur && supportsNativeGlassBlur()) LocalLiquidGlassBackdrop.current else null

  Box(modifier = modifier.clip(shape)) {
    if (backdrop != null) {
      LiquidGlassBackdropLayer(
        shape = shape,
        modifier = Modifier.matchParentSize(),
        blurRadius = blurRadius,
        enableLensRefraction = enableLensRefraction,
        backdrop = backdrop,
      )
    }

    Box(
      modifier = Modifier
        .matchParentSize()
        .drawWithCache {
          val outline = shape.createOutline(size, layoutDirection, this)
          val strokePx = borderWidth.toPx()
          val diagEnd = Offset(size.width, size.height)

          val topSheen = Color.White.copy(alpha = (if (isDark) 0.13f else 0.44f) * sheenIntensity)
          val midSheen = Color.White.copy(alpha = (if (isDark) 0.02f else 0.12f) * sheenIntensity)
          val botAccent = accentTint.copy(alpha = (if (isDark) 0.07f else 0.09f) * sheenIntensity)

          val sheenBrush = Brush.linearGradient(
            0f to topSheen,
            0.48f to midSheen,
            1f to botAccent,
            start = Offset.Zero,
            end = diagEnd,
          )

          val rimBrush = Brush.linearGradient(
            0f to Color.White.copy(alpha = if (isDark) 0.34f else 0.85f),
            0.5f to Color.White.copy(alpha = if (isDark) 0.08f else 0.25f),
            1f to accentTint.copy(alpha = if (isDark) 0.22f else 0.30f),
            start = Offset.Zero,
            end = diagEnd,
          )

          val stroke = Stroke(width = strokePx)
          onDrawBehind {
            drawOutline(outline = outline, color = resolvedTint)
            drawOutline(outline = outline, brush = sheenBrush)
            drawOutline(outline = outline, brush = rimBrush, style = stroke)
          }
        },
    )

    content()
  }
}

/**
 * Ambient breathing background glow so Liquid Glass surfaces visibly refract soft depth.
 */
@Composable
fun AmbientLiquidBackground(
  isRecording: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
  val reduceMotion = rememberReducedMotion()
  val infinite = rememberInfiniteTransition(label = "ambient_mesh")
  val drift by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(9000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "drift",
  )
  val t = if (reduceMotion) 0.3f else drift
  val topGlowColor by animateColorAsState(
    targetValue = if (isRecording) Ember else Mint,
    animationSpec = IosMotion.standard(),
    label = "top_glow",
  )

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    val alphaTop = if (isDark) 0.14f else 0.12f
    val alphaBot = if (isDark) 0.10f else 0.08f

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(topGlowColor.copy(alpha = alphaTop), Color.Transparent),
        center = Offset(size.width * (0.22f + 0.14f * t), size.height * (0.14f + 0.04f * t)),
        radius = size.width * 0.85f,
      ),
      radius = size.width * 0.85f,
      center = Offset(size.width * (0.22f + 0.14f * t), size.height * (0.14f + 0.04f * t)),
    )

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFF7B8BFF).copy(alpha = alphaBot), Color.Transparent),
        center = Offset(size.width * (0.82f - 0.12f * t), size.height * (0.78f - 0.06f * t)),
        radius = size.width * 0.9f,
      ),
      radius = size.width * 0.9f,
      center = Offset(size.width * (0.82f - 0.12f * t), size.height * (0.78f - 0.06f * t)),
    )
  }
}

/**
 * iOS-style Liquid Glass toggle switch with spring thumb & translucent bevel.
 */
@Composable
fun LiquidGlassSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduceMotion = rememberReducedMotion()
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
  val trackColor by animateColorAsState(
    targetValue = if (checked) Mint else if (isDark) Color(0xFF3A3A48) else Color(0xFFD5D5DC),
    animationSpec = IosMotion.gate(reduceMotion, IosMotion.select()),
    label = "switch_track",
  )
  val thumbOffset by animateDpAsState(
    targetValue = if (checked) 22.dp else 2.dp,
    animationSpec = IosMotion.gate(reduceMotion, IosMotion.expressive()),
    label = "switch_thumb",
  )

  Box(
    modifier = modifier
      .width(52.dp)
      .height(32.dp)
      .clip(RoundedCornerShape(999.dp))
      .background(trackColor)
      .semantics { role = Role.Switch }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) { onCheckedChange(!checked) },
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier = Modifier
        .offset(x = thumbOffset)
        .size(28.dp)
        .clip(CircleShape)
        .background(Color.White),
    )
  }
}
