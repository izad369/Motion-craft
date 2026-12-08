package com.example.engine

import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.SceneObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class MotionSample(
  val timeMs: Long,
  val x: Float,
  val y: Float,
  val rotation: Float,
  val scaleX: Float,
  val scaleY: Float,
  val opacity: Float,
)

object MotionRecorderProcessor {

  /**
   * Converts raw touch-motion samples into smooth, velocity-preserving editable keyframes.
   * Uses a light Gaussian-like moving window filter to remove finger jitter while keeping
   * original timing, pauses, curves, and direction changes, followed by Ramer-Douglas-Peucker
   * simplification per property track.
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

    // Light 3-point weighted smoothing for x/y/rotation/scale (endpoints preserved!)
    val smoothed = deduplicated.mapIndexed { idx, s ->
      if (idx == 0 || idx == deduplicated.lastIndex) {
        s
      } else {
        val prev = deduplicated[idx - 1]
        val next = deduplicated[idx + 1]
        s.copy(
          x = prev.x * 0.2f + s.x * 0.6f + next.x * 0.2f,
          y = prev.y * 0.2f + s.y * 0.6f + next.y * 0.2f,
          rotation = prev.rotation * 0.2f + s.rotation * 0.6f + next.rotation * 0.2f,
          scaleX = prev.scaleX * 0.2f + s.scaleX * 0.6f + next.scaleX * 0.2f,
          scaleY = prev.scaleY * 0.2f + s.scaleY * 0.6f + next.scaleY * 0.2f,
        )
      }
    }

    val result = mutableListOf<Keyframe>()

    // 1. Simplify XY motion path together in 2D space+time so curved trajectories stay faithful
    val posTolerance = max(2.5f, canvasDiagonal * 0.0022f)
    val keptPositionIndices = simplifyXyPathWithTime(smoothed, posTolerance)
    val xValuesChanged = hasVariation(smoothed.map { it.x }, 1.5f)
    val yValuesChanged = hasVariation(smoothed.map { it.y }, 1.5f)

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
    } else {
      // Even if user barely moved, preserve start/end position anchor
      val first = smoothed.first()
      result.add(Keyframe(timeMs = first.timeMs, property = KeyframeProperty.X, value = first.x, easing = EasingType.SMOOTH, isRecorded = true))
      result.add(Keyframe(timeMs = first.timeMs, property = KeyframeProperty.Y, value = first.y, easing = EasingType.SMOOTH, isRecorded = true))
    }

    // 2. Simplify Rotation
    if (hasVariation(smoothed.map { it.rotation }, 0.8f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.rotation }, epsilon = 1.2f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.ROTATION, value = s.rotation, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 3. Simplify Scale X & Y
    if (hasVariation(smoothed.map { it.scaleX }, 0.02f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.scaleX }, epsilon = 0.015f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_X, value = s.scaleX, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }
    if (hasVariation(smoothed.map { it.scaleY }, 0.02f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.scaleY }, epsilon = 0.015f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_Y, value = s.scaleY, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    // 4. Simplify Opacity
    if (hasVariation(smoothed.map { it.opacity }, 0.02f)) {
      val indices = simplifyScalarTrack(smoothed.map { it.timeMs to it.opacity }, epsilon = 0.015f)
      indices.forEach { idx ->
        val s = smoothed[idx]
        result.add(Keyframe(timeMs = s.timeMs, property = KeyframeProperty.OPACITY, value = s.opacity, easing = EasingType.SMOOTH, isRecorded = true))
      }
    }

    return result.sortedBy { it.timeMs }
  }

  private fun sampleToKeyframes(
    s: MotionSample,
    easing: EasingType,
    isRecorded: Boolean,
  ): List<Keyframe> = listOf(
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.X, value = s.x, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.Y, value = s.y, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.ROTATION, value = s.rotation, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_X, value = s.scaleX, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.SCALE_Y, value = s.scaleY, easing = easing, isRecorded = isRecorded),
    Keyframe(timeMs = s.timeMs, property = KeyframeProperty.OPACITY, value = s.opacity, easing = easing, isRecorded = isRecorded),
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

  /**
   * 3D Ramer-Douglas-Peucker over (x, y, normalizedTime) so both spatial curves AND
   * pauses/speed changes along straight lines are faithfully preserved.
   */
  private fun simplifyXyPathWithTime(samples: List<MotionSample>, epsilon: Float): List<Int> {
    if (samples.size <= 2) return samples.indices.toList()
    val keep = BooleanArray(samples.size)
    keep[0] = true
    keep[samples.lastIndex] = true

    val totalDuration = max(1L, samples.last().timeMs - samples.first().timeMs).toFloat()
    // Estimate total spatial path length to scale time dimension proportionally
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
    // Also guarantee minimum sampling interval (e.g., <= 250ms gap during active motion) for smooth spline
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

  fun generatePresetKeyframes(
    obj: SceneObject,
    preset: AnimationPreset,
    startTimeMs: Long,
    durationMs: Long = 1000L,
    canvasWidth: Int,
    canvasHeight: Int,
  ): List<Keyframe> {
    val t0 = startTimeMs.coerceAtLeast(0L)
    val d = durationMs.coerceAtLeast(200L)
    val t1 = t0 + d
    val offX = canvasWidth * 0.45f + obj.width * 0.6f
    val offY = canvasHeight * 0.45f + obj.height * 0.6f

    return when (preset) {
      AnimationPreset.FADE_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.FADE_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
      AnimationPreset.MOVE_IN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = -obj.width, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t0 + d / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.MOVE_OUT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = canvasWidth + obj.width, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0 + (d * 2) / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
      AnimationPreset.SLIDE_LEFT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x + offX, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.SLIDE_RIGHT -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.X, value = obj.x - offX, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.X, value = obj.x, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.SLIDE_UP -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y + offY, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_OUT),
      )
      AnimationPreset.SLIDE_DOWN -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y - offY, easing = EasingType.EASE_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_OUT),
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
      AnimationPreset.ROTATE -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.ROTATION, value = obj.rotation, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.ROTATION, value = obj.rotation + 360f, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.BOUNCE -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y - 180f, easing = EasingType.BOUNCE),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.BOUNCE),
      )
      AnimationPreset.SHAKE -> {
        val steps = 6
        val kfs = mutableListOf<Keyframe>()
        for (i in 0..steps) {
          val t = t0 + (d * i) / steps
          val offset = when {
            i == 0 || i == steps -> 0f
            i % 2 == 1 -> -26f
            else -> 26f
          }
          kfs.add(Keyframe(timeMs = t, property = KeyframeProperty.X, value = obj.x + offset, easing = EasingType.LINEAR))
        }
        kfs
      }
      AnimationPreset.PULSE -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.SCALE_X, value = obj.scaleX * 1.24f, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = obj.scaleX, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * 1.24f, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
      )
      AnimationPreset.FLOATING -> listOf(
        Keyframe(timeMs = t0, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 2, property = KeyframeProperty.Y, value = obj.y - 42f, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t1, property = KeyframeProperty.Y, value = obj.y, easing = EasingType.EASE_IN_OUT),
      )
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
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.SCALE_X, value = obj.scaleX * 1.18f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_X, value = 0.04f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0, property = KeyframeProperty.SCALE_Y, value = obj.scaleY, easing = EasingType.EASE_IN_OUT),
        Keyframe(timeMs = t0 + d / 4, property = KeyframeProperty.SCALE_Y, value = obj.scaleY * 1.18f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.SCALE_Y, value = 0.04f, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t0 + (d * 2) / 3, property = KeyframeProperty.OPACITY, value = obj.opacity, easing = EasingType.EASE_IN),
        Keyframe(timeMs = t1, property = KeyframeProperty.OPACITY, value = 0f, easing = EasingType.EASE_IN),
      )
    }
  }
}
