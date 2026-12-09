package com.example

import com.example.data.MotionCraftSerializer
import com.example.engine.AnimationEvaluator
import com.example.engine.AudioClipMixer
import com.example.engine.MotionRecorderProcessor
import com.example.engine.MotionSample
import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.AudioTrackClip
import com.example.model.BevelEffect
import com.example.model.CustomSticker
import com.example.model.EasingType
import com.example.model.GlowEffect
import com.example.model.GradientFillConfig
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.OutlineDashStyle
import com.example.model.ReflectionEffect
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShadowEffect
import com.example.model.ShapeEffects
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class AnimationEngineTest {

  @Test
  fun evaluator_handlesEasingsAndPingPongLoop() {
    val obj = SceneObject(
      name = "Box",
      type = ObjectType.SHAPE,
      x = 100f,
      y = 100f,
      track = AnimationTrack(
        keyframes = listOf(
          Keyframe(timeMs = 0L, property = KeyframeProperty.X, value = 100f, easing = EasingType.LINEAR),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.X, value = 500f, easing = EasingType.LINEAR),
        ),
        loopMode = LoopMode.PING_PONG,
      ),
    )

    assertEquals(100f, AnimationEvaluator.evaluateLocal(obj, 0L).x, 0.5f)
    assertEquals(300f, AnimationEvaluator.evaluateLocal(obj, 500L).x, 0.5f)
    assertEquals(500f, AnimationEvaluator.evaluateLocal(obj, 1000L).x, 0.5f)
    assertEquals(300f, AnimationEvaluator.evaluateLocal(obj, 1500L).x, 0.5f)
  }

  @Test
  fun evaluator_inheritsGroupTransformAndColorLerp() {
    val group = SceneObject(
      id = "grp",
      name = "Group",
      type = ObjectType.GROUP,
      x = 200f,
      y = 200f,
      track = AnimationTrack(
        keyframes = listOf(
          Keyframe(timeMs = 0L, property = KeyframeProperty.X, value = 200f, easing = EasingType.LINEAR),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.X, value = 400f, easing = EasingType.LINEAR),
        )
      ),
    )
    val child = SceneObject(
      id = "child",
      name = "Child",
      type = ObjectType.SHAPE,
      parentGroupId = "grp",
      x = 250f,
      y = 200f,
      track = AnimationTrack(
        keyframes = listOf(
          Keyframe(timeMs = 0L, property = KeyframeProperty.FILL_COLOR, colorValue = 0xFF000000.toInt(), easing = EasingType.LINEAR),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.FILL_COLOR, colorValue = 0xFFFFFFFF.toInt(), easing = EasingType.LINEAR),
        )
      ),
    )
    val map = mapOf(group.id to group, child.id to child)
    assertEquals(250f, AnimationEvaluator.evaluateObject(child, 0L, map).x, 0.5f)
    assertEquals(450f, AnimationEvaluator.evaluateObject(child, 1000L, map).x, 0.5f)
    val midColor = AnimationEvaluator.evaluateObject(child, 500L, map).fillColor
    val red = (midColor ushr 16) and 0xFF
    assertTrue("Mid color red channel should be ~127, was $red", red in 125..129)
  }

  @Test
  fun evaluator_enforcesObjectVisibilityTimelineWindows() {
    val projDur = 10_000L
    val triangle = SceneObject(
      id = "tri",
      name = "Triangle",
      type = ObjectType.SHAPE,
      startTimeMs = 0L,
      endTimeMs = 8000L,
    )
    val circle = SceneObject(
      id = "cir",
      name = "Circle",
      type = ObjectType.SHAPE,
      startTimeMs = 3000L,
      endTimeMs = null,
    )
    val star = SceneObject(
      id = "star",
      name = "Star",
      type = ObjectType.SHAPE,
      startTimeMs = 6000L,
      endTimeMs = 9000L,
    )
    val map = listOf(triangle, circle, star).associateBy { it.id }

    assertTrue(AnimationEvaluator.isObjectVisibleAt(triangle, 0L, projDur, map))
    assertFalse(AnimationEvaluator.isObjectVisibleAt(circle, 0L, projDur, map))
    assertFalse(AnimationEvaluator.isObjectVisibleAt(star, 0L, projDur, map))

    assertTrue(AnimationEvaluator.isObjectVisibleAt(triangle, 3500L, projDur, map))
    assertTrue(AnimationEvaluator.isObjectVisibleAt(circle, 3500L, projDur, map))
    assertFalse(AnimationEvaluator.isObjectVisibleAt(star, 3500L, projDur, map))

    assertTrue(AnimationEvaluator.isObjectVisibleAt(star, 7000L, projDur, map))
    assertFalse(AnimationEvaluator.isObjectVisibleAt(triangle, 8500L, projDur, map))
    assertTrue(AnimationEvaluator.isObjectVisibleAt(circle, 9500L, projDur, map))
    assertFalse(AnimationEvaluator.isObjectVisibleAt(star, 9500L, projDur, map))
  }

  @Test
  fun motionRecorder_preservesCurvedPathAndSupportsReverseAndSpeedScale() {
    val samples = (0..40).map { i ->
      val t = i * 50L
      val angle = (i / 40.0) * Math.PI
      MotionSample(
        timeMs = t,
        x = (640.0 + 250.0 * cos(angle)).toFloat(),
        y = (360.0 + 180.0 * sin(angle)).toFloat(),
        rotation = i * 3f,
        scaleX = 1f + i * 0.01f,
        scaleY = 1f + i * 0.01f,
        opacity = 1f,
      )
    }

    val keyframes = MotionRecorderProcessor.processSamplesToKeyframes(samples, 1468f)
    assertTrue("Should generate multiple keyframes for curve", keyframes.size >= 8)
    assertTrue(keyframes.all { it.isRecorded })

    val track = AnimationTrack(keyframes = keyframes, hasRecordedMotion = true, recordedStartMs = 0L, recordedEndMs = 2000L)
    val reversed = MotionRecorderProcessor.reverseTrack(track)
    assertEquals(track.keyframes.size, reversed.keyframes.size)

    val spedUp = MotionRecorderProcessor.scaleTrackDuration(track, 0.5f)
    assertEquals(1000L, spedUp.recordedEndMs)
  }

  @Test
  fun customMotionPreset_extractsAndReproducesPathOnAnotherObject() {
    val source = SceneObject(
      name = "Triangle",
      type = ObjectType.SHAPE,
      x = 200f,
      y = 200f,
      rotation = 0f,
      scaleX = 1f,
      scaleY = 1f,
      track = AnimationTrack(
        keyframes = listOf(
          Keyframe(timeMs = 0L, property = KeyframeProperty.X, value = 200f, isRecorded = true),
          Keyframe(timeMs = 0L, property = KeyframeProperty.Y, value = 200f, isRecorded = true),
          Keyframe(timeMs = 0L, property = KeyframeProperty.ROTATION, value = 0f, isRecorded = true),
          Keyframe(timeMs = 0L, property = KeyframeProperty.SCALE_X, value = 1f, isRecorded = true),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.X, value = 500f, isRecorded = true),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.Y, value = 350f, isRecorded = true),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.ROTATION, value = 90f, isRecorded = true),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.SCALE_X, value = 1.5f, isRecorded = true),
        ),
        hasRecordedMotion = true,
        recordedStartMs = 0L,
        recordedEndMs = 1000L,
      ),
    )

    val preset = MotionRecorderProcessor.extractCustomPreset("Arc Glide", source)
    assertNotNull(preset)
    assertEquals(1000L, preset!!.durationMs)
    assertTrue(preset.previewPath.size >= 2)

    val circle = SceneObject(
      name = "Circle",
      type = ObjectType.SHAPE,
      x = 800f,
      y = 400f,
      rotation = 10f,
      scaleX = 2f,
      scaleY = 2f,
    )
    val appliedTrack = MotionRecorderProcessor.applyCustomPresetToObject(
      targetObj = circle,
      preset = preset,
      startTimeMs = 2000L,
      targetDurationMs = 2000L,
      speedMultiplier = 1.5f,
    )
    val animatedCircle = circle.copy(track = appliedTrack)
    val endEval = AnimationEvaluator.evaluateLocal(animatedCircle, 4000L)
    assertEquals(1100f, endEval.x, 2f)
    assertEquals(550f, endEval.y, 2f)
    assertEquals(100f, endEval.rotation, 2f)
    assertEquals(3.0f, endEval.scaleX, 0.05f)
    assertEquals(1.5f, animatedCircle.track.speedMultiplier, 0.01f)

    // Library JSON persistence roundtrip
    val json = MotionCraftSerializer.customPresetsToJson(listOf(preset))
    val restored = MotionCraftSerializer.customPresetsFromJson(json)
    assertEquals(1, restored.size)
    assertEquals("Arc Glide", restored.first().name)
    assertEquals(preset.relativeKeyframes.size, restored.first().relativeKeyframes.size)
  }

  @Test
  fun audioMixer_mixesTrimmedOffsetAndMutedClipsAccurately() {
    val sampleRate = AudioClipMixer.TARGET_SAMPLE_RATE
    val halfSecFrames = sampleRate / 2
    val pcmA = ShortArray(halfSecFrames * 2) { 4000 }
    val pcmB = ShortArray(halfSecFrames * 2) { 2000 }

    val clipA = AudioTrackClip(
      id = "a",
      name = "Bed",
      assetFileName = "a.mp3",
      durationMs = 500L,
      timelineStartMs = 0L,
      trimStartMs = 0L,
      trimEndMs = 500L,
      volume = 0.5f,
      muted = false,
      waveformPeaks = AudioClipMixer.computeWaveformPeaks(pcmA, 20),
    )
    val clipB = AudioTrackClip(
      id = "b",
      name = "SFX",
      assetFileName = "b.wav",
      durationMs = 500L,
      timelineStartMs = 100L,
      trimStartMs = 100L,
      trimEndMs = 400L,
      volume = 1f,
      muted = false,
    )
    val clipMuted = clipB.copy(id = "c", muted = true, volume = 1f)

    assertEquals(20, clipA.waveformPeaks.size)
    assertEquals(300L, clipB.activeDurationMs)
    assertEquals(400L, clipB.timelineEndMs)

    val sources = listOf(
      AudioClipMixer.InMemoryMixSource(clipA, pcmA),
      AudioClipMixer.InMemoryMixSource(clipB, pcmB),
      AudioClipMixer.InMemoryMixSource(clipMuted, pcmB),
    )
    // Mix at 150ms: both clipA (4000 * 0.5 = 2000) and clipB (2000 * 1.0 = 2000) active; clipMuted ignored
    val mixAt150 = AudioClipMixer.mixInMemoryWindow(sources, windowStartMs = 150L, frameCount = 100)
    assertEquals(4000, mixAt150[0].toInt())

    // Mix at 450ms: only clipA active because clipB ends at 400ms
    val mixAt450 = AudioClipMixer.mixInMemoryWindow(sources, windowStartMs = 450L, frameCount = 100)
    assertEquals(2000, mixAt450[0].toInt())
  }

  @Test
  fun all17Presets_andAll7Easings_evaluateCleanly() {
    val obj = SceneObject(name = "Test", type = ObjectType.STICKER, x = 500f, y = 300f)
    AnimationPreset.entries.forEach { preset ->
      val kfs = MotionRecorderProcessor.generatePresetKeyframes(obj, preset, 500L, 1000L, 1280, 720)
      assertTrue("Preset $preset should produce >= 2 keyframes", kfs.size >= 2)
    }
    EasingType.entries.forEach { easing ->
      assertEquals(0f, AnimationEvaluator.applyEasing(0f, easing), 0.01f)
      assertEquals(1f, AnimationEvaluator.applyEasing(1f, easing), 0.01f)
    }
  }

  @Test
  fun projectJson_roundtripPreservesEffectsVisibilityAudioAndCustomStickers() {
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    val adapter = moshi.adapter(SceneProject::class.java)
    val fx = ShapeEffects(
      outlineDashStyle = OutlineDashStyle.DASHED,
      gradient = GradientFillConfig(
        enabled = true,
        colors = listOf(0xFF38BDF8.toInt(), 0xFF6366F1.toInt(), 0xFFEC4899.toInt()),
        stops = listOf(0f, 0.5f, 1f),
        angleDeg = 60f,
      ),
      bevel = BevelEffect(enabled = true, depth = 12f, lightAngleDeg = 45f),
      glow = GlowEffect(enabled = true, blurRadius = 22f, intensity = 0.9f),
      shadow = ShadowEffect(enabled = true, blurRadius = 16f, offsetX = 10f, offsetY = 14f),
      reflection = ReflectionEffect(enabled = true, alpha = 0.4f, gapPx = 8f, heightRatio = 0.5f),
    )
    val obj = SceneObject(
      name = "Hero",
      type = ObjectType.SHAPE,
      startTimeMs = 1500L,
      endTimeMs = 4500L,
      effects = fx,
      track = AnimationTrack(
        keyframes = MotionRecorderProcessor.generatePresetKeyframes(
          SceneObject(name = "Hero", type = ObjectType.SHAPE),
          AnimationPreset.POP_IN,
          1500L,
          1000L,
          1280,
          720,
        ),
        loopMode = LoopMode.LOOP,
      ),
    )
    val audio = AudioTrackClip(
      name = "Theme",
      assetFileName = "audio_1.mp3",
      durationMs = 5000L,
      timelineStartMs = 500L,
      trimStartMs = 200L,
      trimEndMs = 4000L,
      volume = 0.85f,
      waveformPeaks = listOf(0.2f, 0.8f, 0.5f),
    )
    val project = SceneProject(name = "Test Project", objects = listOf(obj), audioClips = listOf(audio))
    val json = adapter.toJson(project)
    val restored = adapter.fromJson(json)!!
    assertEquals(project.name, restored.name)
    assertEquals(1500L, restored.objects.first().startTimeMs)
    assertEquals(4500L, restored.objects.first().endTimeMs)
    assertTrue(restored.objects.first().effects.bevel.enabled)
    assertTrue(restored.objects.first().effects.glow.enabled)
    assertTrue(restored.objects.first().effects.reflection.enabled)
    assertEquals(3, restored.objects.first().effects.gradient.colors.size)
    assertEquals(OutlineDashStyle.DASHED, restored.objects.first().effects.outlineDashStyle)
    assertEquals(1, restored.audioClips.size)
    assertEquals("audio_1.mp3", restored.audioClips.first().assetFileName)
    assertEquals(0.85f, restored.audioClips.first().volume, 0.01f)

    // Custom Stickers JSON roundtrip
    val stickers = listOf(CustomSticker(name = "Logo Badge", fileName = "sticker_1.png", width = 512, height = 512))
    val stickersJson = MotionCraftSerializer.customStickersToJson(stickers)
    val restoredStickers = MotionCraftSerializer.customStickersFromJson(stickersJson)
    assertEquals(1, restoredStickers.size)
    assertEquals("Logo Badge", restoredStickers.first().name)
    assertEquals("sticker_1.png", restoredStickers.first().fileName)
  }
}
