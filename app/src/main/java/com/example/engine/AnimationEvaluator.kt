package com.example.engine

import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.SceneObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class EvaluatedTransform(
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
  val rotation: Float,
  val scaleX: Float,
  val scaleY: Float,
  val opacity: Float,
  val fillColor: Int,
  val strokeColor: Int,
)

object AnimationEvaluator {

  fun isObjectVisibleAt(
    obj: SceneObject,
    timeMs: Long,
    projectDurationMs: Long,
    allObjectsById: Map<String, SceneObject> = emptyMap(),
  ): Boolean {
    if (!obj.visible) return false
    if (!obj.isWithinTimeRange(timeMs, projectDurationMs)) return false
    val parentId = obj.parentGroupId ?: return true
    val parent = allObjectsById[parentId]
      ?.takeIf { it.type == ObjectType.GROUP && it.id != obj.id }
      ?: return true
    return isObjectVisibleAt(parent, timeMs, projectDurationMs, allObjectsById)
  }

  fun evaluateObject(
    obj: SceneObject,
    timeMs: Long,
    allObjectsById: Map<String, SceneObject> = emptyMap(),
  ): EvaluatedTransform {
    val local = evaluateLocal(obj, timeMs)
    val parentId = obj.parentGroupId ?: return local
    val parent = allObjectsById[parentId]
      ?.takeIf { it.type == ObjectType.GROUP && it.id != obj.id }
      ?: return local

    val parentTransform = evaluateObject(parent, timeMs, allObjectsById)
    val dx = (local.x - parent.x) * parentTransform.scaleX
    val dy = (local.y - parent.y) * parentTransform.scaleY
    val rad = Math.toRadians(parentTransform.rotation.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val rx = dx * cosA - dy * sinA
    val ry = dx * sinA + dy * cosA

    return local.copy(
      x = parentTransform.x + rx,
      y = parentTransform.y + ry,
      rotation = local.rotation + parentTransform.rotation,
      scaleX = local.scaleX * parentTransform.scaleX,
      scaleY = local.scaleY * parentTransform.scaleY,
      opacity = (local.opacity * parentTransform.opacity).coerceIn(0f, 1f),
    )
  }

  fun evaluateLocal(obj: SceneObject, timeMs: Long): EvaluatedTransform {
    val track = obj.track
    if (track.keyframes.isEmpty()) {
      return EvaluatedTransform(
        x = obj.x,
        y = obj.y,
        width = obj.width,
        height = obj.height,
        rotation = obj.rotation,
        scaleX = obj.scaleX,
        scaleY = obj.scaleY,
        opacity = obj.opacity.coerceIn(0f, 1f),
        fillColor = obj.fillColor,
        strokeColor = obj.strokeColor,
      )
    }

    val effectiveTimeMs = remapTimeForTrack(
      timeMs = timeMs,
      keyframes = track.keyframes,
      loopMode = track.loopMode,
      loopCount = track.loopCount,
      speedMultiplier = track.speedMultiplier,
    )

    val byProp = track.keyframes.groupBy { it.property }

    val x = evaluateScalar(byProp[KeyframeProperty.X], effectiveTimeMs, obj.x)
    val y = evaluateScalar(byProp[KeyframeProperty.Y], effectiveTimeMs, obj.y)
    val width = evaluateScalar(byProp[KeyframeProperty.WIDTH], effectiveTimeMs, obj.width).coerceAtLeast(8f)
    val height = evaluateScalar(byProp[KeyframeProperty.HEIGHT], effectiveTimeMs, obj.height).coerceAtLeast(8f)
    val rotation = evaluateScalar(byProp[KeyframeProperty.ROTATION], effectiveTimeMs, obj.rotation)
    val scaleX = evaluateScalar(byProp[KeyframeProperty.SCALE_X], effectiveTimeMs, obj.scaleX).coerceAtLeast(0.02f)
    val scaleY = evaluateScalar(byProp[KeyframeProperty.SCALE_Y], effectiveTimeMs, obj.scaleY).coerceAtLeast(0.02f)
    val opacity = evaluateScalar(byProp[KeyframeProperty.OPACITY], effectiveTimeMs, obj.opacity).coerceIn(0f, 1f)
    val fillColor = evaluateColor(byProp[KeyframeProperty.FILL_COLOR], effectiveTimeMs, obj.fillColor)
    val strokeColor = evaluateColor(byProp[KeyframeProperty.STROKE_COLOR], effectiveTimeMs, obj.strokeColor)

    return EvaluatedTransform(
      x = x,
      y = y,
      width = width,
      height = height,
      rotation = rotation,
      scaleX = scaleX,
      scaleY = scaleY,
      opacity = opacity,
      fillColor = fillColor,
      strokeColor = strokeColor,
    )
  }

  private fun remapTimeForTrack(
    timeMs: Long,
    keyframes: List<Keyframe>,
    loopMode: LoopMode,
    loopCount: Int,
    speedMultiplier: Float,
  ): Long {
    val minT = keyframes.minOf { it.timeMs }
    val maxT = keyframes.maxOf { it.timeMs }
    val span = maxT - minT
    if (span <= 0L) return timeMs

    val speed = speedMultiplier.coerceIn(0.1f, 8f)
    val scaledElapsed = ((timeMs - minT) * speed).toLong()

    if (timeMs < minT) return timeMs

    return when (loopMode) {
      LoopMode.NONE -> minT + scaledElapsed
      LoopMode.LOOP -> {
        val cycle = scaledElapsed / span
        if (loopCount > 0 && cycle >= loopCount) {
          maxT
        } else {
          minT + (scaledElapsed % span)
        }
      }
      LoopMode.PING_PONG -> {
        val cycle = scaledElapsed / span
        if (loopCount > 0 && cycle >= loopCount) {
          if (loopCount % 2 == 1) maxT else minT
        } else {
          val rem = scaledElapsed % span
          if (cycle % 2 == 0L) minT + rem else maxT - rem
        }
      }
    }
  }

  private fun evaluateScalar(
    kfs: List<Keyframe>?,
    timeMs: Long,
    defaultValue: Float,
  ): Float {
    if (kfs.isNullOrEmpty()) return defaultValue
    val sorted = if (isSorted(kfs)) kfs else kfs.sortedBy { it.timeMs }
    if (timeMs <= sorted.first().timeMs) return sorted.first().value
    if (timeMs >= sorted.last().timeMs) return sorted.last().value

    // Binary search for surrounding interval
    var low = 0
    var high = sorted.size - 1
    while (low + 1 < high) {
      val mid = (low + high) ushr 1
      if (sorted[mid].timeMs <= timeMs) low = mid else high = mid
    }

    val k1 = sorted[low]
    val k2 = sorted[high]
    val dt = (k2.timeMs - k1.timeMs).toFloat()
    if (dt <= 0.0001f) return k2.value

    val rawT = ((timeMs - k1.timeMs).toFloat() / dt).coerceIn(0f, 1f)

    if (k1.easing == EasingType.SMOOTH && sorted.size >= 3) {
      val p0 = sorted[max(0, low - 1)].value
      val p1 = k1.value
      val p2 = k2.value
      val p3 = sorted[min(sorted.size - 1, high + 1)].value
      return catmullRom(p0, p1, p2, p3, rawT)
    }

    val easedT = applyEasing(rawT, k1.easing)
    return k1.value + (k2.value - k1.value) * easedT
  }

  private fun evaluateColor(
    kfs: List<Keyframe>?,
    timeMs: Long,
    defaultColor: Int,
  ): Int {
    if (kfs.isNullOrEmpty()) return defaultColor
    val sorted = if (isSorted(kfs)) kfs else kfs.sortedBy { it.timeMs }
    if (timeMs <= sorted.first().timeMs) return sorted.first().colorValue ?: defaultColor
    if (timeMs >= sorted.last().timeMs) return sorted.last().colorValue ?: defaultColor

    var low = 0
    var high = sorted.size - 1
    while (low + 1 < high) {
      val mid = (low + high) ushr 1
      if (sorted[mid].timeMs <= timeMs) low = mid else high = mid
    }

    val k1 = sorted[low]
    val k2 = sorted[high]
    val c1 = k1.colorValue ?: defaultColor
    val c2 = k2.colorValue ?: defaultColor
    val dt = (k2.timeMs - k1.timeMs).toFloat()
    if (dt <= 0.0001f) return c2

    val rawT = ((timeMs - k1.timeMs).toFloat() / dt).coerceIn(0f, 1f)
    val t = applyEasing(rawT, k1.easing).coerceIn(0f, 1f)
    return lerpArgb(c1, c2, t)
  }

  private fun isSorted(list: List<Keyframe>): Boolean {
    for (i in 1 until list.size) {
      if (list[i].timeMs < list[i - 1].timeMs) return false
    }
    return true
  }

  private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5f * (
      (2f * p1) +
        (-p0 + p2) * t +
        (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
      )
  }

  fun applyEasing(t: Float, easing: EasingType): Float {
    val x = t.coerceIn(0f, 1f)
    return when (easing) {
      EasingType.LINEAR -> x
      EasingType.EASE_IN -> x * x * x
      EasingType.EASE_OUT -> 1f - (1f - x).pow(3f)
      EasingType.EASE_IN_OUT -> {
        if (x < 0.5f) 4f * x * x * x
        else 1f - (-2f * x + 2f).pow(3f) / 2f
      }
      EasingType.SMOOTH -> x * x * (3f - 2f * x)
      EasingType.BOUNCE -> bounceOut(x)
      EasingType.ELASTIC -> elasticOut(x)
    }
  }

  private fun bounceOut(x: Float): Float {
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
      x < 1f / d1 -> n1 * x * x
      x < 2f / d1 -> {
        val t = x - 1.5f / d1
        n1 * t * t + 0.75f
      }
      x < 2.5f / d1 -> {
        val t = x - 2.25f / d1
        n1 * t * t + 0.9375f
      }
      else -> {
        val t = x - 2.625f / d1
        n1 * t * t + 0.984375f
      }
    }
  }

  private fun elasticOut(x: Float): Float {
    if (x == 0f || x == 1f) return x
    val c4 = (2.0 * PI) / 3.0
    return (2.0.pow(-10.0 * x) * sin((x * 10.0 - 0.75) * c4) + 1.0).toFloat()
  }

  fun lerpArgb(c1: Int, c2: Int, t: Float): Int {
    val a1 = (c1 ushr 24) and 0xFF
    val r1 = (c1 ushr 16) and 0xFF
    val g1 = (c1 ushr 8) and 0xFF
    val b1 = c1 and 0xFF

    val a2 = (c2 ushr 24) and 0xFF
    val r2 = (c2 ushr 16) and 0xFF
    val g2 = (c2 ushr 8) and 0xFF
    val b2 = c2 and 0xFF

    val a = (a1 + (a2 - a1) * t).toInt().coerceIn(0, 255)
    val r = (r1 + (r2 - r1) * t).toInt().coerceIn(0, 255)
    val g = (g1 + (g2 - g1) * t).toInt().coerceIn(0, 255)
    val b = (b1 + (b2 - b1) * t).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
  }
}
