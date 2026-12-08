package com.noteflow.app.ui.studio

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noteflow.app.engine.PdfImportExport
import com.noteflow.app.model.InkStroke
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.StrokePoint
import com.noteflow.app.model.TextBlock
import com.noteflow.app.model.ToolType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun InkCanvasBoard(
    page: NotePage,
    strokes: List<InkStroke>,
    textBlocks: List<TextBlock>,
    selectedTool: ToolType,
    selectedColorArgb: Long,
    strokeWidth: Float,
    stylusOnlyDrawing: Boolean,
    darkPaper: Boolean,
    onCommitStroke: (points: List<StrokePoint>, heldAtEnd: Boolean) -> Unit,
    onTapToAddText: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember(page.index) { mutableFloatStateOf(1f) }
    var pan by remember(page.index) { mutableStateOf(Offset.Zero) }

    val activePoints = remember { mutableStateListOf<StrokePoint>() }
    var lastMoveTime by remember { mutableStateOf(0L) }
    var lastMovePos by remember { mutableStateOf(Offset.Zero) }
    var heldAtEnd by remember { mutableStateOf(false) }

    var pdfBitmap by remember(page.pdfSourceUri, page.pdfPageIndex) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(page.pdfSourceUri, page.pdfPageIndex) {
        val uri = page.pdfSourceUri
        val pIdx = page.pdfPageIndex
        pdfBitmap = if (uri != null && pIdx != null) {
            withContext(Dispatchers.IO) {
                PdfImportExport.renderPdfPageBitmap(uri, pIdx, widthPx = 1080)
            }
        } else {
            null
        }
    }

    val paperBg = if (darkPaper) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val guideColor = if (darkPaper) Color(0xFF1E293B) else Color(0xFFE2E8F0)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (darkPaper) Color(0xFF020617) else Color(0xFFE2E8F0))
            .clipToBounds()
            // Multi-touch pan & zoom (active when PAN_ZOOM tool is selected OR 2 fingers / stylusOnly)
            .pointerInput(selectedTool, stylusOnlyDrawing) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    if (selectedTool == ToolType.PAN_ZOOM || stylusOnlyDrawing) {
                        val newScale = (scale * zoomChange).coerceIn(0.6f, 4f)
                        scale = newScale
                        pan += panChange
                    }
                }
            }
            // Drawing / Tap-to-Type input handler
            .pointerInput(selectedTool, stylusOnlyDrawing, page.index) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        if (changes.isEmpty()) continue

                        // If two or more fingers touch, defer to transform gesture
                        if (changes.size > 1) {
                            activePoints.clear()
                            continue
                        }

                        val change = changes.first()
                        val isStylus = change.type == PointerType.Stylus || change.type == PointerType.Eraser
                        if (stylusOnlyDrawing && !isStylus) {
                            continue
                        }
                        if (selectedTool == ToolType.PAN_ZOOM) {
                            continue
                        }

                        val canvasPos = (change.position - pan) / scale

                        if (selectedTool == ToolType.TEXT) {
                            if (event.type == PointerEventType.Press) {
                                change.consume()
                                onTapToAddText(canvasPos.x, canvasPos.y)
                            }
                            continue
                        }

                        when (event.type) {
                            PointerEventType.Press -> {
                                change.consume()
                                activePoints.clear()
                                activePoints.add(StrokePoint(canvasPos.x, canvasPos.y, change.pressure))
                                lastMoveTime = System.currentTimeMillis()
                                lastMovePos = canvasPos
                                heldAtEnd = false
                            }

                            PointerEventType.Move -> {
                                change.consume()
                                val now = System.currentTimeMillis()
                                val dist = hypot(canvasPos.x - lastMovePos.x, canvasPos.y - lastMovePos.y)
                                if (dist > 6f) {
                                    lastMoveTime = now
                                    lastMovePos = canvasPos
                                    heldAtEnd = false
                                    activePoints.add(StrokePoint(canvasPos.x, canvasPos.y, change.pressure))
                                } else if (now - lastMoveTime > 380L && activePoints.size >= 4) {
                                    heldAtEnd = true
                                }
                            }

                            PointerEventType.Release -> {
                                change.consume()
                                val now = System.currentTimeMillis()
                                if (now - lastMoveTime > 320L && activePoints.size >= 4) {
                                    heldAtEnd = true
                                }
                                if (activePoints.isNotEmpty()) {
                                    onCommitStroke(activePoints.toList(), heldAtEnd)
                                    activePoints.clear()
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = pan.x
                    translationY = pan.y
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(paperBg)
            ) {
                val bmp = pdfBitmap
                if (bmp != null) {
                    val targetH = (size.width * bmp.height / bmp.width.coerceAtLeast(1)).roundToInt()
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstSize = IntSize(size.width.roundToInt(), targetH)
                    )
                } else {
                    drawTemplateGuides(page.template, guideColor)
                }

                // Committed strokes
                strokes.forEach { stroke ->
                    drawInkStroke(
                        points = stroke.points,
                        color = Color(stroke.colorArgb),
                        width = stroke.strokeWidth,
                        alpha = stroke.alpha,
                        tool = stroke.tool
                    )
                }

                // Live active stroke preview
                if (activePoints.isNotEmpty()) {
                    val previewColor = if (selectedTool == ToolType.ERASER) {
                        Color(0xFFEF4444)
                    } else {
                        Color(selectedColorArgb)
                    }
                    val previewAlpha = when (selectedTool) {
                        ToolType.HIGHLIGHTER -> 0.35f
                        ToolType.ERASER -> 0.45f
                        else -> 1f
                    }
                    drawInkStroke(
                        points = activePoints,
                        color = previewColor,
                        width = strokeWidth,
                        alpha = previewAlpha,
                        tool = selectedTool
                    )
                }
            }

            // Text blocks rendered in canvas coordinate space
            val density = LocalDensity.current
            textBlocks.forEach { block ->
                Surface(
                    modifier = Modifier.offset {
                        IntOffset(block.x.roundToInt(), block.y.roundToInt())
                    },
                    color = if (darkPaper) Color(0xCC1E293B) else Color(0xE6F8FAFC),
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 1.dp
                ) {
                    Text(
                        text = block.text,
                        color = if (darkPaper) Color(0xFFF1F5F9) else Color(block.colorArgb),
                        fontSize = with(density) { block.fontSizeSp.sp },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawTemplateGuides(template: PaperTemplate, guideColor: Color) {
    when (template) {
        PaperTemplate.BLANK -> Unit
        PaperTemplate.RULED -> {
            var y = 90f
            while (y < size.height) {
                drawLine(guideColor, Offset(36f, y), Offset(size.width - 36f, y), strokeWidth = 1.5f)
                y += 56f
            }
        }
        PaperTemplate.GRID -> {
            var x = 44f
            while (x < size.width) {
                drawLine(guideColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.2f)
                x += 44f
            }
            var y = 44f
            while (y < size.height) {
                drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
                y += 44f
            }
        }
        PaperTemplate.DOTTED -> {
            var x = 44f
            while (x < size.width) {
                var y = 44f
                while (y < size.height) {
                    drawCircle(guideColor, radius = 2.5f, center = Offset(x, y))
                    y += 44f
                }
                x += 44f
            }
        }
        PaperTemplate.CORNELL -> {
            val accent = guideColor.copy(alpha = 0.9f)
            val cueX = size.width * 0.28f
            val summaryY = size.height * 0.80f
            drawLine(accent, Offset(cueX, 90f), Offset(cueX, summaryY), strokeWidth = 3f)
            drawLine(accent, Offset(32f, summaryY), Offset(size.width - 32f, summaryY), strokeWidth = 3f)
            var y = 110f
            while (y < summaryY) {
                drawLine(guideColor, Offset(32f, y), Offset(size.width - 32f, y), strokeWidth = 1.5f)
                y += 56f
            }
        }
        PaperTemplate.MUSIC_STAFF -> {
            var groupY = 100f
            while (groupY < size.height - 100f) {
                for (line in 0 until 5) {
                    val y = groupY + line * 16f
                    drawLine(guideColor, Offset(48f, y), Offset(size.width - 48f, y), strokeWidth = 1.5f)
                }
                groupY += 140f
            }
        }
    }
}

private fun DrawScope.drawInkStroke(
    points: List<StrokePoint>,
    color: Color,
    width: Float,
    alpha: Float,
    tool: ToolType
) {
    if (points.isEmpty()) return
    val drawColor = color.copy(alpha = alpha)
    if (points.size == 1) {
        drawCircle(drawColor, radius = width / 2f, center = Offset(points[0].x, points[0].y))
        return
    }

    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val midX = (prev.x + cur.x) / 2f
            val midY = (prev.y + cur.y) / 2f
            quadraticTo(prev.x, prev.y, midX, midY)
        }
        lineTo(points.last().x, points.last().y)
    }

    val effectiveWidth = if (tool == ToolType.CALLIGRAPHY) {
        val avgPressure = points.map { it.pressure }.average().toFloat().coerceIn(0.4f, 1.5f)
        width * (0.7f + avgPressure * 0.6f)
    } else {
        width
    }

    drawPath(
        path = path,
        color = drawColor,
        style = Stroke(
            width = effectiveWidth,
            cap = if (tool == ToolType.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
