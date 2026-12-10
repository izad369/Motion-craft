package com.example.engine

import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.CustomMotionPreset
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.NormalizedPoint
import com.example.model.ObjectType
import com.example.model.RelativeKeyframe
import com.example.model.SceneObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MotionSample(
  val timeMs: Long,
  val x: Float,
  val y: Float,
  val width: Float = 240f,
  val height: Float = 240f,
  val rotation: Float,
  val scaleX: Float,
  val scaleY: Float,
  val opacity: Float,
  val fillColor: Int = 0xFF38BDF8.toInt(),
  val strokeColor: Int = 0xFFFFFFFF.toInt(),
)

object MotionRecorderProcessor {

  /**
   * Converts raw touch-motion & live property-edit samples into smooth, velocity-preserving
   * editable keyframes covering Position (X, Y), Dimensions (Width, Height), Rotation,
   * Scale (Scale X, Scale Y), Opacity, Fill Color, and Stroke Color.
   */
  fun processSamplesToKeyframes(
    rawSamples: List<MotionSample>,
    canvasDiagonal: Float,
  ): List<Keyframe> {
    if (rawSamples.isEmpty()) return emptyList()
    val sorted = rawSamples.sortedBy { it.timeMs }
    val deduplicated = mutableListOf<MotionSample>()
    for (sample in sorted) {
      if (deduplicated.isEmpty() || sample.timeMs > deduplicated.last().timeMs) {
        deduplicated.add(sample)
      } else {
        deduplicated[deduplicated.lastIndex] = sample
      }
    }
    if (deduplicated.size == 1) {
      val s = deduplicated.first()
      return sampleToKeyframes(s, EasingType.SMOOTH, isRecorded = true)
    }

    // Light 3-point weighted smoothing for spatial/scale scalars (endpoints preserved)
    val smoothed = deduplicated.mapIndexed { idx, s ->
      if (idx == 0 || idx == deduplicated.lastIndex) {
        s
      } else {
        val prev = deduplicated[idx - 1]
        val next = deduplicated[idx + 1]
        s.copy(
          x = prev.x * 0.2f + s.x * 0.6f + next.x * 0.2f,
          y = prev.y * 0.2f + s.y * 0.6f + next.y * 0.2f,
          width = prev.width * 0.2f + s.width * 0.6f + next.width * 0.2f,
          height = prev.height * 0.2f + s.height * 0.6f + next.height * 0.2f,
          rotation = prev.rotation * 0.2f + s.rotation * 0.6f + next.rotation * 0.2f,
          scaleX = prev.scaleX * 0.2f + s.scaleX * 0.6f + next.scaleX * 0.2f,
          scaleY = prev.scaleY * 0.2f + s.scaleY * 0.6f + next.scaleY * 0.2f,
        )
      }
    }

    val result = mutableListOf<Keyframe>()

    // 1. Simplify XY motion path together in 2D space+time
    val posTolerance = max(2.5f, canvasDiagonal * 0.0022f)
    val keptPositionIndices = simplifyXyPathWithTime(smoothed, posTolerance)
    val xValuesChanged = hasVariation(smoothed.map { it.x }, 1.2f)
    val yValuesChanged = hasVariation(smoothed.map { it.y }, 1.2f)

    if (xValuesChanged || yValuesChanged) {
      for (idx in keptPositionIndices) {
        val s = smoothed[idx]
        if (xValuesChanged) {
          result.add(
            Keyframe(
              timeMs = s.timeMs,
              property = KeyframeProperty.X,
              value = s.x,
              easing = EasingType.SMOOTH,
              isRecorded = true,
            )
          )
        }
        if (yValuesChanged) {
          result.add(
            Keyframe(
              timeMs = s.timeMs,
              property = KeyframeProperty.Y,
              value = s.y,
              easing = EasingType.SMOOTH,
              isRecorded = true,
            )
          )
        }
      }
    }

    // 2. Width & Height (captured when edited via Properties panel or box resize handles during recording)
    if (hasVariation(smoothed.map { it.width }, 1.2f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.width }, epsilon = 1.0f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.WIDTH, value = s.width, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }
    if (hasVariation(smoothed.map { it.height }, 1.2f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.height }, epsilon = 1.0f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.HEIGHT, value = s.height, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 3. Rotation
    if (hasVariation(smoothed.map { it.rotation }, 0.8f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.rotation }, epsilon = 1.1f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.ROTATION, value = s.rotation, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 4. Scale X & Y
    if (hasVariation(smoothed.map { it.scaleX }, 0.015f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.scaleX }, epsilon = 0.012f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_X, value = s.scaleX, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }
    if (hasVariation(smoothed.map { it.scaleY }, 0.015f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.scaleY }, epsilon = 0.012f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_Y, value = s.scaleY, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 5. Opacity
    if (hasVariation(smoothed.map { it.opacity }, 0.015f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.opacity }, epsilon = 0.012f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.OPACITY, value = s.opacity, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 6. Fill / Text Color transitions
    extractColorTransitionKeyframes(
      samples = deduplicated,
      property = KeyframeProperty.FILL_COLOR,
      colorSelector = { it.fillColor },
      out = result,
    )

    // 7. Stroke Color transitions
    extractColorTransitionKeyframes(
      samples = deduplicated,
      property = KeyframeProperty.STROKE_COLOR,
      colorSelector = { it.strokeColor },
      out = result,
    )

    // If user held recording without moving or editing any property, preserve initial position anchor
    if (result.isEmpty()) {
      val first = smoothed.first()
      result.add(Keyframe(timeMs = first.timeMs, property = KeyframeProperty.X, value = first.x, easing = EasingType.SMOOTH, isRecorded = true))
      result.add(Keyframe(timeMs = first.timeMs, property = KeyframeProperty.Y, value = first.y, easing = EasingType.SMOOTH, isRecorded = true))
    }

    return result.sortedBy { it.timeMs }
  }

  private fun extractColorTransitionKeyframes(
    samples: List<MotionSample>,
    property: KeyframeProperty,
    colorSelector: (MotionSample) -> Int,
    out: MutableList<Keyframe>,
  ) {
    val firstColor = colorSelector(samples.first())
    if (samples.all { colorSelector(it) == firstColor }) return

    var lastAddedColor = firstColor
    out.add(
      Keyframe(
        timeMs = samples.first().timeMs,
        property = property,
        colorValue = firstColor,
        easing = EasingType.EASE_IN_OUT,
        isRecorded = true,
      )
    )
    for (i in 1 until samples.size) {
      val c = colorSelector(samples[i])
      if (c != lastAddedColor) {
        out.add(
          Keyframe(
            timeMs = samples[i].timeMs,
            property = property,
            colorValue = c,
            easing = EasingType.EASE_IN_OUT,
            isRecorded = true,
          )
        )
        lastAddedColor = c
      }
    }
  }

  private fun sampleToKeyframes(
    s: MotionSample,
    easing: EasingType,
    isRecorded: Boolean,
  ): List<Keyframe> = listOf(
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.X, value = s.x, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.Y, value = s.y, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.WIDTH, value = s.width, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.HEIGHT, value = s.height, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.ROTATION, value = s.rotation, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_X, value = s.scaleX, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_Y, value = s.scaleY, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.OPACITY, value = s.opacity, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.FILL_COLOR, colorValue = s.fillColor, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.STROKE_COLOR, colorValue = s.strokeColor, easing = easing, isRecorded = isRecorded),
  )

  private fun hasVariation(values: List<Float>, threshold: Float): Boolean {
    if (values.size < 2) return false
    var minV = values[0]
    var maxV = values[0]
    for (v in values) {
      minV = min(minV, v)
      maxV = max(maxV, v)
    }
    return (maxV - minV) >= threshold
  }

  private fun simplifyXyPathWithTime(samples: List<MotionSample>, epsilon: Float): List<Int> {
    if (samples.size <= 2) return samples.indices.toList()
    val keep = BooleanArray(samples.size)
    keep[0] = true
    keep[samples.lastIndex] = true

    val totalDuration = max(1L, samples.last().timeMs - samples.first().timeMs).toFloat()
    var pathLen = 0f
    for (i in 1 until samples.size) {
      pathLen += hypot(samples[i].x - samples[i - 1].x, samples[i].y - samples[i - 1].y)
    }
    val timeWeight = max(120f, pathLen * 0.5f) / totalDuration

    fun recurse(start: Int, end: Int) {
      if (end - start <= 1) return
      val a = samples[start]
      val b = samples[end]
      val az = (a.timeMs - samples.first().timeMs) * timeWeight
      val bz = (b.timeMs - samples.first().timeMs) * timeWeight

      val abx = b.x - a.x
      val aby = b.y - a.y
      val abz = bz - az
      val abLenSq = abx * abx + aby * aby + abz * abz

      var maxDist = -1f
      var splitIdx = -1

      for (i in (start + 1) until end) {
        val p = samples[i]
        val pz = (p.timeMs - samples.first().timeMs) * timeWeight
        val apx = p.x - a.x
        val apy = p.y - a.y
        val apz = pz - az

        val dist = if (abLenSq < 0.0001f) {
          hypot(apx, hypot(apy, apz))
        } else {
          val t = ((apx * abx + apy * aby + apz * abz) / abLenSq).coerceIn(0f, 1f)
          val cx = a.x + t * abx
          val cy = a.y + t * aby
          val cz = az + t * abz
          hypot(p.x - cx, hypot(p.y - cy, pz - cz))
        }
        if (dist > maxDist) {
          maxDist = dist
          splitIdx = i
        }
      }

      if (maxDist > epsilon && splitIdx != -1) {
        keep[splitIdx] = true
        recurse(start, splitIdx)
        recurse(splitIdx, end)
      }
    }

    recurse(0, samples.lastIndex)
    val finalIndices = mutableListOf<Int>()
    var lastKeptTime = samples.first().timeMs
    for (i in samples.indices) {
      if (keep[i] || (samples[i].timeMs - lastKeptTime >= 220L && i != samples.lastIndex)) {
        finalIndices.add(i)
        lastKeptTime = samples[i].timeMs
      }
    }
    return finalIndices
  }

  private fun simplifyScalarTrack(points: List<Pair<Long, Float>>, epsilon: Float): List<Int> {
    if (points.size <= 2) return points.indices.toList()
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true

    fun recurse(start: Int, end: Int) {
      if (end - start <= 1) return
      val (t0, v0) = points[start]
      val (t1, v1) = points[end]
      val dt = max(1L, t1 - t0).toFloat()

      var maxErr = -1f
      var bestIdx = -1
      for (i in (start + 1) until end) {
        val (ti, vi) = points[i]
        val interp = v0 + (v1 - v0) * ((ti - t0) / dt)
        val err = abs(vi - interp)
        if (err > maxErr) {
          maxErr = err
          bestIdx = i
        }
      }
      if (maxErr > epsilon && bestIdx != -1) {
        keep[bestIdx] = true
        recurse(start, bestIdx)
        recurse(bestIdx, end)
      }
    }

    recurse(0, points.lastIndex)
    return points.indices.filter { keep[it] }
  }

  fun reverseTrack(track: AnimationTrack): AnimationTrack {
    if (track.keyframes.size < 2) return track
    val minT = track.keyframes.minOf { it.timeMs }
    val maxT = track.keyframes.maxOf { it.timeMs }
    val reversed = track.keyframes.map { kf ->
      kf.copy(timeMs = minT + (maxT - kf.timeMs))
    }.sortedBy { it.timeMs }
    return track.copy(keyframes = reversed)
  }

  fun scaleTrackDuration(track: AnimationTrack, factor: Float): AnimationTrack {
    if (track.keyframes.size < 2) return track
    val clamped = factor.coerceIn(0.2f, 5f)
    val minT = track.keyframes.minOf { it.timeMs }
    val scaled = track.keyframes.map { kf ->
      kf.copy(timeMs = minT + ((kf.timeMs - minT) * clamped).toLong())
    }
    val newEnd = if (track.recordedEndMs > track.recordedStartMs) {
      track.recordedStartMs + ((track.recordedEndMs - track.recordedStartMs) * clamped).toLong()
    } else {
      scaled.maxOfOrNull { it.timeMs } ?: track.recordedEndMs
    }
    return track.copy(keyframes = scaled, recordedEndMs = newEnd)
  }

  fun duplicateTrackCycle(track: AnimationTrack, gapMs: Long = 200L): AnimationTrack {
    if (track.keyframes.isEmpty()) return track
    val minT = track.keyframes.minOf { it.timeMs }
    val maxT = track.keyframes.maxOf { it.timeMs }
    val shift = (maxT - minT) + gapMs
    val duplicated = track.keyframes.map { kf ->
      kf.copy(id = java.util.UUID.randomUUID().toString(), timeMs = kf.timeMs + shift)
    }
    return track.copy(
      keyframes = (track.keyframes + duplicated).sortedBy { it.timeMs },
      recordedEndMs = max(track.recordedEndMs, maxT + shift),
    )
  }

  fun recommendedLoopModeForPreset(preset: AnimationPreset): LoopMode = when (preset) {
    AnimationPreset.CONTINUOUS_SPIN,
    AnimationPreset.COLOR_CYCLING,
    AnimationPreset.FLOATING,
    AnimationPreset.SWING -> LoopMode.LOOP
    else -> LoopMode.NONE
  }

  fun generatePresetKeyframes(
    obj: SceneObject,
    preset: AnimationPreset,
    startTimeMs: Long,
    durationMs: Long = 1000L,
    canvasWidth: Int,
    canvasHeight: Int,
    intensity: Float = 1f,
    secondaryColor: Int = 0xFFF43F5E.toInt(),
  ): List<Keyframe> {
    val t0 = startTimeMs.coerceAtLeast(0L)
    val d = durationMs.coerceAtLeast(200L)
    val t1 = t0 + d
    val k = intensity.coerceIn(0.25f, 2.5f)
    val offX = (canvasWidth * 0.28f) * k
    val offY = (canvasHeight * 0.28f) * k
    val fullOffX = (canvasWidth * 0.48f + obj.width * 0.6f) * min(1.5f, k)
    val startColor = if (obj.type == ObjectType.TEXT) obj.textColor else obj.fillColor

    return when (preset) {
      // --- POSITION ---
      AnimationPreset.MOVE_LEFT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x - offX, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.MOVE_RIGHT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x + offX, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.MOVE_UP -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y - offY, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.MOVE_DOWN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y + offY, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.MOVE_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x - fullOffX, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0 + d / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.MOVE_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x + fullOffX, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0 + (d * 2) / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
      AnimationPreset.BOUNCE -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y - 160f * k, easing = EasingType.BOUNCE),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.BOUNCE),
      )
      AnimationPreset.SHAKE -> {
        val steps = 8
        val kfs = mutableListOf<Keyframe>()
        val amp = 26f * k
        for (i in 0..steps) {
          val t = t0 + (d * i) / steps
          val offset = when {
            i == 0 || i == steps -> 0f
            i % 2 == 1 -> -amp
            else -> amp
          }
          kfs.add(Keyframe(timeMs = t, property = KeyframeProperty.X, value = obj.x + offset, easing = EasingType.LINEAR))
        }
        kfs
      }
      AnimationPreset.FLOATING -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.Y, value = obj.y - 42f * k, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
      )

      // --- ROTATION ---
      AnimationPreset.ROTATE_CW -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.ROTATION, value = obj.rotation + 360f * k, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.ROTATE_CCW -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.ROTATION, value = obj.rotation - 360f * k, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.CONTINUOUS_SPIN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.LINEAR),
        Keyframe(timeMs = t1, property = KeyframeProperty.ROTATION, value = obj.rotation + 360f * k, easing = EasingType.LINEAR),
      )
      AnimationPreset.SWING -> {
        val deg = 24f * k
        listOf(
          Keyframe(timeMs = t0, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + d / 5, property = KeyframeProperty.ROTATION, value = obj.rotation + deg, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + (d * 2) / 5, property = KeyframeProperty.ROTATION, value = obj.rotation - deg, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + (d * 3) / 5, property = KeyframeProperty.ROTATION, value = obj.rotation + deg * 0.6f, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + (d * 4) / 5, property = KeyframeProperty.ROTATION, value = obj.rotation - deg * 0.4f, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.EASE_IN_OUT),
        )
      }

      // --- SCALE ---
      AnimationPreset.GROW -> {
        val targetSx = obj.scaleX * (1f + 0.45f * k)
        val targetSy = obj.scaleY * (1f + 0.45f * k)
        listOf(
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX * 0.4f, easing = EasingType.EASE_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = targetSx, easing = EasingType.EASE_OUT),
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * 0.4f, easing = EasingType.EASE_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = targetSy, easing = EasingType.EASE_OUT),
        )
      }
      AnimationPreset.SHRINK -> {
        val endFactor = (1f - 0.55f * k).coerceIn(0.1f, 0.85f)
        listOf(
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = obj.scaleX * endFactor, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * endFactor, easing = EasingType.EASE_IN_OUT),
        )
      }
      AnimationPreset.PULSE -> {
        val peak = 1f + 0.24f * k
        listOf(
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.SCALE_X, value = obj.scaleX * peak, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * peak, easing = EasingType.EASE_IN_OUT),
          Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
        )
      }
      AnimationPreset.POP_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = 0.05f, easing = EasingType.ELASTIC),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.ELASTIC),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = 0.05f, easing = EasingType.ELASTIC),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.ELASTIC),
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.POP_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.SCALE_X, value = obj.scaleX * (1f + 0.18f * k), easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = 0.04f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * (1f + 0.18f * k), easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = 0.04f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0 + (d * 2) / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
      AnimationPreset.ZOOM_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = 0.05f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = 0.05f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.ZOOM_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = 0.05f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = 0.05f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )

      // --- COLOR ---
      AnimationPreset.COLOR_TRANSITION -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.FILL_COLOR, colorValue = secondaryColor, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.FADE_BETWEEN_COLORS -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.FILL_COLOR, colorValue = secondaryColor, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.COLOR_CYCLING -> {
        val alpha = (startColor ushr 24) and 0xFF
        val c1 = hsvToArgb(alpha, 0f, 0.85f, 0.96f)
        val c2 = hsvToArgb(alpha, 65f, 0.85f, 0.96f)
        val c3 = hsvToArgb(alpha, 150f, 0.85f, 0.92f)
        val c4 = hsvToArgb(alpha, 240f, 0.85f, 0.96f)
        listOf(
          Keyframe(timeMs = t0, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.LINEAR),
          Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.FILL_COLOR, colorValue = c1, easing = EasingType.LINEAR),
          Keyframe(timeMs = t0 + (d * 2) / 4, property = KeyframeProperty.FILL_COLOR, colorValue = c2, easing = EasingType.LINEAR),
          Keyframe(timeMs = t0 + (d * 3) / 4, property = KeyframeProperty.FILL_COLOR, colorValue = c3, easing = EasingType.LINEAR),
          Keyframe(timeMs = t1, property = KeyframeProperty.FILL_COLOR, colorValue = c4, easing = EasingType.LINEAR),
        )
      }
      AnimationPreset.FLASH_HIGHLIGHT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.LINEAR),
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.FILL_COLOR, colorValue = secondaryColor, easing = EasingType.LINEAR),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.LINEAR),
        Keyframe(timeMs = t0 + (d * 3) / 4, property = KeyframeProperty.FILL_COLOR, colorValue = secondaryColor, easing = EasingType.LINEAR),
        Keyframe(timeMs = t1, property = KeyframeProperty.FILL_COLOR, colorValue = startColor, easing = EasingType.LINEAR),
      )
      AnimationPreset.FADE_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.FADE_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
    }
  }

  private fun hsvToArgb(alpha: Int, hueDeg: Float, saturation: Float, value: Float): Int {
    val c = value * saturation
    val x = c * (1f - abs((hueDeg / 60f) % 2f - 1f))
    val m = value - c
    val (r1, g1, b1) = when {
      hueDeg < 60f -> Triple(c, x, 0f)
      hueDeg < 120f -> Triple(x, c, 0f)
      hueDeg < 180f -> Triple(0f, c, x)
      hueDeg < 240f -> Triple(0f, x, c)
      hueDeg < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return ((alpha and 0xFF) shl 24) or (r shl 16) or (g shl 8) or b
  }

  fun extractCustomPreset(
    name: String,
    sourceObj: SceneObject,
  ): CustomMotionPreset? {
    val recordedOnly = sourceObj.track.keyframes.filter { it.isRecorded }
    val sourceKfs = if (recordedOnly.size >= 2) recordedOnly else sourceObj.track.keyframes
    if (sourceKfs.isEmpty()) return null

    val minT = sourceKfs.minOf { it.timeMs }
    val maxT = sourceKfs.maxOf { it.timeMs }
    val dur = max(200L, maxT - minT)
    val anchor = AnimationEvaluator.evaluateLocal(sourceObj, minT)

    val relKfs = sourceKfs.mapNotNull { kf ->
      val offset = (kf.timeMs - minT).coerceAtLeast(0L)
      when (kf.property) {
        KeyframeProperty.X -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.X,
          deltaValue = kf.value - anchor.x,
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.Y -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.Y,
          deltaValue = kf.value - anchor.y,
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.ROTATION -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.ROTATION,
          deltaValue = kf.value - anchor.rotation,
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.WIDTH -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.WIDTH,
          factorValue = kf.value / max(1f, anchor.width),
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.HEIGHT -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.HEIGHT,
          factorValue = kf.value / max(1f, anchor.height),
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.SCALE_X -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.SCALE_X,
          factorValue = kf.value / max(0.05f, anchor.scaleX),
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.SCALE_Y -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.SCALE_Y,
          factorValue = kf.value / max(0.05f, anchor.scaleY),
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.OPACITY -> RelativeKeyframe(
          offsetMs = offset,
          property = KeyframeProperty.OPACITY,
          factorValue = kf.value / max(0.05f, anchor.opacity),
          easing = kf.easing,
          isRecorded = true,
        )
        KeyframeProperty.FILL_COLOR, KeyframeProperty.STROKE_COLOR -> RelativeKeyframe(
          offsetMs = offset,
          property = kf.property,
          colorValue = kf.colorValue,
          easing = kf.easing,
          isRecorded = true,
        )
      }
    }.sortedBy { it.offsetMs }

    if (relKfs.isEmpty()) return null

    val sampleCount = 24
    val rawPts = (0..sampleCount).map { idx ->
      val t = minT + (dur * idx) / sampleCount
      val ev = AnimationEvaluator.evaluateLocal(sourceObj, t)
      ev.x to ev.y
    }
    val minX = rawPts.minOf { it.first }
    val maxX = rawPts.maxOf { it.first }
    val minY = rawPts.minOf { it.second }
    val maxY = rawPts.maxOf { it.second }
    val span = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
    val cx = (minX + maxX) / 2f
    val cy = (minY + maxY) / 2f
    val preview = rawPts.map { (px, py) ->
      NormalizedPoint(
        x = (0.5f + ((px - cx) / span) * 0.72f).coerceIn(0.08f, 0.92f),
        y = (0.5f + ((py - cy) / span) * 0.72f).coerceIn(0.08f, 0.92f),
      )
    }

    return CustomMotionPreset(
      name = name.trim().ifBlank { "Recorded Motion" },
      durationMs = dur,
      relativeKeyframes = relKfs,
      previewPath = preview,
    )
  }

  fun applyCustomPresetToObject(
    targetObj: SceneObject,
    preset: CustomMotionPreset,
    startTimeMs: Long,
    targetDurationMs: Long = preset.durationMs,
    speedMultiplier: Float = 1f,
  ): AnimationTrack {
    val cleanStart = startTimeMs.coerceAtLeast(0L)
    val cleanDur = targetDurationMs.coerceAtLeast(200L)
    val baseDur = max(1L, preset.durationMs).toDouble()
    val timeRatio = cleanDur.toDouble() / baseDur

    val baseX = targetObj.x
    val baseY = targetObj.y
    val baseRot = targetObj.rotation
    val baseW = targetObj.width
    val baseH = targetObj.height
    val baseSx = targetObj.scaleX
    val baseSy = targetObj.scaleY
    val baseOp = targetObj.opacity

    val kfs = preset.relativeKeyframes.map { rel ->
      val t = cleanStart + (rel.offsetMs * timeRatio).toLong()
      if (rel.property.isColor) {
        Keyframe(
          timeMs = t,
          property = rel.property,
          colorValue = rel.colorValue,
          easing = rel.easing,
          isRecorded = rel.isRecorded,
        )
      } else {
        val valOut = when (rel.property) {
          KeyframeProperty.X -> baseX + rel.deltaValue
          KeyframeProperty.Y -> baseY + rel.deltaValue
          KeyframeProperty.ROTATION -> baseRot + rel.deltaValue
          KeyframeProperty.WIDTH -> (baseW * rel.factorValue).coerceAtLeast(16f)
          KeyframeProperty.HEIGHT -> (baseH * rel.factorValue).coerceAtLeast(16f)
          KeyframeProperty.SCALE_X -> (baseSx * rel.factorValue).coerceIn(0.05f, 8f)
          KeyframeProperty.SCALE_Y -> (baseSy * rel.factorValue).coerceIn(0.05f, 8f)
          KeyframeProperty.OPACITY -> (baseOp * rel.factorValue).coerceIn(0f, 1f)
          KeyframeProperty.FILL_COLOR, KeyframeProperty.STROKE_COLOR -> 0f
        }
        Keyframe(
          timeMs = t,
          property = rel.property,
          value = valOut,
          easing = rel.easing,
          isRecorded = rel.isRecorded,
        )
      }
    }.sortedBy { it.timeMs }

    return targetObj.track.copy(
      keyframes = kfs,
      speedMultiplier = speedMultiplier.coerceIn(0.25f, 4f),
      hasRecordedMotion = true,
      recordedStartMs = cleanStart,
      recordedEndMs = cleanStart + cleanDur,
    )
  }
}
