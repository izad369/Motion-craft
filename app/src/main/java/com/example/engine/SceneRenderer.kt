package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.example.model.BackgroundType
import com.example.model.GradientDirection
import com.example.model.GradientFillConfig
import com.example.model.ObjectType
import com.example.model.OutlineDashStyle
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeEffects
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import com.example.ui.theme.StudioFontRegistry
import java.io.File
import kotlin.math.PI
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
  private val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val textStrokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val checkerLightPaint = Paint().apply { color = Color.rgb(226, 232, 240) }
  private val checkerDarkPaint = Paint().apply { color = Color.rgb(186, 196, 210) }

  private val scratchSrcRect = Rect()
  private val scratchDstRect = RectF()
  private val scratchLayerRect = RectF()
  private val scratchOvalRect = RectF()
  private val scratchPath = Path()
  private val staticLayoutCache = LruCache<String, StaticLayout>(32)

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
      .filter { obj ->
        obj.type != ObjectType.GROUP &&
          AnimationEvaluator.isObjectVisibleAt(obj, timeMs, project.durationMs, byId)
      }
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
    paint.maskFilter = null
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
          scratchDstRect.set(0f, 0f, w, h)
          if (srcAspect > dstAspect) {
            val cropW = bmp.height * dstAspect
            val left = ((bmp.width - cropW) / 2f).toInt()
            scratchSrcRect.set(left, 0, (left + cropW).toInt(), bmp.height)
          } else {
            val cropH = bmp.width / dstAspect
            val top = ((bmp.height - cropH) / 2f).toInt()
            scratchSrcRect.set(0, top, bmp.width, (top + cropH).toInt())
          }
          canvas.drawBitmap(bmp, scratchSrcRect, scratchDstRect, paint)
          paint.alpha = 255
        }
      }
      BackgroundType.TRANSPARENT -> {
        if (drawCheckerboard) {
          val tile = max(24f, min(w, h) / 24f)
          canvas.drawRect(0f, 0f, w, h, checkerLightPaint)
          var row = 0
          var y = 0f
          while (y < h) {
            var col = row % 2
            var x = 0f
            while (x < w) {
              if (col % 2 == 1) {
                canvas.drawRect(x, y, min(w, x + tile), min(h, y + tile), checkerDarkPaint)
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

    // Draw glossy mirror reflection underneath object if enabled
    if (obj.effects.reflection.enabled) {
      drawObjectReflection(canvas, obj, tr, projectDir, timeMs, w, h, alpha)
    }

    drawObjectBody(canvas, obj, tr, projectDir, timeMs, w, h, alpha)

    canvas.restore()
  }

  private fun drawObjectReflection(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    projectDir: File,
    timeMs: Long,
    w: Float,
    h: Float,
    alpha: Int,
  ) {
    val ref = obj.effects.reflection
    val reflH = (h * ref.heightRatio.coerceIn(0.15f, 1f))
    val hw = w / 2f
    val hh = h / 2f
    val gap = ref.gapPx.coerceIn(0f, 60f)
    val topY = hh + gap
    val bottomY = topY + reflH
    val pad = max(40f, max(obj.effects.glow.blurRadius, obj.effects.shadow.blurRadius))

    scratchLayerRect.set(-hw - pad, topY - 4f, hw + pad, bottomY + 8f)
    val layerId = canvas.saveLayer(scratchLayerRect, null)
    canvas.clipRect(-hw - pad, topY, hw + pad, bottomY)

    canvas.save()
    canvas.translate(0f, hh * 2f + gap)
    canvas.scale(1f, -1f)
    val reflAlpha = (alpha * ref.alpha.coerceIn(0.05f, 0.9f)).toInt().coerceIn(0, 255)
    drawObjectBody(canvas, obj, tr, projectDir, timeMs, w, h, reflAlpha, suppressExtras = true)
    canvas.restore()

    // Vertical fade mask using DST_IN
    maskPaint.reset()
    maskPaint.isAntiAlias = true
    maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    maskPaint.shader = LinearGradient(
      0f, topY, 0f, bottomY,
      intArrayOf(Color.argb(220, 0, 0, 0), Color.argb(0, 0, 0, 0)),
      floatArrayOf(0f, 1f),
      Shader.TileMode.CLAMP,
    )
    canvas.drawRect(-hw - pad, topY, hw + pad, bottomY, maskPaint)
    maskPaint.xfermode = null
    maskPaint.shader = null
    canvas.restoreToCount(layerId)
  }

  private fun drawObjectBody(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    projectDir: File,
    timeMs: Long,
    w: Float,
    h: Float,
    alpha: Int,
    suppressExtras: Boolean = false,
  ) {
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
          scratchDstRect.set(-hw, -hh, hw, hh)
          scratchPath.rewind()
          if (obj.cornerRadius > 0f) scratchPath.addRoundRect(scratchDstRect, obj.cornerRadius, obj.cornerRadius, Path.Direction.CW)
          else scratchPath.addRect(scratchDstRect, Path.Direction.CW)
          if (!suppressExtras) {
            drawDropShadowAndGlowForPath(canvas, scratchPath, obj.effects, alpha, isStrokeOnly = false, strokeWidth = 0f)
          }
          val cl = obj.cropLeft.coerceIn(0f, 0.95f)
          val ct = obj.cropTop.coerceIn(0f, 0.95f)
          val cr = obj.cropRight.coerceIn(cl + 0.02f, 1f)
          val cb = obj.cropBottom.coerceIn(ct + 0.02f, 1f)
          scratchSrcRect.set(
            (cl * bmp.width).toInt(),
            (ct * bmp.height).toInt(),
            (cr * bmp.width).toInt(),
            (cb * bmp.height).toInt(),
          )
          paint.reset()
          paint.isAntiAlias = true
          paint.isFilterBitmap = true
          paint.alpha = alpha
          if (obj.cornerRadius > 0f) {
            canvas.save()
            canvas.clipPath(scratchPath)
            canvas.drawBitmap(bmp, scratchSrcRect, scratchDstRect, paint)
            canvas.restore()
          } else {
            canvas.drawBitmap(bmp, scratchSrcRect, scratchDstRect, paint)
          }
          if (obj.strokeWidth > 0f) {
            configureStrokePaint(tr.strokeColor, obj.strokeWidth, obj.effects.outlineDashStyle, alpha)
            canvas.drawRoundRect(scratchDstRect, obj.cornerRadius, obj.cornerRadius, strokePaint)
            strokePaint.pathEffect = null
          }
          paint.alpha = 255
        }
      }

      ObjectType.SHAPE -> {
        drawShape(canvas, obj, tr, w, h, alpha, suppressExtras)
      }

      ObjectType.STICKER -> {
        val customFile = obj.customStickerFileName
        if (customFile != null) {
          val bmp = assetCache.getCustomStickerBitmap(customFile)
          if (bmp != null) {
            scratchDstRect.set(-hw, -hh, hw, hh)
            if (!suppressExtras) {
              scratchPath.rewind()
              scratchPath.addRect(scratchDstRect, Path.Direction.CW)
              drawDropShadowAndGlowForPath(canvas, scratchPath, obj.effects, alpha, isStrokeOnly = false, strokeWidth = 0f)
            }
            paint.reset()
            paint.isAntiAlias = true
            paint.isFilterBitmap = true
            paint.alpha = alpha
            canvas.drawBitmap(bmp, null, scratchDstRect, paint)
            paint.alpha = 255
          }
        } else {
          if (!suppressExtras && (obj.effects.shadow.enabled || obj.effects.glow.enabled)) {
            scratchPath.rewind()
            scratchOvalRect.set(-hw * 0.85f, -hh * 0.85f, hw * 0.85f, hh * 0.85f)
            scratchPath.addOval(scratchOvalRect, Path.Direction.CW)
            drawDropShadowAndGlowForPath(canvas, scratchPath, obj.effects, alpha, isStrokeOnly = false, strokeWidth = 0f)
          }
          val pColor = applyAlpha(tr.fillColor, alpha)
          val aColor = applyAlpha(tr.strokeColor, alpha)
          paint.reset()
          paint.isAntiAlias = true
          paint.alpha = alpha
          StickerRenderer.drawSticker(canvas, obj.stickerKind, w, h, pColor, aColor, paint)
          paint.alpha = 255
        }
      }

      ObjectType.TEXT -> {
        drawTextObject(canvas, obj, tr, w, h, alpha)
      }

      ObjectType.GROUP -> Unit
    }
  }

  private fun drawShape(
    canvas: Canvas,
    obj: SceneObject,
    tr: EvaluatedTransform,
    w: Float,
    h: Float,
    alpha: Int,
    suppressExtras: Boolean = false,
  ) {
    val hw = w / 2f
    val hh = h / 2f
    val fill = applyAlpha(tr.fillColor, alpha)
    val stroke = applyAlpha(tr.strokeColor, alpha)
    val effects = obj.effects

    val isOpenPath = obj.shapeKind == ShapeKind.LINE ||
      (obj.shapeKind == ShapeKind.CUSTOM_PATH && !obj.customPathClosed)

    val hasFill = !isOpenPath && (effects.gradient.enabled || Color.alpha(tr.fillColor) > 0)
    val effectiveStrokeWidth = when {
      obj.shapeKind == ShapeKind.LINE -> max(6f, obj.strokeWidth.takeIf { it > 0f } ?: min(h * 0.25f, 12f))
      obj.shapeKind == ShapeKind.CUSTOM_PATH && !obj.customPathClosed && obj.strokeWidth <= 0f -> 8f
      else -> obj.strokeWidth
    }
    val hasStroke = effectiveStrokeWidth > 0f

    val path = buildUnifiedShapePath(obj, w, h)

    // 1. Drop Shadow & Outer Glow
    if (!suppressExtras) {
      drawDropShadowAndGlowForPath(
        canvas = canvas,
        path = path,
        effects = effects,
        alpha = alpha,
        isStrokeOnly = isOpenPath,
        strokeWidth = effectiveStrokeWidth,
      )
    }

    // 2. Fill (Gradient or Solid)
    if (hasFill) {
      paint.reset()
      paint.isAntiAlias = true
      paint.style = Paint.Style.FILL
      if (effects.gradient.enabled && effects.gradient.colors.size >= 2) {
        paint.shader = buildShapeGradientShader(effects.gradient, w, h, alpha)
      } else {
        paint.color = fill
      }
      canvas.drawPath(path, paint)
      paint.shader = null
    }

    // 3. 3D Bevel Overlay inside shape silhouette
    if (hasFill && effects.bevel.enabled && !suppressExtras) {
      drawBevelOverlay(canvas, path, effects, alpha)
    }

    // 4. Outline / Stroke (with Solid / Dashed / Dotted support)
    if (hasStroke) {
      val sColor = if (isOpenPath && Color.alpha(tr.strokeColor) == 0) fill
      else if (obj.shapeKind == ShapeKind.LINE && obj.strokeWidth <= 0f && Color.alpha(tr.fillColor) > 0) fill
      else stroke

      configureStrokePaint(sColor, effectiveStrokeWidth, effects.outlineDashStyle, alpha)
      if (effects.gradient.enabled && isOpenPath) {
        strokePaint.shader = buildShapeGradientShader(effects.gradient, w, h, alpha)
      }
      canvas.drawPath(path, strokePaint)
      strokePaint.pathEffect = null
      strokePaint.shader = null
    }
  }

  private fun configureStrokePaint(
    color: Int,
    strokeWidth: Float,
    dashStyle: OutlineDashStyle,
    alpha: Int,
  ) {
    strokePaint.reset()
    strokePaint.isAntiAlias = true
    strokePaint.style = Paint.Style.STROKE
    strokePaint.strokeWidth = strokeWidth
    strokePaint.color = color
    strokePaint.strokeJoin = Paint.Join.ROUND
    strokePaint.strokeCap = Paint.Cap.ROUND
    strokePaint.alpha = (Color.alpha(color) * alpha / 255).coerceIn(0, 255)
    strokePaint.pathEffect = when (dashStyle) {
      OutlineDashStyle.SOLID -> null
      OutlineDashStyle.DASHED -> DashPathEffect(
        floatArrayOf(strokeWidth * 2.2f + 14f, strokeWidth * 1.4f + 10f),
        0f,
      )
      OutlineDashStyle.DOTTED -> DashPathEffect(
        floatArrayOf(2f, strokeWidth * 1.6f + 10f),
        0f,
      )
    }
  }

  private fun drawDropShadowAndGlowForPath(
    canvas: Canvas,
    path: Path,
    effects: ShapeEffects,
    alpha: Int,
    isStrokeOnly: Boolean,
    strokeWidth: Float,
  ) {
    val sh = effects.shadow
    if (sh.enabled && sh.alpha > 0.01f) {
      effectPaint.reset()
      effectPaint.isAntiAlias = true
      effectPaint.style = if (isStrokeOnly) Paint.Style.STROKE else Paint.Style.FILL
      if (isStrokeOnly) {
        effectPaint.strokeWidth = max(6f, strokeWidth)
        effectPaint.strokeCap = Paint.Cap.ROUND
        effectPaint.strokeJoin = Paint.Join.ROUND
      }
      val effAlpha = (sh.alpha.coerceIn(0f, 1f) * alpha).toInt().coerceIn(0, 255)
      effectPaint.color = Color.argb(effAlpha, Color.red(sh.color), Color.green(sh.color), Color.blue(sh.color))
      if (sh.blurRadius > 0.5f) {
        effectPaint.maskFilter = BlurMaskFilter(sh.blurRadius.coerceIn(1f, 80f), BlurMaskFilter.Blur.NORMAL)
      }
      canvas.save()
      canvas.translate(sh.offsetX, sh.offsetY)
      canvas.drawPath(path, effectPaint)
      canvas.restore()
      effectPaint.maskFilter = null
    }

    val gl = effects.glow
    if (gl.enabled && gl.alpha > 0.01f && gl.intensity > 0.01f) {
      val radius = gl.blurRadius.coerceIn(2f, 96f)
      val glowAlpha = (gl.alpha.coerceIn(0f, 1f) * gl.intensity.coerceIn(0.1f, 1.5f) * alpha).toInt().coerceIn(0, 255)
      effectPaint.reset()
      effectPaint.isAntiAlias = true
      effectPaint.style = Paint.Style.FILL_AND_STROKE
      effectPaint.strokeWidth = if (isStrokeOnly) strokeWidth + radius * 0.35f else radius * 0.25f
      effectPaint.strokeJoin = Paint.Join.ROUND
      effectPaint.strokeCap = Paint.Cap.ROUND
      effectPaint.color = Color.argb(glowAlpha, Color.red(gl.color), Color.green(gl.color), Color.blue(gl.color))
      effectPaint.maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
      canvas.drawPath(path, effectPaint)
      effectPaint.maskFilter = null
    }
  }

  private fun drawBevelOverlay(
    canvas: Canvas,
    path: Path,
    effects: ShapeEffects,
    alpha: Int,
  ) {
    val bevel = effects.bevel
    val depth = bevel.depth.coerceIn(2f, 36f)
    val rad = bevel.lightAngleDeg * PI / 180.0
    val lx = cos(rad).toFloat()
    val ly = sin(rad).toFloat()

    canvas.save()
    canvas.clipPath(path)

    // Subtle lit surface sheen across beveled face
    val bounds = RectF()
    path.computeBounds(bounds, true)
    val sheenAlphaHi = (48 * bevel.highlightIntensity * (alpha / 255f)).toInt().coerceIn(0, 140)
    val sheenAlphaLo = (44 * bevel.shadowIntensity * (alpha / 255f)).toInt().coerceIn(0, 140)
    effectPaint.reset()
    effectPaint.isAntiAlias = true
    effectPaint.style = Paint.Style.FILL
    effectPaint.shader = LinearGradient(
      bounds.centerX() + lx * bounds.width() * 0.5f,
      bounds.centerY() + ly * bounds.height() * 0.5f,
      bounds.centerX() - lx * bounds.width() * 0.5f,
      bounds.centerY() - ly * bounds.height() * 0.5f,
      Color.argb(sheenAlphaHi, 255, 255, 255),
      Color.argb(sheenAlphaLo, 0, 0, 0),
      Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, effectPaint)
    effectPaint.shader = null

    // Inner bright rim offset opposite light vector (revealing lit inner edge)
    val rimBlur = (depth * 0.45f).coerceAtLeast(1f)
    effectPaint.style = Paint.Style.STROKE
    effectPaint.strokeJoin = Paint.Join.ROUND
    effectPaint.strokeWidth = depth * 1.8f
    effectPaint.maskFilter = BlurMaskFilter(rimBlur, BlurMaskFilter.Blur.NORMAL)

    val hiAlpha = (210 * bevel.highlightIntensity * (alpha / 255f)).toInt().coerceIn(0, 235)
    effectPaint.color = Color.argb(hiAlpha, 255, 255, 255)
    canvas.save()
    canvas.translate(-lx * depth * 0.55f, -ly * depth * 0.55f)
    canvas.drawPath(path, effectPaint)
    canvas.restore()

    // Inner shadow rim offset toward light vector
    val shAlpha = (200 * bevel.shadowIntensity * (alpha / 255f)).toInt().coerceIn(0, 235)
    effectPaint.color = Color.argb(shAlpha, 8, 12, 24)
    canvas.save()
    canvas.translate(lx * depth * 0.55f, ly * depth * 0.55f)
    canvas.drawPath(path, effectPaint)
    canvas.restore()

    effectPaint.maskFilter = null
    canvas.restore()
  }

  private fun buildShapeGradientShader(
    grad: GradientFillConfig,
    w: Float,
    h: Float,
    alpha: Int,
  ): Shader {
    val rawColors = grad.colors.ifEmpty { listOf(Color.CYAN, Color.BLUE) }
    val colors = rawColors.map { applyAlpha(it, alpha) }.toIntArray()
    val positions = if (grad.stops.size == colors.size) {
      grad.stops.map { it.coerceIn(0f, 1f) }.toFloatArray()
    } else {
      val n = colors.size
      FloatArray(n) { idx -> idx.toFloat() / max(1, n - 1).toFloat() }
    }

    if (grad.isRadial) {
      return RadialGradient(
        0f,
        0f,
        max(w, h) * 0.6f,
        colors,
        positions,
        Shader.TileMode.CLAMP,
      )
    }

    val rad = grad.angleDeg * PI / 180.0
    val dx = (cos(rad) * w * 0.5f).toFloat()
    val dy = (sin(rad) * h * 0.5f).toFloat()
    return LinearGradient(
      -dx, -dy, dx, dy,
      colors,
      positions,
      Shader.TileMode.CLAMP,
    )
  }

  private fun buildUnifiedShapePath(obj: SceneObject, w: Float, h: Float): Path {
    val hw = w / 2f
    val hh = h / 2f
    return when (obj.shapeKind) {
      ShapeKind.RECTANGLE -> Path().apply { addRect(-hw, -hh, hw, hh, Path.Direction.CW) }
      ShapeKind.ROUNDED_RECT -> {
        val cr = min(obj.cornerRadius, min(hw, hh))
        Path().apply { addRoundRect(RectF(-hw, -hh, hw, hh), cr, cr, Path.Direction.CW) }
      }
      ShapeKind.CIRCLE -> Path().apply { addCircle(0f, 0f, min(hw, hh), Path.Direction.CW) }
      ShapeKind.ELLIPSE -> Path().apply { addOval(RectF(-hw, -hh, hw, hh), Path.Direction.CW) }
      ShapeKind.LINE -> Path().apply { moveTo(-hw, 0f); lineTo(hw, 0f) }
      ShapeKind.ARROW -> buildArrowPath(w, h, doubleHeaded = false)
      ShapeKind.DOUBLE_ARROW -> buildArrowPath(w, h, doubleHeaded = true)
      else -> buildPolygonOrSpecialPath(obj, w, h)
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
      paint.reset()
      paint.isAntiAlias = true
      paint.style = Paint.Style.FILL
      paint.color = applyAlpha(obj.textBgColor, alpha)
      scratchDstRect.set(-hw, -hh, hw, hh)
      canvas.drawRoundRect(scratchDstRect, obj.textBgCornerRadius, obj.textBgCornerRadius, paint)
    }

    val availWidth = max(32, (w - obj.textBgPadding * 2f).toInt())
    val align = when (obj.textAlign) {
      TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
      TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
      TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
    }

    val effectiveTextColor = tr.fillColor
    val effectiveSize = obj.fontSize.coerceIn(10f, 320f)
    val lineMult = obj.lineHeightMultiplier.coerceIn(0.7f, 2.5f)
    val shadowR = if (obj.effects.shadow.enabled) obj.effects.shadow.blurRadius else obj.shadowRadius
    val shadowOx = if (obj.effects.shadow.enabled) obj.effects.shadow.offsetX else obj.shadowOffsetX
    val shadowOy = if (obj.effects.shadow.enabled) obj.effects.shadow.offsetY else obj.shadowOffsetY
    val shadowC = if (obj.effects.shadow.enabled) {
      val sa = (obj.effects.shadow.alpha * alpha).toInt().coerceIn(0, 255)
      Color.argb(sa, Color.red(obj.effects.shadow.color), Color.green(obj.effects.shadow.color), Color.blue(obj.effects.shadow.color))
    } else {
      applyAlpha(obj.shadowColor, alpha)
    }

    val content = obj.text.ifEmpty { "Text" }
    val gradSig = if (obj.effects.gradient.enabled) obj.effects.gradient.hashCode() else 0
    val glowSig = if (obj.effects.glow.enabled) obj.effects.glow.hashCode() else 0
    val fillKey = "fill|$content|${obj.fontId}|${obj.isBold}|${obj.isItalic}|$effectiveSize|${obj.letterSpacing}|$availWidth|$align|$lineMult|$effectiveTextColor|$alpha|$gradSig|$shadowR|$shadowOx|$shadowOy|$shadowC|$glowSig"

    val fillLayout = staticLayoutCache.get(fillKey) ?: run {
      val tp = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        this.textSize = effectiveSize
        this.color = applyAlpha(effectiveTextColor, alpha)
        this.letterSpacing = obj.letterSpacing
        if (obj.effects.gradient.enabled && obj.effects.gradient.colors.size >= 2) {
          this.shader = buildShapeGradientShader(obj.effects.gradient, w, h, alpha)
        }
        if (shadowR > 0f) {
          setShadowLayer(shadowR, shadowOx, shadowOy, shadowC)
        } else if (obj.effects.glow.enabled) {
          val ga = (obj.effects.glow.alpha * alpha).toInt().coerceIn(0, 255)
          val gc = Color.argb(ga, Color.red(obj.effects.glow.color), Color.green(obj.effects.glow.color), Color.blue(obj.effects.glow.color))
          setShadowLayer(obj.effects.glow.blurRadius.coerceIn(2f, 48f), 0f, 0f, gc)
        }
      }
      StaticLayout.Builder
        .obtain(content, 0, content.length, tp, availWidth)
        .setAlignment(align)
        .setLineSpacing(0f, lineMult)
        .setIncludePad(false)
        .build()
        .also { staticLayoutCache.put(fillKey, it) }
    }

    val offsetX = -availWidth / 2f
    val offsetY = -fillLayout.height / 2f

    canvas.save()
    canvas.translate(offsetX, offsetY)

    if (obj.textOutlineWidth > 0f) {
      val outlineColorAlpha = applyAlpha(obj.textOutlineColor, alpha)
      val strokeKey = "stroke|$content|${obj.fontId}|${obj.isBold}|${obj.isItalic}|$effectiveSize|${obj.letterSpacing}|$availWidth|$align|$lineMult|${obj.textOutlineWidth}|$outlineColorAlpha"
      val strokeLayout = staticLayoutCache.get(strokeKey) ?: run {
        val sp = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
          this.typeface = typeface
          this.textSize = effectiveSize
          this.letterSpacing = obj.letterSpacing
          this.style = Paint.Style.STROKE
          this.strokeWidth = obj.textOutlineWidth
          this.strokeJoin = Paint.Join.ROUND
          this.color = outlineColorAlpha
        }
        StaticLayout.Builder
          .obtain(content, 0, content.length, sp, availWidth)
          .setAlignment(align)
          .setLineSpacing(0f, lineMult)
          .setIncludePad(false)
          .build()
          .also { staticLayoutCache.put(strokeKey, it) }
      }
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
