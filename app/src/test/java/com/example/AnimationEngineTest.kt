package com.example

import com.example.engine.AnimationEvaluator
import com.example.engine.MotionRecorderProcessor
import com.example.engine.MotionSample
import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.EasingType
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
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
  fun projectJson_roundtripSerializationPreservesKeyframes() {
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    val adapter = moshi.adapter(SceneProject::class.java)
    val obj = SceneObject(
      name = "Hero",
      type = ObjectType.TEXT,
      text = "MotionCraft",
      track = AnimationTrack(
        keyframes = MotionRecorderProcessor.generatePresetKeyframes(
          SceneObject(name = "Hero", type = ObjectType.TEXT),
          AnimationPreset.POP_IN,
          0L,
          1000L,
          1280,
          720,
        ),
        loopMode = LoopMode.LOOP,
      ),
    )
    val project = SceneProject(name = "Test Project", objects = listOf(obj))
    val json = adapter.toJson(project)
    val restored = adapter.fromJson(json)
    assertEquals(project.name, restored?.name)
    assertEquals(1, restored?.objects?.size)
    assertEquals(obj.track.keyframes.size, restored?.objects?.first()?.track?.keyframes?.size)
  }
}
