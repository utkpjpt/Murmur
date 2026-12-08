package com.example.murmur.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight built-in vector icons so Murmur avoids heavy icon packs and stays well under the 8 MB APK target.
 */
object MurmurIcons {

  val Mic: ImageVector by lazy {
    vectorIcon("Mic") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 14f)
        curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
        verticalLineTo(5f)
        curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
        reflectiveCurveTo(9f, 3.34f, 9f, 5f)
        verticalLineTo(11f)
        curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
        close()
        moveTo(17.3f, 11f)
        curveTo(17.3f, 14f, 14.76f, 16.1f, 12f, 16.1f)
        reflectiveCurveTo(6.7f, 14f, 6.7f, 11f)
        horizontalLineTo(5f)
        curveTo(5f, 14.41f, 7.72f, 17.23f, 11f, 17.72f)
        verticalLineTo(21f)
        horizontalLineTo(13f)
        verticalLineTo(17.72f)
        curveTo(16.28f, 17.23f, 19f, 14.41f, 19f, 11f)
        horizontalLineTo(17.3f)
        close()
      }
    }
  }

  val Keyboard: ImageVector by lazy {
    vectorIcon("Keyboard") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(20f, 5f)
        horizontalLineTo(4f)
        curveTo(2.9f, 5f, 2.01f, 5.9f, 2.01f, 7f)
        lineTo(2f, 17f)
        curveTo(2f, 18.1f, 2.9f, 19f, 4f, 19f)
        horizontalLineTo(20f)
        curveTo(21.1f, 19f, 22f, 18.1f, 22f, 17f)
        verticalLineTo(7f)
        curveTo(22f, 5.9f, 21.1f, 5f, 20f, 5f)
        close()
        moveTo(11f, 8f)
        horizontalLineTo(13f)
        verticalLineTo(10f)
        horizontalLineTo(11f)
        close()
        moveTo(11f, 11f)
        horizontalLineTo(13f)
        verticalLineTo(13f)
        horizontalLineTo(11f)
        close()
        moveTo(8f, 8f)
        horizontalLineTo(10f)
        verticalLineTo(10f)
        horizontalLineTo(8f)
        close()
        moveTo(8f, 11f)
        horizontalLineTo(10f)
        verticalLineTo(13f)
        horizontalLineTo(8f)
        close()
        moveTo(7f, 13f)
        horizontalLineTo(5f)
        verticalLineTo(11f)
        horizontalLineTo(7f)
        close()
        moveTo(7f, 10f)
        horizontalLineTo(5f)
        verticalLineTo(8f)
        horizontalLineTo(7f)
        close()
        moveTo(16f, 17f)
        horizontalLineTo(8f)
        verticalLineTo(15f)
        horizontalLineTo(16f)
        close()
        moveTo(16f, 13f)
        horizontalLineTo(14f)
        verticalLineTo(11f)
        horizontalLineTo(16f)
        close()
        moveTo(16f, 10f)
        horizontalLineTo(14f)
        verticalLineTo(8f)
        horizontalLineTo(16f)
        close()
        moveTo(19f, 13f)
        horizontalLineTo(17f)
        verticalLineTo(11f)
        horizontalLineTo(19f)
        close()
        moveTo(19f, 10f)
        horizontalLineTo(17f)
        verticalLineTo(8f)
        horizontalLineTo(19f)
        close()
      }
    }
  }

  val Search: ImageVector by lazy {
    vectorIcon("Search") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
      ) {
        moveTo(11f, 11f)
        moveToRelative(-6.5f, 0f)
        arcToRelative(6.5f, 6.5f, 0f, true, true, 13f, 0f)
        arcToRelative(6.5f, 6.5f, 0f, true, true, -13f, 0f)
        moveTo(16f, 16f)
        lineTo(20.5f, 20.5f)
      }
    }
  }

  val ArrowBack: ImageVector by lazy {
    vectorIcon("ArrowBack") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(19f, 12f)
        horizontalLineTo(5f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
      }
    }
  }

  val Close: ImageVector by lazy {
    vectorIcon("Close") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
      ) {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
        moveTo(18f, 6f)
        lineTo(6f, 18f)
      }
    }
  }

  val Check: ImageVector by lazy {
    vectorIcon("Check") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(5f, 12.5f)
        lineTo(9.5f, 17f)
        lineTo(19f, 7f)
      }
    }
  }

  val MoreVert: ImageVector by lazy {
    vectorIcon("MoreVert") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 6f); moveToRelative(-1.6f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
        moveTo(12f, 12f); moveToRelative(-1.6f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
        moveTo(12f, 18f); moveToRelative(-1.6f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f); arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
      }
    }
  }

  val Pause: ImageVector by lazy {
    vectorIcon("Pause") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(6f, 5f); horizontalLineTo(10f); verticalLineTo(19f); horizontalLineTo(6f); close()
        moveTo(14f, 5f); horizontalLineTo(18f); verticalLineTo(19f); horizontalLineTo(14f); close()
      }
    }
  }

  val Play: ImageVector by lazy {
    vectorIcon("Play") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close()
      }
    }
  }

  val Stop: ImageVector by lazy {
    vectorIcon("Stop") {
      path(fill = SolidColor(Color.Black)) {
        moveTo(6f, 6f); horizontalLineTo(18f); verticalLineTo(18f); horizontalLineTo(6f); close()
      }
    }
  }

  val Delete: ImageVector by lazy {
    vectorIcon("Delete") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 7f); horizontalLineTo(20f)
        moveTo(9f, 7f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(7f)
        moveTo(6f, 7f); lineTo(7f, 20f); horizontalLineTo(17f); lineTo(18f, 7f)
      }
    }
  }

  val Share: ImageVector by lazy {
    vectorIcon("Share") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(18f, 5f); moveToRelative(-2.5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, 5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, -5f, 0f)
        moveTo(6f, 12f); moveToRelative(-2.5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, 5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, -5f, 0f)
        moveTo(18f, 19f); moveToRelative(-2.5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, 5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, -5f, 0f)
        moveTo(8.3f, 10.8f); lineTo(15.7f, 6.2f)
        moveTo(8.3f, 13.2f); lineTo(15.7f, 17.8f)
      }
    }
  }

  val Undo: ImageVector by lazy {
    vectorIcon("Undo") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(9f, 8f); lineTo(5f, 12f); lineTo(9f, 16f)
        moveTo(5f, 12f); horizontalLineTo(15f)
        curveTo(17.76f, 12f, 20f, 14.24f, 20f, 17f)
      }
    }
  }

  val Bell: ImageVector by lazy {
    vectorIcon("Bell") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(18f, 16f); verticalLineTo(10f)
        curveTo(18f, 6.69f, 15.31f, 4f, 12f, 4f)
        reflectiveCurveTo(6f, 6.69f, 6f, 10f)
        verticalLineTo(16f)
        lineTo(4f, 18f); horizontalLineTo(20f); lineTo(18f, 16f)
        moveTo(10f, 19f); curveTo(10f, 20.1f, 10.9f, 21f, 12f, 21f); reflectiveCurveTo(14f, 20.1f, 14f, 19f)
      }
    }
  }

  val Pin: ImageVector by lazy {
    vectorIcon("Pin") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(15f, 4f); lineTo(19f, 8f); lineTo(15f, 12f); lineTo(16f, 15f); lineTo(9f, 8f); lineTo(12f, 9f); close()
        moveTo(12.5f, 11.5f); lineTo(5f, 19f)
      }
    }
  }

  val Lock: ImageVector by lazy {
    vectorIcon("Lock") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(6f, 11f); horizontalLineTo(18f); verticalLineTo(20f); horizontalLineTo(6f); close()
        moveTo(8f, 11f); verticalLineTo(8f); curveTo(8f, 5.79f, 9.79f, 4f, 12f, 4f); reflectiveCurveTo(16f, 5.79f, 16f, 8f); verticalLineTo(11f)
      }
    }
  }

  val AudioWave: ImageVector by lazy {
    vectorIcon("AudioWave") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
      ) {
        moveTo(4f, 10f); verticalLineTo(14f)
        moveTo(8f, 7f); verticalLineTo(17f)
        moveTo(12f, 4f); verticalLineTo(20f)
        moveTo(16f, 8f); verticalLineTo(16f)
        moveTo(20f, 10f); verticalLineTo(14f)
      }
    }
  }

  val Settings: ImageVector by lazy {
    vectorIcon("Settings") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 12f); moveToRelative(-3f, 0f); arcToRelative(3f, 3f, 0f, true, true, 6f, 0f); arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
        moveTo(12f, 3f); verticalLineTo(5f)
        moveTo(12f, 19f); verticalLineTo(21f)
        moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
        moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
        moveTo(3f, 12f); horizontalLineTo(5f)
        moveTo(19f, 12f); horizontalLineTo(21f)
        moveTo(4.93f, 19.07f); lineTo(6.34f, 17.66f)
        moveTo(17.66f, 6.34f); lineTo(19.07f, 4.93f)
      }
    }
  }

  val Sparkles: ImageVector by lazy {
    vectorIcon("Sparkles") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 3f); lineTo(13.8f, 8.2f); lineTo(19f, 10f); lineTo(13.8f, 11.8f); lineTo(12f, 17f); lineTo(10.2f, 11.8f); lineTo(5f, 10f); lineTo(10.2f, 8.2f); close()
        moveTo(19f, 16f); lineTo(19.7f, 18f); lineTo(21.7f, 18.7f); lineTo(19.7f, 19.4f); lineTo(19f, 21.4f); lineTo(18.3f, 19.4f); lineTo(16.3f, 18.7f); lineTo(18.3f, 18f); close()
      }
    }
  }

  val Archive: ImageVector by lazy {
    vectorIcon("Archive") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(3f, 5f); horizontalLineTo(21f); verticalLineTo(9f); horizontalLineTo(3f); close()
        moveTo(5f, 9f); verticalLineTo(19f); horizontalLineTo(19f); verticalLineTo(9f)
        moveTo(10f, 13f); horizontalLineTo(14f)
      }
    }
  }

  val BulletList: ImageVector by lazy {
    vectorIcon("BulletList") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
      ) {
        moveTo(9f, 6f); horizontalLineTo(20f)
        moveTo(9f, 12f); horizontalLineTo(20f)
        moveTo(9f, 18f); horizontalLineTo(20f)
        moveTo(4f, 6f); horizontalLineTo(4.5f)
        moveTo(4f, 12f); horizontalLineTo(4.5f)
        moveTo(4f, 18f); horizontalLineTo(4.5f)
      }
    }
  }

  val CheckboxIcon: ImageVector by lazy {
    vectorIcon("CheckboxIcon") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 4f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(4f); close()
        moveTo(8f, 12f); lineTo(11f, 15f); lineTo(16.5f, 9f)
      }
    }
  }

  private fun vectorIcon(
    name: String,
    block: ImageVector.Builder.() -> Unit,
  ): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply(block).build()
}
