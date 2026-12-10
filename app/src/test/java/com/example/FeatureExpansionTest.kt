package com.example

import com.example.data.McnArchiveCodec
import com.example.engine.AnimationEvaluator
import com.example.engine.GifEncoder
import com.example.engine.GifStructuralValidator
import com.example.engine.MotionRecorderProcessor
import com.example.engine.MotionSample
import com.example.engine.Mp4CompatibilitySpec
import com.example.i18n.AppLanguage
import com.example.i18n.LocaleResolver
import com.example.i18n.StringsProvider
import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.AspectPreset
import com.example.model.BackgroundType
import com.example.model.EasingType
import com.example.model.GradientDirection
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.OutlineDashStyle
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import com.example.viewmodel.InspectorTab
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FeatureExpansionTest {

  @Test
  fun motionRecorder_recordsAllPropertiesIncludingColorsAndDimensions() {
    val samples = listOf(
      MotionSample(
        timeMs = 0L,
        x = 200f,
        y = 150f,
        width = 180f,
        height = 120f,
        rotation = 0f,
        scaleX = 1f,
        scaleY = 1f,
        opacity = 1f,
        fillColor = 0xFF38BDF8.toInt(),
        strokeColor = 0xFFFFFFFF.toInt(),
      ),
      MotionSample(
        timeMs = 400L,
        x = 420f,
        y = 260f,
        width = 240f,
        height = 170f,
        rotation = 45f,
        scaleX = 1.4f,
        scaleY = 1.25f,
        opacity = 0.7f,
        fillColor = 0xFFF43F5E.toInt(),
        strokeColor = 0xFF22C55E.toInt(),
      ),
      MotionSample(
        timeMs = 900L,
        x = 640f,
        y = 360f,
        width = 300f,
        height = 220f,
        rotation = 90f,
        scaleX = 1.8f,
        scaleY = 1.6f,
        opacity = 0.4f,
        fillColor = 0xFFFBBF24.toInt(),
        strokeColor = 0xFF6366F1.toInt(),
      ),
    )

    val kfs = MotionRecorderProcessor.processSamplesToKeyframes(samples, canvasDiagonal = 1468f)
    val props = kfs.map { it.property }.toSet()

    assertTrue(KeyframeProperty.X in props)
    assertTrue(KeyframeProperty.Y in props)
    assertTrue(KeyframeProperty.WIDTH in props)
    assertTrue(KeyframeProperty.HEIGHT in props)
    assertTrue(KeyframeProperty.ROTATION in props)
    assertTrue(KeyframeProperty.SCALE_X in props)
    assertTrue(KeyframeProperty.SCALE_Y in props)
    assertTrue(KeyframeProperty.OPACITY in props)
    assertTrue(KeyframeProperty.FILL_COLOR in props)
    assertTrue(KeyframeProperty.STROKE_COLOR in props)
    assertTrue(kfs.all { it.isRecorded })
  }

  @Test
  fun expandedAnimationPresets_respectIntensityAndTargetColor() {
    val obj = SceneObject(
      name = "Hero Shape",
      type = ObjectType.SHAPE,
      x = 640f,
      y = 360f,
      fillColor = 0xFF38BDF8.toInt(),
    )
    assertEquals(26, AnimationPreset.entries.size)

    val targetGold = 0xFFFACC15.toInt()
    val colorKfs = MotionRecorderProcessor.generatePresetKeyframes(
      obj = obj,
      preset = AnimationPreset.COLOR_TRANSITION,
      startTimeMs = 100L,
      durationMs = 800L,
      canvasWidth = 1280,
      canvasHeight = 720,
      intensity = 1.5f,
      secondaryColor = targetGold,
    )
    val endColorEval = AnimationEvaluator.evaluateLocal(
      obj.copy(track = AnimationTrack(keyframes = colorKfs)),
      900L,
    )
    assertEquals(targetGold, endColorEval.fillColor)

    val lowSpin = MotionRecorderProcessor.generatePresetKeyframes(
      obj = obj,
      preset = AnimationPreset.ROTATE_CW,
      startTimeMs = 0L,
      durationMs = 1000L,
      canvasWidth = 1280,
      canvasHeight = 720,
      intensity = 0.5f,
    )
    val highSpin = MotionRecorderProcessor.generatePresetKeyframes(
      obj = obj,
      preset = AnimationPreset.ROTATE_CW,
      startTimeMs = 0L,
      durationMs = 1000L,
      canvasWidth = 1280,
      canvasHeight = 720,
      intensity = 2.0f,
    )
    assertEquals(180f, lowSpin.last().value, 0.1f)
    assertEquals(720f, highSpin.last().value, 0.1f)
  }

  @Test
  fun evaluator_allowsNonLockingDirectEditsOnAnimatedObjects() {
    val animated = SceneObject(
      name = "AnimatedCard",
      type = ObjectType.SHAPE,
      x = 100f,
      y = 200f,
      rotation = 0f,
      scaleX = 1f,
      scaleY = 1f,
      fillColor = 0xFF38BDF8.toInt(),
      track = AnimationTrack(
        keyframes = listOf(
          Keyframe(timeMs = 0L, property = KeyframeProperty.X, value = 100f, easing = EasingType.LINEAR),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.X, value = 500f, easing = EasingType.LINEAR),
          Keyframe(timeMs = 0L, property = KeyframeProperty.ROTATION, value = 0f, easing = EasingType.LINEAR),
          Keyframe(timeMs = 1000L, property = KeyframeProperty.ROTATION, value = 90f, easing = EasingType.LINEAR),
        )
      ),
    )

    val beforeAt500 = AnimationEvaluator.evaluateLocal(animated, 500L)
    assertEquals(300f, beforeAt500.x, 0.5f)
    assertEquals(45f, beforeAt500.rotation, 0.5f)

    // Simulate dragging object +150px right and rotating +30deg at t=500ms without auto-keyframe
    val edited = animated.copy(
      x = beforeAt500.x + 150f,
      y = beforeAt500.y + 40f,
      rotation = beforeAt500.rotation + 30f,
    )
    val updated = AnimationEvaluator.applyDirectEdits(
      obj = animated,
      beforeEval = beforeAt500,
      editedObj = edited,
      timeMs = 500L,
      autoKeyframe = false,
    )

    val evalAt500 = AnimationEvaluator.evaluateLocal(updated, 500L)
    assertEquals(450f, evalAt500.x, 0.5f)
    assertEquals(240f, evalAt500.y, 0.5f)
    assertEquals(75f, evalAt500.rotation, 0.5f)
    // Motion path shifted proportionally rather than snapping back or locking
    val evalAt1000 = AnimationEvaluator.evaluateLocal(updated, 1000L)
    assertEquals(650f, evalAt1000.x, 0.5f)
    assertEquals(120f, evalAt1000.rotation, 0.5f)
  }

  @Test
  fun localization_resolvesAll13LanguagesAndRtlWithCompleteDictionaries() {
    assertEquals(AppLanguage.FA, LocaleResolver.matchSystemLocales(listOf("fa-IR")))
    assertEquals(AppLanguage.AR, LocaleResolver.matchSystemLocales(listOf("ar_EG")))
    assertEquals(AppLanguage.ES, LocaleResolver.matchSystemLocales(listOf("es-MX")))
    assertEquals(AppLanguage.ZH, LocaleResolver.matchSystemLocales(listOf("zh-Hans-CN")))
    assertEquals(AppLanguage.EN, LocaleResolver.matchSystemLocales(listOf("tlh-Unknown")))
    assertEquals(AppLanguage.DE, LocaleResolver.resolveLanguage("de", listOf("fa-IR")))
    assertEquals(AppLanguage.FA, LocaleResolver.resolveLanguage("auto", listOf("fa-IR")))

    assertTrue(AppLanguage.FA.isRtl)
    assertTrue(AppLanguage.AR.isRtl)
    assertFalse(AppLanguage.EN.isRtl)
    assertFalse(AppLanguage.JA.isRtl)

    AppLanguage.concreteLanguages.forEach { lang ->
      val s = StringsProvider.forLanguage(lang)
      assertEquals(lang.code, s.languageCode)
      assertEquals("Tutorial step count mismatch for ${lang.code}", 10, s.tutorialSteps.size)
      s.tutorialSteps.forEach { step ->
        assertTrue(step.title.isNotBlank())
        assertTrue(step.description.isNotBlank())
      }
      assertEquals(InspectorTab.entries.size, s.inspectorTabLabels.size)
      assertEquals(AspectPreset.entries.size, s.aspectLabels.size)
      assertEquals(BackgroundType.entries.size, s.backgroundTypeLabels.size)
      assertEquals(GradientDirection.entries.size, s.gradientDirLabels.size)
      assertEquals(OutlineDashStyle.entries.size, s.dashStyleLabels.size)
      assertEquals(KeyframeProperty.entries.size, s.keyframePropLabels.size)
      assertEquals(EasingType.entries.size, s.easingLabels.size)
      assertEquals(LoopMode.entries.size, s.loopModeLabels.size)
      assertEquals(AnimationPreset.entries.size, s.presetLabels.size)
      assertEquals(ShapeKind.entries.size, s.shapeLabels.size)
      assertEquals(StickerKind.entries.size, s.stickerLabels.size)
      assertEquals(TextAlignOption.entries.size, s.textAlignLabels.size)
    }
  }

  @Test
  fun mcnArchive_plainAndEncryptedRoundtripAndValidation() {
    val project = SceneProject(
      name = "Native Project Test",
      canvasWidth = 1280,
      canvasHeight = 720,
      objects = listOf(
        SceneObject(name = "Star", type = ObjectType.SHAPE, shapeKind = ShapeKind.STAR),
      ),
    )
    val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
    val fakeAudio = byteArrayOf(0x49, 0x44, 0x33, 5, 6, 7, 8)
    val fakeThumb = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 10)

    // 1. Plain unencrypted roundtrip (and path-traversal entry sanitization)
    val plainBytes = McnArchiveCodec.encode(
      project = project,
      assets = mapOf("photo.png" to fakePng, "../bad.txt" to fakePng),
      audioFiles = mapOf("theme.mp3" to fakeAudio),
      customStickers = mapOf("logo.webp" to fakePng),
      thumbnailBytes = fakeThumb,
      password = null,
    )
    val hdrPlain = McnArchiveCodec.inspectHeader(plainBytes)
    assertTrue(hdrPlain is McnArchiveCodec.McnHeaderInspection.Valid)
    assertFalse((hdrPlain as McnArchiveCodec.McnHeaderInspection.Valid).isEncrypted)

    val decodedPlain = McnArchiveCodec.decode(plainBytes)
    assertTrue(decodedPlain is McnArchiveCodec.McnDecodeResult.Success)
    val payload = (decodedPlain as McnArchiveCodec.McnDecodeResult.Success).payload
    assertEquals("Native Project Test", payload.project.name)
    assertArrayEquals(fakePng, payload.assets["photo.png"])
    assertArrayEquals(fakeAudio, payload.audioFiles["theme.mp3"])
    assertArrayEquals(fakePng, payload.customStickers["logo.webp"])
    assertArrayEquals(fakeThumb, payload.thumbnailBytes)

    // 2. Password-encrypted AES-GCM roundtrip
    val encBytes = McnArchiveCodec.encode(
      project = project,
      assets = mapOf("photo.png" to fakePng),
      password = "TabletSecret!2026",
    )
    val hdrEnc = McnArchiveCodec.inspectHeader(encBytes)
    assertTrue(hdrEnc is McnArchiveCodec.McnHeaderInspection.Valid && hdrEnc.isEncrypted)

    assertTrue(McnArchiveCodec.decode(encBytes, null) is McnArchiveCodec.McnDecodeResult.PasswordRequired)
    assertTrue(McnArchiveCodec.decode(encBytes, "wrong_pass") is McnArchiveCodec.McnDecodeResult.WrongPassword)

    val decEnc = McnArchiveCodec.decode(encBytes, "TabletSecret!2026")
    assertTrue(decEnc is McnArchiveCodec.McnDecodeResult.Success)
    assertTrue((decEnc as McnArchiveCodec.McnDecodeResult.Success).payload.wasEncrypted)
    assertEquals("Native Project Test", decEnc.payload.project.name)

    // 3. Checksum tamper detection + unsupported future version detection
    val tampered = plainBytes.copyOf()
    tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
    assertTrue(McnArchiveCodec.decode(tampered) is McnArchiveCodec.McnDecodeResult.Corrupted)

    val futureVer = plainBytes.copyOf()
    futureVer[4] = 0
    futureVer[5] = 99
    assertTrue(McnArchiveCodec.inspectHeader(futureVer) is McnArchiveCodec.McnHeaderInspection.UnsupportedVersion)
    assertTrue(McnArchiveCodec.decode(futureVer) is McnArchiveCodec.McnDecodeResult.UnsupportedVersion)
  }

  @Test
  fun gifEncoderAndStructuralValidator_verifyOpaqueAndTransparentMultiFrameGifs() {
    val w = 32
    val h = 24
    val baos = ByteArrayOutputStream()
    val encoder = GifEncoder(
      output = baos,
      width = w,
      height = h,
      loopCount = 0,
      maxColors = 64,
      transparentBackground = true,
      dither = true,
    )
    val frameA = IntArray(w * h) { idx ->
      if (idx % 3 == 0) 0x00000000 else 0xFFFF3B5C.toInt()
    }
    val frameB = IntArray(w * h) { idx ->
      if (idx % 4 == 0) 0x00000000 else 0xFF38BDF8.toInt()
    }
    val frameC = IntArray(w * h) { 0xFF22C55E.toInt() }

    encoder.addArgbFrame(frameA, 80)
    encoder.addArgbFrame(frameB, 80)
    encoder.addArgbFrame(frameC, 80)
    encoder.finish()

    val gifBytes = baos.toByteArray()
    val validation = GifStructuralValidator.validate(
      bytes = gifBytes,
      expectedWidth = w,
      expectedHeight = h,
      expectedMinFrames = 3,
    )
    assertTrue("Expected valid GIF, got: ${validation.error}", validation.valid)
    assertEquals(3, validation.frameCount)
    assertEquals(w, validation.width)
    assertEquals(h, validation.height)
    assertTrue(validation.hasNetscapeLoop)
    assertTrue(validation.hasTrailer)

    // Truncated GIF without trailer fails validation
    val truncated = gifBytes.copyOf(gifBytes.size - 1)
    assertFalse(GifStructuralValidator.validate(truncated).valid)
  }

  @Test
  fun mp4CompatibilitySpec_capsToTabletSafeParamsAndValidatesIsoBmffBoxes() {
    val landscapeSafe = Mp4CompatibilitySpec.computeEffectiveParams(
      width = 1920,
      height = 1080,
      fps = 60,
      bitrateBps = 8_000_000,
      compatibilityMode = true,
    )
    assertEquals(1280, landscapeSafe.width)
    assertEquals(720, landscapeSafe.height)
    assertEquals(30, landscapeSafe.fps)
    assertTrue(landscapeSafe.preferBaselineProfile)
    assertTrue(landscapeSafe.bitrateBps <= 3_200_000)

    val portraitSafe = Mp4CompatibilitySpec.computeEffectiveParams(
      width = 1080,
      height = 1920,
      fps = 60,
      bitrateBps = 6_000_000,
      compatibilityMode = true,
    )
    assertEquals(720, portraitSafe.width)
    assertEquals(1280, portraitSafe.height)
    assertEquals(30, portraitSafe.fps)

    val nativeHigh = Mp4CompatibilitySpec.computeEffectiveParams(
      width = 1919,
      height = 1079,
      fps = 60,
      bitrateBps = 6_000_000,
      compatibilityMode = false,
    )
    assertEquals(0, nativeHigh.width % 2)
    assertEquals(0, nativeHigh.height % 2)
    assertEquals(60, nativeHigh.fps)
    assertFalse(nativeHigh.preferBaselineProfile)

    // Minimal valid ISO-BMFF container: ftyp (20B) + moov (16B) + mdat (32B)
    fun box(type: String, payloadSize: Int): ByteArray {
      val total = 8 + payloadSize
      val buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN)
      buf.putInt(total)
      buf.put(type.toByteArray(Charsets.US_ASCII))
      return buf.array()
    }

    val validMp4 = box("ftyp", 12) + box("moov", 8) + box("mdat", 24)
    assertTrue(Mp4CompatibilitySpec.validateIsoBmffStructure(validMp4).isSuccess)

    val missingMoov = box("ftyp", 12) + box("mdat", 24)
    assertTrue(Mp4CompatibilitySpec.validateIsoBmffStructure(missingMoov).isFailure)
  }
}
