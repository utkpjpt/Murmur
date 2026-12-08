package com.noteflow.app.engine

import com.noteflow.app.model.ShapeKind
import com.noteflow.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class ShapeSnapperTest {

    @Test
    fun snap_detectsStraightLine() {
        val pts = (0..10).map { i ->
            StrokePoint(x = 20f + i * 25f, y = 100f + (if (i % 2 == 0) 2f else -2f))
        }
        val snapped = ShapeSnapper.snap(pts)
        assertEquals(ShapeKind.LINE, snapped.shapeKind)
        assertEquals(2, snapped.points.size)
    }

    @Test
    fun snap_detectsRectangle() {
        val pts = buildList {
            for (x in 0..100 step 10) add(StrokePoint(x.toFloat(), 0f))
            for (y in 0..100 step 10) add(StrokePoint(100f, y.toFloat()))
            for (x in 100 downTo 0 step 10) add(StrokePoint(x.toFloat(), 100f))
            for (y in 100 downTo 0 step 10) add(StrokePoint(0f, y.toFloat()))
        }
        val snapped = ShapeSnapper.snap(pts)
        assertEquals(ShapeKind.RECTANGLE, snapped.shapeKind)
        assertEquals(5, snapped.points.size)
    }

    @Test
    fun snap_detectsOval() {
        val pts = (0..36).map { i ->
            val a = 2.0 * Math.PI * i / 36.0
            StrokePoint(
                x = 200f + 80f * cos(a).toFloat(),
                y = 200f + 60f * sin(a).toFloat()
            )
        }
        val snapped = ShapeSnapper.snap(pts)
        assertEquals(ShapeKind.OVAL, snapped.shapeKind)
        assertTrue(snapped.points.size > 10)
    }

    @Test
    fun isScribbleGesture_detectsZigZagAndIgnoresNormalLine() {
        val scribble = (0..20).map { i ->
            StrokePoint(
                x = if (i % 2 == 0) 100f else 170f,
                y = 100f + i * 3f
            )
        }
        assertTrue(ShapeSnapper.isScribbleGesture(scribble))

        val normalLine = (0..20).map { i -> StrokePoint(50f + i * 15f, 100f) }
        assertFalse(ShapeSnapper.isScribbleGesture(normalLine))
    }

    @Test
    fun intersectsStroke_matchesNearbyPointsOnly() {
        val eraser = listOf(StrokePoint(100f, 100f), StrokePoint(110f, 105f))
        val targetHit = listOf(StrokePoint(50f, 50f), StrokePoint(105f, 102f))
        val targetMiss = listOf(StrokePoint(300f, 300f), StrokePoint(350f, 350f))

        assertTrue(ShapeSnapper.intersectsStroke(eraser, targetHit, threshold = 20f))
        assertFalse(ShapeSnapper.intersectsStroke(eraser, targetMiss, threshold = 20f))
    }
}
