package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.StickerKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object StickerRenderer {

  fun drawSticker(
    canvas: Canvas,
    kind: StickerKind,
    w: Float,
    h: Float,
    primaryColor: Int,
    accentColor: Int,
    paint: Paint,
  ) {
    val hw = w / 2f
    val hh = h / 2f
    val s = min(w, h)
    val accent = if (Color.alpha(accentColor) > 0 && accentColor != primaryColor) {
      accentColor
    } else {
      shiftLightness(primaryColor, 1.32f)
    }

    paint.style = Paint.Style.FILL
    paint.isAntiAlias = true

    when (kind) {
      StickerKind.ROCKET -> {
        // Fins
        paint.color = accent
        val fins = Path().apply {
          moveTo(-s * 0.18f, s * 0.1f)
          lineTo(-s * 0.36f, s * 0.32f)
          lineTo(-s * 0.1f, s * 0.28f)
          close()
          moveTo(s * 0.18f, s * 0.1f)
          lineTo(s * 0.36f, s * 0.32f)
          lineTo(s * 0.1f, s * 0.28f)
          close()
        }
        canvas.drawPath(fins, paint)
        // Flame
        paint.color = Color.rgb(255, 179, 44)
        val flame = Path().apply {
          moveTo(-s * 0.09f, s * 0.28f)
          quadTo(0f, s * 0.52f, s * 0.09f, s * 0.28f)
          close()
        }
        canvas.drawPath(flame, paint)
        // Body
        paint.color = primaryColor
        val body = Path().apply {
          moveTo(0f, -s * 0.44f)
          quadTo(s * 0.25f, -s * 0.1f, s * 0.15f, s * 0.28f)
          lineTo(-s * 0.15f, s * 0.28f)
          quadTo(-s * 0.25f, -s * 0.1f, 0f, -s * 0.44f)
          close()
        }
        canvas.drawPath(body, paint)
        // Window
        paint.color = Color.WHITE
        canvas.drawCircle(0f, -s * 0.08f, s * 0.09f, paint)
        paint.color = Color.rgb(56, 189, 248)
        canvas.drawCircle(0f, -s * 0.08f, s * 0.058f, paint)
      }

      StickerKind.SPARKLE -> {
        paint.color = primaryColor
        drawFourPointStar(canvas, 0f, 0f, s * 0.44f, s * 0.14f, paint)
        paint.color = accent
        drawFourPointStar(canvas, -s * 0.28f, -s * 0.26f, s * 0.15f, s * 0.045f, paint)
        drawFourPointStar(canvas, s * 0.29f, s * 0.25f, s * 0.13f, s * 0.04f, paint)
      }

      StickerKind.CROWN -> {
        paint.color = primaryColor
        val path = Path().apply {
          moveTo(-s * 0.38f, s * 0.26f)
          lineTo(-s * 0.42f, -s * 0.22f)
          lineTo(-s * 0.18f, s * 0.02f)
          lineTo(0f, -s * 0.32f)
          lineTo(s * 0.18f, s * 0.02f)
          lineTo(s * 0.42f, -s * 0.22f)
          lineTo(s * 0.38f, s * 0.26f)
          close()
        }
        canvas.drawPath(path, paint)
        paint.color = accent
        canvas.drawCircle(-s * 0.42f, -s * 0.24f, s * 0.055f, paint)
        canvas.drawCircle(0f, -s * 0.34f, s * 0.065f, paint)
        canvas.drawCircle(s * 0.42f, -s * 0.24f, s * 0.055f, paint)
        canvas.drawRoundRect(RectF(-s * 0.38f, s * 0.2f, s * 0.38f, s * 0.3f), s * 0.04f, s * 0.04f, paint)
      }

      StickerKind.TROPHY -> {
        paint.color = primaryColor
        // Cup
        val cup = Path().apply {
          moveTo(-s * 0.28f, -s * 0.36f)
          lineTo(s * 0.28f, -s * 0.36f)
          quadTo(s * 0.24f, s * 0.06f, 0f, s * 0.12f)
          quadTo(-s * 0.24f, s * 0.06f, -s * 0.28f, -s * 0.36f)
          close()
        }
        canvas.drawPath(cup, paint)
        // Stem & Base
        canvas.drawRect(-s * 0.06f, s * 0.1f, s * 0.06f, s * 0.28f, paint)
        paint.color = accent
        canvas.drawRoundRect(RectF(-s * 0.22f, s * 0.26f, s * 0.22f, s * 0.38f), s * 0.04f, s * 0.04f, paint)
        // Handles
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.055f
        paint.color = primaryColor
        canvas.drawArc(RectF(-s * 0.42f, -s * 0.3f, -s * 0.18f, -s * 0.02f), 90f, 180f, false, paint)
        canvas.drawArc(RectF(s * 0.18f, -s * 0.3f, s * 0.42f, -s * 0.02f), -90f, 180f, false, paint)
        paint.style = Paint.Style.FILL
      }

      StickerKind.LIGHTNING -> {
        paint.color = primaryColor
        val bolt = Path().apply {
          moveTo(s * 0.06f, -s * 0.44f)
          lineTo(-s * 0.28f, s * 0.04f)
          lineTo(-s * 0.02f, s * 0.04f)
          lineTo(-s * 0.1f, s * 0.44f)
          lineTo(s * 0.28f, -s * 0.05f)
          lineTo(s * 0.02f, -s * 0.05f)
          close()
        }
        canvas.drawPath(bolt, paint)
      }

      StickerKind.SUN -> {
        paint.color = accent
        for (i in 0 until 12) {
          val a = (i * 30.0) * PI / 180.0
          val x1 = (cos(a) * s * 0.29f).toFloat()
          val y1 = (sin(a) * s * 0.29f).toFloat()
          val x2 = (cos(a) * s * 0.44f).toFloat()
          val y2 = (sin(a) * s * 0.44f).toFloat()
          paint.style = Paint.Style.STROKE
          paint.strokeWidth = s * 0.06f
          paint.strokeCap = Paint.Cap.ROUND
          canvas.drawLine(x1, y1, x2, y2, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = primaryColor
        canvas.drawCircle(0f, 0f, s * 0.24f, paint)
      }

      StickerKind.CLOUD -> {
        paint.color = primaryColor
        canvas.drawCircle(-s * 0.18f, s * 0.05f, s * 0.18f, paint)
        canvas.drawCircle(0f, -s * 0.08f, s * 0.23f, paint)
        canvas.drawCircle(s * 0.2f, s * 0.06f, s * 0.17f, paint)
        canvas.drawRoundRect(RectF(-s * 0.34f, -s * 0.02f, s * 0.36f, s * 0.24f), s * 0.13f, s * 0.13f, paint)
      }

      StickerKind.FIRE -> {
        paint.color = primaryColor
        val outer = Path().apply {
          moveTo(0f, -s * 0.44f)
          cubicTo(s * 0.36f, -s * 0.12f, s * 0.36f, s * 0.38f, 0f, s * 0.42f)
          cubicTo(-s * 0.36f, s * 0.38f, -s * 0.36f, -s * 0.12f, 0f, -s * 0.44f)
          close()
        }
        canvas.drawPath(outer, paint)
        paint.color = accent
        val inner = Path().apply {
          moveTo(0f, -s * 0.12f)
          cubicTo(s * 0.18f, s * 0.08f, s * 0.18f, s * 0.34f, 0f, s * 0.38f)
          cubicTo(-s * 0.18f, s * 0.34f, -s * 0.18f, s * 0.08f, 0f, -s * 0.12f)
          close()
        }
        canvas.drawPath(inner, paint)
      }

      StickerKind.MUSIC_NOTE -> {
        paint.color = primaryColor
        canvas.drawOval(RectF(-s * 0.34f, s * 0.12f, -s * 0.08f, s * 0.34f), paint)
        canvas.drawOval(RectF(s * 0.06f, s * 0.04f, s * 0.32f, s * 0.26f), paint)
        canvas.drawRect(-s * 0.14f, -s * 0.32f, -s * 0.06f, s * 0.22f, paint)
        canvas.drawRect(s * 0.24f, -s * 0.38f, s * 0.32f, s * 0.14f, paint)
        val bar = Path().apply {
          moveTo(-s * 0.14f, -s * 0.32f)
          lineTo(s * 0.32f, -s * 0.38f)
          lineTo(s * 0.32f, -s * 0.25f)
          lineTo(-s * 0.14f, -s * 0.19f)
          close()
        }
        canvas.drawPath(bar, paint)
      }

      StickerKind.CAMERA -> {
        paint.color = primaryColor
        canvas.drawRoundRect(RectF(-s * 0.38f, -s * 0.2f, s * 0.38f, s * 0.32f), s * 0.09f, s * 0.09f, paint)
        val top = Path().apply {
          moveTo(-s * 0.16f, -s * 0.2f)
          lineTo(-s * 0.09f, -s * 0.32f)
          lineTo(s * 0.09f, -s * 0.32f)
          lineTo(s * 0.16f, -s * 0.2f)
          close()
        }
        canvas.drawPath(top, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, s * 0.06f, s * 0.15f, paint)
        paint.color = accent
        canvas.drawCircle(0f, s * 0.06f, s * 0.095f, paint)
      }

      StickerKind.PLAY_BADGE -> {
        paint.color = primaryColor
        canvas.drawCircle(0f, 0f, s * 0.42f, paint)
        paint.color = Color.WHITE
        val tri = Path().apply {
          moveTo(-s * 0.12f, -s * 0.2f)
          lineTo(s * 0.22f, 0f)
          lineTo(-s * 0.12f, s * 0.2f)
          close()
        }
        canvas.drawPath(tri, paint)
      }

      StickerKind.POINTER -> {
        paint.color = primaryColor
        val p = Path().apply {
          moveTo(-s * 0.2f, -s * 0.4f)
          lineTo(-s * 0.2f, s * 0.28f)
          lineTo(-s * 0.02f, s * 0.14f)
          lineTo(s * 0.12f, s * 0.4f)
          lineTo(s * 0.22f, s * 0.34f)
          lineTo(s * 0.08f, s * 0.09f)
          lineTo(s * 0.28f, s * 0.06f)
          close()
        }
        canvas.drawPath(p, paint)
      }

      StickerKind.CHECK_BADGE -> {
        paint.color = primaryColor
        drawScallopBadge(canvas, s * 0.42f, s * 0.34f, 10, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.08f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = Color.WHITE
        val check = Path().apply {
          moveTo(-s * 0.16f, s * 0.02f)
          lineTo(-s * 0.04f, s * 0.14f)
          lineTo(s * 0.18f, -s * 0.12f)
        }
        canvas.drawPath(check, paint)
        paint.style = Paint.Style.FILL
      }

      StickerKind.RIBBON -> {
        paint.color = accent
        val tails = Path().apply {
          moveTo(-s * 0.16f, s * 0.08f)
          lineTo(-s * 0.24f, s * 0.44f)
          lineTo(-s * 0.08f, s * 0.34f)
          lineTo(0f, s * 0.44f)
          lineTo(s * 0.08f, s * 0.34f)
          lineTo(s * 0.24f, s * 0.44f)
          lineTo(s * 0.16f, s * 0.08f)
          close()
        }
        canvas.drawPath(tails, paint)
        paint.color = primaryColor
        canvas.drawCircle(0f, -s * 0.08f, s * 0.28f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, -s * 0.08f, s * 0.16f, paint)
      }

      StickerKind.PLANET -> {
        paint.color = primaryColor
        canvas.drawCircle(0f, 0f, s * 0.26f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.065f
        paint.color = accent
        canvas.save()
        canvas.rotate(-22f)
        canvas.drawOval(RectF(-s * 0.44f, -s * 0.11f, s * 0.44f, s * 0.11f), paint)
        canvas.restore()
        paint.style = Paint.Style.FILL
      }

      StickerKind.BUTTERFLY -> {
        paint.color = primaryColor
        canvas.drawOval(RectF(-s * 0.4f, -s * 0.34f, -s * 0.04f, s * 0.06f), paint)
        canvas.drawOval(RectF(s * 0.04f, -s * 0.34f, s * 0.4f, s * 0.06f), paint)
        paint.color = accent
        canvas.drawOval(RectF(-s * 0.32f, s * 0.02f, -s * 0.04f, s * 0.34f), paint)
        canvas.drawOval(RectF(s * 0.04f, s * 0.02f, s * 0.32f, s * 0.34f), paint)
        paint.color = Color.rgb(30, 41, 59)
        canvas.drawRoundRect(RectF(-s * 0.045f, -s * 0.28f, s * 0.045f, s * 0.28f), s * 0.04f, s * 0.04f, paint)
      }

      StickerKind.LEAF -> {
        paint.color = primaryColor
        val leaf = Path().apply {
          moveTo(-s * 0.34f, s * 0.34f)
          quadTo(-s * 0.34f, -s * 0.34f, s * 0.34f, -s * 0.34f)
          quadTo(s * 0.34f, s * 0.34f, -s * 0.34f, s * 0.34f)
          close()
        }
        canvas.drawPath(leaf, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.05f
        paint.color = accent
        canvas.drawLine(-s * 0.32f, s * 0.32f, s * 0.2f, -s * 0.2f, paint)
        paint.style = Paint.Style.FILL
      }

      StickerKind.GEAR -> {
        paint.color = primaryColor
        drawScallopBadge(canvas, s * 0.42f, s * 0.31f, 8, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, 0f, s * 0.14f, paint)
      }

      StickerKind.TARGET -> {
        paint.color = primaryColor
        canvas.drawCircle(0f, 0f, s * 0.42f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(0f, 0f, s * 0.28f, paint)
        paint.color = primaryColor
        canvas.drawCircle(0f, 0f, s * 0.14f, paint)
      }

      StickerKind.FLAG -> {
        paint.color = accent
        canvas.drawRoundRect(RectF(-s * 0.28f, -s * 0.42f, -s * 0.2f, s * 0.42f), s * 0.03f, s * 0.03f, paint)
        paint.color = primaryColor
        val flag = Path().apply {
          moveTo(-s * 0.2f, -s * 0.4f)
          quadTo(0f, -s * 0.48f, s * 0.34f, -s * 0.34f)
          lineTo(s * 0.24f, -s * 0.16f)
          lineTo(s * 0.34f, s * 0.02f)
          quadTo(0f, -s * 0.08f, -s * 0.2f, 0f)
          close()
        }
        canvas.drawPath(flag, paint)
      }

      StickerKind.MEGAPHONE -> {
        paint.color = primaryColor
        val cone = Path().apply {
          moveTo(-s * 0.32f, -s * 0.12f)
          lineTo(s * 0.26f, -s * 0.34f)
          lineTo(s * 0.26f, s * 0.22f)
          lineTo(-s * 0.32f, s * 0.04f)
          close()
        }
        canvas.drawPath(cone, paint)
        paint.color = accent
        canvas.drawRoundRect(RectF(-s * 0.2f, s * 0.04f, -s * 0.06f, s * 0.34f), s * 0.04f, s * 0.04f, paint)
      }

      StickerKind.BELL -> {
        paint.color = primaryColor
        val bell = Path().apply {
          moveTo(-s * 0.26f, s * 0.16f)
          cubicTo(-s * 0.26f, -s * 0.24f, -s * 0.12f, -s * 0.36f, 0f, -s * 0.36f)
          cubicTo(s * 0.12f, -s * 0.36f, s * 0.26f, -s * 0.24f, s * 0.26f, s * 0.16f)
          lineTo(s * 0.34f, s * 0.24f)
          lineTo(-s * 0.34f, s * 0.24f)
          close()
        }
        canvas.drawPath(bell, paint)
        paint.color = accent
        canvas.drawCircle(0f, s * 0.3f, s * 0.085f, paint)
      }

      StickerKind.CHAT_HEART -> {
        paint.color = primaryColor
        val bubble = Path().apply {
          addRoundRect(RectF(-s * 0.4f, -s * 0.34f, s * 0.4f, s * 0.22f), s * 0.16f, s * 0.16f, Path.Direction.CW)
          moveTo(-s * 0.18f, s * 0.2f)
          lineTo(-s * 0.26f, s * 0.38f)
          lineTo(-s * 0.02f, s * 0.2f)
          close()
        }
        canvas.drawPath(bubble, paint)
        paint.color = Color.WHITE
        val hr = Path().apply {
          moveTo(0f, s * 0.1f)
          cubicTo(-s * 0.22f, -s * 0.04f, -s * 0.16f, -s * 0.24f, 0f, -s * 0.12f)
          cubicTo(s * 0.16f, -s * 0.24f, s * 0.22f, -s * 0.04f, 0f, s * 0.1f)
          close()
        }
        canvas.drawPath(hr, paint)
      }

      StickerKind.EXPLOSION -> {
        paint.color = primaryColor
        drawScallopBadge(canvas, s * 0.45f, s * 0.24f, 12, paint)
        paint.color = accent
        drawScallopBadge(canvas, s * 0.26f, s * 0.14f, 12, paint)
      }
    }
    // Unused dimensions check avoided cleanly
    if (hw < 0f || hh < 0f) return
  }

  private fun drawFourPointStar(canvas: Canvas, cx: Float, cy: Float, outer: Float, inner: Float, paint: Paint) {
    val path = Path()
    for (i in 0 until 8) {
      val r = if (i % 2 == 0) outer else inner
      val angle = (i * 45.0 - 90.0) * PI / 180.0
      val px = cx + (cos(angle) * r).toFloat()
      val py = cy + (sin(angle) * r).toFloat()
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    canvas.drawPath(path, paint)
  }

  private fun drawScallopBadge(canvas: Canvas, outer: Float, inner: Float, points: Int, paint: Paint) {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
      val r = if (i % 2 == 0) outer else inner
      val angle = (i * (360.0 / total) - 90.0) * PI / 180.0
      val px = (cos(angle) * r).toFloat()
      val py = (sin(angle) * r).toFloat()
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    canvas.drawPath(path, paint)
  }

  private fun shiftLightness(color: Int, factor: Float): Int {
    val hsv = FloatArray(3)
    Color.colorToHSV(color, hsv)
    hsv[2] = (hsv[2] * factor).coerceIn(0f, 1f)
    if (hsv[2] > 0.9f) hsv[1] = (hsv[1] * 0.7f).coerceIn(0f, 1f)
    return Color.HSVToColor(Color.alpha(color), hsv)
  }
}
