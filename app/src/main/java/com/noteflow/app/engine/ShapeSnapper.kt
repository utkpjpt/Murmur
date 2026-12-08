package com.noteflow.app.engine

import com.noteflow.app.model.ShapeKind
import com.noteflow.app.model.StrokePoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class SnappedShape(
    val shapeKind: ShapeKind,
    val points: List<StrokePoint>
)

object ShapeSnapper {

    /**
     * Converts a rough freehand stroke into a clean line, rectangle, or oval when it matches
     * geometric tolerances, without requiring separate mode switching.
     */
    fun snap(points: List<StrokePoint>): SnappedShape {
        if (points.size < 4) return SnappedShape(ShapeKind.FREEHAND, points)

        val first = points.first()
        val last = points.last()
        val totalLen = pathLength(points)
        if (totalLen < 24f) return SnappedShape(ShapeKind.FREEHAND, points)

        val directDist = hypot(last.x - first.x, last.y - first.y)

        // 1. Straight line check: end-to-end distance is close to total path length
        if (directDist / totalLen >= 0.88f) {
            return SnappedShape(
                shapeKind = ShapeKind.LINE,
                points = listOf(first, last)
            )
        }

        // Closed shape candidates require endpoints reasonably close relative to bounding box
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        for (pt in points) {
            minX = min(minX, pt.x)
            maxX = max(maxX, pt.x)
            minY = min(minY, pt.y)
            maxY = max(maxY, pt.y)
        }
        val width = maxX - minX
        val height = maxY - minY
        val diag = hypot(width, height)
        if (diag < 30f) return SnappedShape(ShapeKind.FREEHAND, points)

        if (directDist > diag * 0.42f) {
            return SnappedShape(ShapeKind.FREEHAND, points)
        }

        // 2. Compare rectangular vs oval fit
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        val rx = max(width / 2f, 1f)
        val ry = max(height / 2f, 1f)

        var ovalErrorSum = 0f
        var rectErrorSum = 0f
        for (pt in points) {
            val normDist = hypot((pt.x - cx) / rx, (pt.y - cy) / ry)
            ovalErrorSum += abs(normDist - 1f)

            val dxEdge = min(abs(pt.x - minX), abs(pt.x - maxX)) / rx
            val dyEdge = min(abs(pt.y - minY), abs(pt.y - maxY)) / ry
            rectErrorSum += min(dxEdge, dyEdge)
        }
        val ovalError = ovalErrorSum / points.size
        val rectError = rectErrorSum / points.size

        return if (rectError < ovalError && rectError < 0.22f) {
            SnappedShape(
                shapeKind = ShapeKind.RECTANGLE,
                points = listOf(
                    StrokePoint(minX, minY),
                    StrokePoint(maxX, minY),
                    StrokePoint(maxX, maxY),
                    StrokePoint(minX, maxY),
                    StrokePoint(minX, minY)
                )
            )
        } else if (ovalError < 0.24f) {
            val ovalPts = buildList {
                val steps = 36
                for (i in 0..steps) {
                    val angle = (2.0 * Math.PI * i / steps)
                    add(
                        StrokePoint(
                            x = cx + rx * cos(angle).toFloat(),
                            y = cy + ry * sin(angle).toFloat()
                        )
                    )
                }
            }
            SnappedShape(shapeKind = ShapeKind.OVAL, points = ovalPts)
        } else {
            SnappedShape(ShapeKind.FREEHAND, points)
        }
    }

    /**
     * Detects rapid zig-zag scribbling (high path length inside a compact area with multiple
     * horizontal direction reversals) so users can erase naturally without switching tools.
     */
    fun isScribbleGesture(points: List<StrokePoint>): Boolean {
        if (points.size < 14) return false
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        for (pt in points) {
            minX = min(minX, pt.x)
            maxX = max(maxX, pt.x)
            minY = min(minY, pt.y)
            maxY = max(maxY, pt.y)
        }
        val diag = hypot(maxX - minX, maxY - minY)
        if (diag < 20f || diag > 280f) return false

        val totalLen = pathLength(points)
        if (totalLen / diag < 3.2f) return false

        var reversals = 0
        var prevDx = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            if (abs(dx) > 3f) {
                if (prevDx != 0f && (dx > 0f) != (prevDx > 0f)) {
                    reversals++
                }
                prevDx = dx
            }
        }
        return reversals >= 3
    }

    fun intersectsStroke(
        eraserPoints: List<StrokePoint>,
        targetPoints: List<StrokePoint>,
        threshold: Float = 24f
    ): Boolean {
        if (eraserPoints.isEmpty() || targetPoints.isEmpty()) return false
        for (ep in eraserPoints) {
            for (tp in targetPoints) {
                if (hypot(ep.x - tp.x, ep.y - tp.y) <= threshold) {
                    return true
                }
            }
        }
        return false
    }

    private fun pathLength(points: List<StrokePoint>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }
}
