package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.BackgroundType
import com.example.model.GradientDirection
import com.example.model.ObjectType
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import com.example.ui.theme.StudioFontRegistry
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class SceneRenderer(
  private val context: Context,
  private val assetCache: AssetCache,
) {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val textStrokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

  fun renderToBitmap(
    project: SceneProject,
    projectDir: File,
    timeMs: Long,
    outWidth: Int = project.canvasWidth,
    outHeight: Int = project.canvasHeight,
    drawTransparentCheckerboard: Boolean = false,
    opaqueFallbackForTransparent: Int? = null,
    targetBitmap: Bitmap? = null,
  ): Bitmap {
    val bmp = targetBitmap ?: Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
    canvas.save()
    val sx = outWidth.toFloat() / project.canvasWidth.toFloat()
    val sy = outHeight.toFloat() / project.canvasHeight.toFloat()
    canvas.scale(sx, sy)
    renderScene(
      canvas = canvas,
      project = project,
      projectDir = projectDir,
      timeMs = timeMs,
      drawTransparentCheckerboard = drawTransparentCheckerboard,
      opaqueFallbackForTransparent = opaqueFallbackForTransparent,
    )
    canvas.restore()
    return bmp
  }

  fun renderScene(
    canvas: Canvas,
    project: SceneProject,
    projectDir: File,
    timeMs: Long,
    drawTransparentCheckerboard: Boolean = true,
    opaqueFallbackForTransparent: Int? = null,
  ) {
    val w = project.canvasWidth.toFloat()
    val h = project.canvasHeight.toFloat()

    canvas.save()
    canvas.clipRect(0f, 0f, w, h)

    drawBackground(
      canvas = canvas,
      bg = project.background,
      w = w,
      h = h,
      projectDir = projectDir,
      drawCheckerboard = drawTransparentCheckerboard,
      opaqueFallback = opaqueFallbackForTransparent,
    )

    val byId = project.objects.associateBy { it.id }
    val renderList = project.objects
      .filter { it.visible && it.type != ObjectType.GROUP }
      .sortedBy { it.zIndex }

    for (obj in renderList) {
      val tr = AnimationEvaluator.evaluateObject(obj, timeMs, byId)
      if (tr.opacity <= 0.005f) continue
      drawObject(canvas, obj, tr, projectDir, timeMs)
    }

    canvas.restore()
  }

  private fun drawBackground(
    canvas: Canvas,
    bg: SceneBackground,
    w: Float,
    h: Float,
    projectDir: File,
    drawCheckerboard: Boolean,
    opaqueFallback: Int?,
  ) {
    paint.shader = null
    paint.alpha = 255
    paint.style = Paint.Style.FILL

    when (bg.type) {
      BackgroundType.SOLID -> {
        paint.color = bg.solidColor
        canvas.drawRect(0f, 0f, w, h, paint)
      }
      BackgroundType.GRADIENT -> {
        paint.shader = when (bg.gradientDirection) {
          GradientDirection.TOP_TO_BOTTOM -> LinearGradient(
            0f, 0f, 0f, h, bg.gradientStartColor, bg.gradientEndColor, Shader.TileMode.CLAMP
          )
          GradientDirection.LEFT_TO_RIGHT -> LinearGradient(
            0f, 0f, w, 0f, bg.gradientStartColor, bg.gradientEndColor, Shader.TileMode.CLAMP
          )
          GradientDirection.DIAGONAL_TL_BR -> LinearGradient(
            0f, 0f, w, h, bg.gradientStartColor, bg.gradientEndColor, Shader.TileMode.CLAMP
          )
          GradientDirection.RADIAL -> RadialGradient(
            w / 2f, h / 2f, max(w, h) * 0.6f, bg.gradientStartColor, bg.gradientEndColor, Shader.TileMode.CLAMP
          )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
      }
      BackgroundType.IMAGE -> {
        paint.color = bg.solidColor
        canvas.drawRect(0f, 0f, w, h, paint)
        val bmp = when {
          bg.imageAssetFileName != null -> assetCache.getProjectBitmap(projectDir, bg.imageAssetFileName)
          bg.builtInDrawableName != null -> assetCache.getBuiltInDrawable(bg.builtInDrawableName)
          else -> null
        }
        if (bmp != null) {
          paint.alpha = (bg.imageOpacity.coerceIn(0f, 1f) * 255).toInt()
          val srcAspect = bmp.width.toFloat() / bmp.height.toFloat()
          val dstAspect = w / h
          val dstRect = RectF(0f, 0f, w, h)
          val srcRect = if (srcAspect > dstAspect) {
            val cropW = bmp.height * dstAspect
            val left = ((bmp.width - cropW) / 2f).toInt()
            Rect(left, 0, (left + cropW).toInt(), bmp.height)
          } else {
            val cropH = bmp.width / dstAspect
            val top = ((bmp.height - cropH) / 2f).toInt()
            Rect(0, top, bmp.width, (top + cropH).toInt())
          }
          canvas.drawBitmap(bmp, srcRect, dstRect, paint)
          paint.alpha = 255
        }
      }
      BackgroundType.TRANSPARENT -> {
        if (drawCheckerboard) {
          val tile = max(24f, min(w, h) / 24f)
          val light = Paint().apply { color = Color.rgb(226, 232, 240) }
          val dark = Paint().apply { color = Color.rgb(186, 196, 210) }
          canvas.drawRect(0f, 0f, w, h, light)
          var row = 0
          var y = 0f
          while (y < h) {
            var col = row % 2
            var x = 0f
            while (x < w) {
              if (col % 2 == 1) {
                canvas.drawRect(x, y, min(w, x + tile), min(h, y + tile), dark)
              }
              col++
              x += tile
            }
            row++
            y += tile
          }
        } else if (opaqueFallback != null) {
          paint.color = opaqueFallback
          canvas.drawRect(0f, 0f, w, h, paint)
        }
      }
    }
  }

  private fun drawObject(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    projectDir: File,
    timeMs: Long,
  ) {
    canvas.save()
    canvas.translate(tr.x, tr.y)
    canvas.rotate(tr.rotation)
    val fx = if (obj.flipH) -1f else 1f
    val fy = if (obj.flipV) -1f else 1f
    canvas.scale(tr.scaleX * fx, tr.scaleY * fy)

    val alpha = (tr.opacity.coerceIn(0f, 1f) * 255).toInt()
    val w = tr.width
    val h = tr.height
    val hw = w / 2f
    val hh = h / 2f

    when (obj.type) {
      ObjectType.IMAGE, ObjectType.GIF -> {
        val bmp = when {
          obj.type == ObjectType.GIF && obj.assetFileName != null ->
            assetCache.getGifFrameAtTime(projectDir, obj.assetFileName, timeMs)
          obj.assetFileName != null ->
            assetCache.getProjectBitmap(projectDir, obj.assetFileName)
          obj.builtInDrawableName != null ->
            assetCache.getBuiltInDrawable(obj.builtInDrawableName)
          else -> null
        }
        if (bmp != null) {
          val cl = obj.cropLeft.coerceIn(0f, 0.95f)
          val ct = obj.cropTop.coerceIn(0f, 0.95f)
          val cr = obj.cropRight.coerceIn(cl + 0.02f, 1f)
          val cb = obj.cropBottom.coerceIn(ct + 0.02f, 1f)
          val srcRect = Rect(
            (cl * bmp.width).toInt(),
            (ct * bmp.height).toInt(),
            (cr * bmp.width).toInt(),
            (cb * bmp.height).toInt(),
          )
          val dstRect = RectF(-hw, -hh, hw, hh)
          if (obj.cornerRadius > 0f) {
            val clip = Path().apply {
              addRoundRect(dstRect, obj.cornerRadius, obj.cornerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clip)
            paint.alpha = alpha
            canvas.drawBitmap(bmp, srcRect, dstRect, paint)
            canvas.restore()
          } else {
            paint.alpha = alpha
            canvas.drawBitmap(bmp, srcRect, dstRect, paint)
          }
          if (obj.strokeWidth > 0f) {
            strokePaint.color = applyAlpha(tr.strokeColor, alpha)
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = obj.strokeWidth
            canvas.drawRoundRect(dstRect, obj.cornerRadius, obj.cornerRadius, strokePaint)
          }
          paint.alpha = 255
        }
      }

      ObjectType.SHAPE -> {
        drawShape(canvas, obj, tr, w, h, alpha)
      }

      ObjectType.STICKER -> {
        val pColor = applyAlpha(tr.fillColor, alpha)
        val aColor = applyAlpha(tr.strokeColor, alpha)
        paint.alpha = alpha
        StickerRenderer.drawSticker(canvas, obj.stickerKind, w, h, pColor, aColor, paint)
        paint.alpha = 255
      }

      ObjectType.TEXT -> {
        drawTextObject(canvas, obj, tr, w, h, alpha)
      }

      ObjectType.GROUP -> Unit
    }

    canvas.restore()
  }

  private fun drawShape(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    w: Float,
    h: Float,
    alpha: Int,
  ) {
    val hw = w / 2f
    val hh = h / 2f
    val fill = applyAlpha(tr.fillColor, alpha)
    val stroke = applyAlpha(tr.strokeColor, alpha)
    val hasFill = Color.alpha(tr.fillColor) > 0
    val hasStroke = obj.strokeWidth > 0f

    paint.style = Paint.Style.FILL
    paint.shader = null
    paint.color = fill

    strokePaint.style = Paint.Style.STROKE
    strokePaint.strokeWidth = obj.strokeWidth
    strokePaint.color = stroke
    strokePaint.strokeJoin = Paint.Join.ROUND
    strokePaint.strokeCap = Paint.Cap.ROUND

    when (obj.shapeKind) {
      ShapeKind.RECTANGLE -> {
        val r = RectF(-hw, -hh, hw, hh)
        if (hasFill) canvas.drawRect(r, paint)
        if (hasStroke) canvas.drawRect(r, strokePaint)
      }
      ShapeKind.ROUNDED_RECT -> {
        val r = RectF(-hw, -hh, hw, hh)
        val cr = min(obj.cornerRadius, min(hw, hh))
        if (hasFill) canvas.drawRoundRect(r, cr, cr, paint)
        if (hasStroke) canvas.drawRoundRect(r, cr, cr, strokePaint)
      }
      ShapeKind.CIRCLE -> {
        val radius = min(hw, hh)
        if (hasFill) canvas.drawCircle(0f, 0f, radius, paint)
        if (hasStroke) canvas.drawCircle(0f, 0f, radius, strokePaint)
      }
      ShapeKind.ELLIPSE -> {
        val r = RectF(-hw, -hh, hw, hh)
        if (hasFill) canvas.drawOval(r, paint)
        if (hasStroke) canvas.drawOval(r, strokePaint)
      }
      ShapeKind.LINE -> {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = max(6f, obj.strokeWidth.takeIf { it > 0f } ?: min(h * 0.25f, 12f))
          color = if (hasFill) fill else stroke
          strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(-hw, 0f, hw, 0f, linePaint)
      }
      ShapeKind.ARROW, ShapeKind.DOUBLE_ARROW -> {
        val p = buildArrowPath(w, h, doubleHeaded = obj.shapeKind == ShapeKind.DOUBLE_ARROW)
        if (hasFill) canvas.drawPath(p, paint)
        if (hasStroke) canvas.drawPath(p, strokePaint)
      }
      else -> {
        val path = buildPolygonOrSpecialPath(obj, w, h)
        if (hasFill && (obj.customPathClosed || obj.shapeKind != ShapeKind.CUSTOM_PATH)) {
          canvas.drawPath(path, paint)
        }
        if (hasStroke || (obj.shapeKind == ShapeKind.CUSTOM_PATH && !obj.customPathClosed)) {
          if (!hasStroke) {
            strokePaint.color = fill
            strokePaint.strokeWidth = 8f
          }
          canvas.drawPath(path, strokePaint)
        }
      }
    }
  }

  private fun buildArrowPath(w: Float, h: Float, doubleHeaded: Boolean): Path {
    val hw = w / 2f
    val hh = h / 2f
    val shaftH = hh * 0.36f
    val headW = min(w * 0.35f, hh * 1.15f)
    return Path().apply {
      if (!doubleHeaded) {
        moveTo(-hw, -shaftH)
        lineTo(hw - headW, -shaftH)
        lineTo(hw - headW, -hh)
        lineTo(hw, 0f)
        lineTo(hw - headW, hh)
        lineTo(hw - headW, shaftH)
        lineTo(-hw, shaftH)
        close()
      } else {
        moveTo(-hw, 0f)
        lineTo(-hw + headW, -hh)
        lineTo(-hw + headW, -shaftH)
        lineTo(hw - headW, -shaftH)
        lineTo(hw - headW, -hh)
        lineTo(hw, 0f)
        lineTo(hw - headW, hh)
        lineTo(hw - headW, shaftH)
        lineTo(-hw + headW, shaftH)
        lineTo(-hw + headW, hh)
        close()
      }
    }
  }

  private fun buildPolygonOrSpecialPath(obj: SceneObject, w: Float, h: Float): Path {
    val hw = w / 2f
    val hh = h / 2f
    return when (obj.shapeKind) {
      ShapeKind.TRIANGLE -> Path().apply {
        moveTo(0f, -hh)
        lineTo(hw, hh)
        lineTo(-hw, hh)
        close()
      }
      ShapeKind.DIAMOND -> Path().apply {
        moveTo(0f, -hh)
        lineTo(hw, 0f)
        lineTo(0f, hh)
        lineTo(-hw, 0f)
        close()
      }
      ShapeKind.PENTAGON -> regularPolygonPath(5, hw, hh)
      ShapeKind.HEXAGON -> regularPolygonPath(6, hw, hh)
      ShapeKind.STAR -> {
        val pts = obj.starPoints.coerceIn(3, 12)
        val path = Path()
        val total = pts * 2
        for (i in 0 until total) {
          val rx = if (i % 2 == 0) hw else hw * 0.44f
          val ry = if (i % 2 == 0) hh else hh * 0.44f
          val a = (i * (360.0 / total) - 90.0) * PI / 180.0
          val px = (cos(a) * rx).toFloat()
          val py = (sin(a) * ry).toFloat()
          if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        path
      }
      ShapeKind.SPEECH_BUBBLE -> Path().apply {
        val bodyBottom = hh * 0.55f
        val r = min(min(hw, hh) * 0.25f, 28f)
        addRoundRect(RectF(-hw, -hh, hw, bodyBottom), r, r, Path.Direction.CW)
        moveTo(-hw * 0.35f, bodyBottom - 2f)
        lineTo(-hw * 0.45f, hh)
        lineTo(-hw * 0.05f, bodyBottom - 2f)
        close()
      }
      ShapeKind.HEART -> Path().apply {
        moveTo(0f, hh * 0.85f)
        cubicTo(-hw * 1.15f, hh * 0.15f, -hw * 0.85f, -hh * 0.95f, 0f, -hh * 0.3f)
        cubicTo(hw * 0.85f, -hh * 0.95f, hw * 1.15f, hh * 0.15f, 0f, hh * 0.85f)
        close()
      }
      ShapeKind.CROSS -> Path().apply {
        val armX = hw * 0.34f
        val armY = hh * 0.34f
        moveTo(-armX, -hh); lineTo(armX, -hh)
        lineTo(armX, -armY); lineTo(hw, -armY)
        lineTo(hw, armY); lineTo(armX, armY)
        lineTo(armX, hh); lineTo(-armX, hh)
        lineTo(-armX, armY); lineTo(-hw, armY)
        lineTo(-hw, -armY); lineTo(-armX, -armY)
        close()
      }
      ShapeKind.CUSTOM_PATH -> {
        val path = Path()
        val pts = obj.customPoints
        if (pts.size >= 2) {
          pts.forEachIndexed { idx, pt ->
            val px = (pt.x - 0.5f) * w
            val py = (pt.y - 0.5f) * h
            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          if (obj.customPathClosed) path.close()
        } else {
          path.addRect(-hw, -hh, hw, hh, Path.Direction.CW)
        }
        path
      }
      else -> Path().apply { addRect(-hw, -hh, hw, hh, Path.Direction.CW) }
    }
  }

  private fun regularPolygonPath(sides: Int, rx: Float, ry: Float): Path {
    val path = Path()
    for (i in 0 until sides) {
      val a = (i * (360.0 / sides) - 90.0) * PI / 180.0
      val px = (cos(a) * rx).toFloat()
      val py = (sin(a) * ry).toFloat()
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
  }

  @Suppress("DEPRECATION")
  private fun drawTextObject(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    w: Float,
    h: Float,
    alpha: Int,
  ) {
    val hw = w / 2f
    val hh = h / 2f
    val typeface = StudioFontRegistry.getTypeface(context, obj.fontId, obj.isBold, obj.isItalic)

    if (Color.alpha(obj.textBgColor) > 0) {
      paint.style = Paint.Style.FILL
      paint.color = applyAlpha(obj.textBgColor, alpha)
      val bgRect = RectF(-hw, -hh, hw, hh)
      canvas.drawRoundRect(bgRect, obj.textBgCornerRadius, obj.textBgCornerRadius, paint)
    }

    val availWidth = max(32, (w - obj.textBgPadding * 2f).toInt())
    val align = when (obj.textAlign) {
      TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
      TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
      TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
    }

    val effectiveTextColor = if (tr.fillColor != obj.fillColor && obj.type == ObjectType.TEXT) {
      tr.fillColor
    } else {
      obj.textColor
    }

    textPaint.reset()
    textPaint.isAntiAlias = true
    textPaint.typeface = typeface
    textPaint.textSize = obj.fontSize.coerceIn(10f, 320f)
    textPaint.color = applyAlpha(effectiveTextColor, alpha)
    textPaint.letterSpacing = obj.letterSpacing

    if (obj.shadowRadius > 0f) {
      textPaint.setShadowLayer(
        obj.shadowRadius,
        obj.shadowOffsetX,
        obj.shadowOffsetY,
        applyAlpha(obj.shadowColor, alpha),
      )
    }

    val content = obj.text.ifEmpty { "Text" }
    val fillLayout = StaticLayout.Builder
      .obtain(content, 0, content.length, textPaint, availWidth)
      .setAlignment(align)
      .setLineSpacing(0f, obj.lineHeightMultiplier.coerceIn(0.7f, 2.5f))
      .setIncludePad(false)
      .build()

    val offsetX = -availWidth / 2f
    val offsetY = -fillLayout.height / 2f

    canvas.save()
    canvas.translate(offsetX, offsetY)

    if (obj.textOutlineWidth > 0f) {
      textStrokePaint.reset()
      textStrokePaint.isAntiAlias = true
      textStrokePaint.typeface = typeface
      textStrokePaint.textSize = textPaint.textSize
      textStrokePaint.letterSpacing = obj.letterSpacing
      textStrokePaint.style = Paint.Style.STROKE
      textStrokePaint.strokeWidth = obj.textOutlineWidth
      textStrokePaint.strokeJoin = Paint.Join.ROUND
      textStrokePaint.color = applyAlpha(obj.textOutlineColor, alpha)
      val strokeLayout = StaticLayout.Builder
        .obtain(content, 0, content.length, textStrokePaint, availWidth)
        .setAlignment(align)
        .setLineSpacing(0f, obj.lineHeightMultiplier.coerceIn(0.7f, 2.5f))
        .setIncludePad(false)
        .build()
      strokeLayout.draw(canvas)
    }

    fillLayout.draw(canvas)
    canvas.restore()
  }

  private fun applyAlpha(color: Int, alpha: Int): Int {
    val origAlpha = Color.alpha(color)
    val finalAlpha = ((origAlpha * alpha) / 255).coerceIn(0, 255)
    return Color.argb(finalAlpha, Color.red(color), Color.green(color), Color.blue(color))
  }
}
