package com.example.model

import com.example.i18n.PresetCategory
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AspectPreset(
  val label: String,
  val defaultWidth: Int,
  val defaultHeight: Int,
) {
  LANDSCAPE_16_9("16:9 Landscape", 1280, 720),
  PORTRAIT_9_16("9:16 Portrait", 720, 1280),
  SQUARE_1_1("1:1 Square", 1080, 1080),
  CLASSIC_4_3("4:3 Classic", 1200, 900),
  CUSTOM("Custom", 1280, 720),
}

enum class BackgroundType {
  SOLID,
  GRADIENT,
  IMAGE,
  TRANSPARENT,
}

enum class GradientDirection(val label: String) {
  TOP_TO_BOTTOM("Vertical"),
  LEFT_TO_RIGHT("Horizontal"),
  DIAGONAL_TL_BR("Diagonal"),
  RADIAL("Radial"),
}

@JsonClass(generateAdapter = true)
data class SceneBackground(
  val type: BackgroundType = BackgroundType.SOLID,
  val solidColor: Int = 0xFF141824.toInt(),
  val gradientStartColor: Int = 0xFF1E1B4B.toInt(),
  val gradientEndColor: Int = 0xFF0F172A.toInt(),
  val gradientDirection: GradientDirection = GradientDirection.DIAGONAL_TL_BR,
  val imageAssetFileName: String? = null,
  val builtInDrawableName: String? = null,
  val imageOpacity: Float = 1f,
)

enum class ObjectType {
  IMAGE,
  GIF,
  TEXT,
  SHAPE,
  STICKER,
  GROUP,
}

enum class ShapeKind(val label: String) {
  RECTANGLE("Rectangle"),
  ROUNDED_RECT("Rounded"),
  CIRCLE("Circle"),
  ELLIPSE("Ellipse"),
  TRIANGLE("Triangle"),
  LINE("Line"),
  ARROW("Arrow"),
  DOUBLE_ARROW("2-Way Arrow"),
  PENTAGON("Pentagon"),
  HEXAGON("Hexagon"),
  STAR("Star"),
  DIAMOND("Diamond"),
  SPEECH_BUBBLE("Speech"),
  HEART("Heart"),
  CROSS("Cross"),
  CUSTOM_PATH("Custom Path"),
}

enum class StickerKind(val label: String) {
  ROCKET("Rocket"),
  SPARKLE("Sparkle"),
  CROWN("Crown"),
  TROPHY("Trophy"),
  LIGHTNING("Lightning"),
  SUN("Sun"),
  CLOUD("Cloud"),
  FIRE("Flame"),
  MUSIC_NOTE("Music"),
  CAMERA("Camera"),
  PLAY_BADGE("Play"),
  POINTER("Pointer"),
  CHECK_BADGE("Verified"),
  RIBBON("Award"),
  PLANET("Planet"),
  BUTTERFLY("Butterfly"),
  LEAF("Leaf"),
  GEAR("Gear"),
  TARGET("Target"),
  FLAG("Flag"),
  MEGAPHONE("Announce"),
  BELL("Bell"),
  CHAT_HEART("Love"),
  EXPLOSION("Burst"),
}

enum class TextAlignOption(val label: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
}

enum class OutlineDashStyle(val label: String) {
  SOLID("Solid"),
  DASHED("Dashed"),
  DOTTED("Dotted"),
}

@JsonClass(generateAdapter = true)
data class GradientFillConfig(
  val enabled: Boolean = false,
  val colors: List<Int> = listOf(0xFF38BDF8.toInt(), 0xFF6366F1.toInt()),
  val stops: List<Float> = listOf(0f, 1f),
  val angleDeg: Float = 45f,
  val isRadial: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class BevelEffect(
  val enabled: Boolean = false,
  val depth: Float = 8f,
  val lightAngleDeg: Float = 315f,
  val highlightIntensity: Float = 0.65f,
  val shadowIntensity: Float = 0.55f,
)

@JsonClass(generateAdapter = true)
data class GlowEffect(
  val enabled: Boolean = false,
  val color: Int = 0xFF38BDF8.toInt(),
  val intensity: Float = 0.85f,
  val blurRadius: Float = 24f,
  val alpha: Float = 0.75f,
)

@JsonClass(generateAdapter = true)
data class ShadowEffect(
  val enabled: Boolean = false,
  val color: Int = 0xFF000000.toInt(),
  val blurRadius: Float = 16f,
  val offsetX: Float = 8f,
  val offsetY: Float = 10f,
  val alpha: Float = 0.55f,
)

@JsonClass(generateAdapter = true)
data class ReflectionEffect(
  val enabled: Boolean = false,
  val alpha: Float = 0.38f,
  val gapPx: Float = 6f,
  val heightRatio: Float = 0.55f,
)

@JsonClass(generateAdapter = true)
data class ShapeEffects(
  val gradient: GradientFillConfig = GradientFillConfig(),
  val bevel: BevelEffect = BevelEffect(),
  val glow: GlowEffect = GlowEffect(),
  val shadow: ShadowEffect = ShadowEffect(),
  val reflection: ReflectionEffect = ReflectionEffect(),
  val outlineDashStyle: OutlineDashStyle = OutlineDashStyle.SOLID,
)

@JsonClass(generateAdapter = true)
data class NormalizedPoint(
  val x: Float,
  val y: Float,
)

enum class KeyframeProperty(val label: String, val isColor: Boolean = false) {
  X("Position X"),
  Y("Position Y"),
  WIDTH("Width"),
  HEIGHT("Height"),
  ROTATION("Rotation"),
  SCALE_X("Scale X"),
  SCALE_Y("Scale Y"),
  OPACITY("Opacity"),
  FILL_COLOR("Fill Color", isColor = true),
  STROKE_COLOR("Stroke Color", isColor = true),
}

enum class EasingType(val label: String) {
  LINEAR("Linear"),
  EASE_IN("Ease In"),
  EASE_OUT("Ease Out"),
  EASE_IN_OUT("Ease In Out"),
  SMOOTH("Smooth"),
  BOUNCE("Bounce"),
  ELASTIC("Elastic"),
}

enum class LoopMode(val label: String) {
  NONE("Once"),
  LOOP("Loop"),
  PING_PONG("Ping-Pong"),
}

enum class AnimationPreset(val label: String, val category: PresetCategory) {
  // Position animations
  MOVE_LEFT("Move Left", PresetCategory.POSITION),
  MOVE_RIGHT("Move Right", PresetCategory.POSITION),
  MOVE_UP("Move Up", PresetCategory.POSITION),
  MOVE_DOWN("Move Down", PresetCategory.POSITION),
  MOVE_IN("Move In", PresetCategory.POSITION),
  MOVE_OUT("Move Out", PresetCategory.POSITION),
  BOUNCE("Bounce", PresetCategory.POSITION),
  SHAKE("Shake", PresetCategory.POSITION),
  FLOATING("Floating", PresetCategory.POSITION),
  // Rotation animations
  ROTATE_CW("Rotate CW", PresetCategory.ROTATION),
  ROTATE_CCW("Rotate CCW", PresetCategory.ROTATION),
  CONTINUOUS_SPIN("Continuous Spin", PresetCategory.ROTATION),
  SWING("Swing", PresetCategory.ROTATION),
  // Scale animations
  GROW("Grow", PresetCategory.SCALE),
  SHRINK("Shrink", PresetCategory.SCALE),
  PULSE("Pulse", PresetCategory.SCALE),
  POP_IN("Pop In", PresetCategory.SCALE),
  POP_OUT("Pop Out", PresetCategory.SCALE),
  ZOOM_IN("Zoom In", PresetCategory.SCALE),
  ZOOM_OUT("Zoom Out", PresetCategory.SCALE),
  // Color animations
  COLOR_TRANSITION("Color Transition", PresetCategory.COLOR),
  FADE_BETWEEN_COLORS("Fade Colors", PresetCategory.COLOR),
  COLOR_CYCLING("Color Cycling", PresetCategory.COLOR),
  FLASH_HIGHLIGHT("Flash Highlight", PresetCategory.COLOR),
  FADE_IN("Fade In", PresetCategory.COLOR),
  FADE_OUT("Fade Out", PresetCategory.COLOR),
}

@JsonClass(generateAdapter = true)
data class Keyframe(
  val id: String = UUID.randomUUID().toString(),
  val timeMs: Long,
  val property: KeyframeProperty,
  val value: Float = 0f,
  val colorValue: Int? = null,
  val easing: EasingType = EasingType.EASE_IN_OUT,
  val isRecorded: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class AnimationTrack(
  val keyframes: List<Keyframe> = emptyList(),
  val loopMode: LoopMode = LoopMode.NONE,
  val loopCount: Int = 0, // 0 = infinite within project duration
  val speedMultiplier: Float = 1f,
  val hasRecordedMotion: Boolean = false,
  val recordedStartMs: Long = 0L,
  val recordedEndMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class RelativeKeyframe(
  val offsetMs: Long,
  val property: KeyframeProperty,
  val deltaValue: Float = 0f,
  val factorValue: Float = 1f,
  val colorValue: Int? = null,
  val easing: EasingType = EasingType.SMOOTH,
  val isRecorded: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class CustomMotionPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
  val durationMs: Long,
  val relativeKeyframes: List<RelativeKeyframe> = emptyList(),
  val previewPath: List<NormalizedPoint> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CustomSticker(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val fileName: String,
  val width: Int,
  val height: Int,
  val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class AudioTrackClip(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val assetFileName: String,
  val durationMs: Long,
  val timelineStartMs: Long = 0L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = durationMs,
  val volume: Float = 1f,
  val muted: Boolean = false,
  val waveformPeaks: List<Float> = emptyList(),
) {
  val activeDurationMs: Long
    get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

  val timelineEndMs: Long
    get() = timelineStartMs + activeDurationMs
}

@JsonClass(generateAdapter = true)
data class SceneObject(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val type: ObjectType,
  // Center coordinates in Scene Canvas pixel space
  val x: Float = 640f,
  val y: Float = 360f,
  val width: Float = 240f,
  val height: Float = 240f,
  val rotation: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val opacity: Float = 1f,
  val zIndex: Int = 0,
  val visible: Boolean = true,
  val locked: Boolean = false,
  val parentGroupId: String? = null,
  val flipH: Boolean = false,
  val flipV: Boolean = false,
  // Timeline Visibility Window
  val startTimeMs: Long = 0L,
  val endTimeMs: Long? = null, // null = visible until project duration
  // Image / GIF normalized crop (0f..1f)
  val cropLeft: Float = 0f,
  val cropTop: Float = 0f,
  val cropRight: Float = 1f,
  val cropBottom: Float = 1f,
  // Media asset references
  val assetFileName: String? = null,
  val builtInDrawableName: String? = null,
  // Shape styling
  val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
  val fillColor: Int = 0xFF38BDF8.toInt(),
  val strokeColor: Int = 0xFFFFFFFF.toInt(),
  val strokeWidth: Float = 0f,
  val cornerRadius: Float = 24f,
  val starPoints: Int = 5,
  val customPoints: List<NormalizedPoint> = emptyList(),
  val customPathClosed: Boolean = true,
  // Advanced Shape Effects
  val effects: ShapeEffects = ShapeEffects(),
  // Sticker (built-in vector OR imported custom PNG/WebP)
  val stickerKind: StickerKind = StickerKind.ROCKET,
  val customStickerFileName: String? = null,
  // Text styling
  val text: String = "MotionCraft",
  val fontId: String = "space_grotesk",
  val fontSize: Float = 64f,
  val isBold: Boolean = true,
  val isItalic: Boolean = false,
  val textColor: Int = 0xFFFFFFFF.toInt(),
  val textAlign: TextAlignOption = TextAlignOption.CENTER,
  val letterSpacing: Float = 0f,
  val lineHeightMultiplier: Float = 1.15f,
  val textOutlineWidth: Float = 0f,
  val textOutlineColor: Int = 0xFF0F172A.toInt(),
  val shadowRadius: Float = 0f,
  val shadowOffsetX: Float = 4f,
  val shadowOffsetY: Float = 4f,
  val shadowColor: Int = 0x80000000.toInt(),
  val textBgColor: Int = 0x00000000,
  val textBgPadding: Float = 18f,
  val textBgCornerRadius: Float = 16f,
  // Animation track
  val track: AnimationTrack = AnimationTrack(),
  // Applied custom preset metadata for post-apply timing tweaks
  val appliedCustomPresetId: String? = null,
  val appliedPresetStartMs: Long = 0L,
  val appliedPresetDurationMs: Long? = null,
) {
  fun effectiveEndTimeMs(projectDurationMs: Long): Long {
    val end = endTimeMs ?: projectDurationMs
    return end.coerceIn(startTimeMs, projectDurationMs)
  }

  fun isWithinTimeRange(timeMs: Long, projectDurationMs: Long): Boolean {
    val end = endTimeMs ?: projectDurationMs
    return timeMs in startTimeMs..end
  }
}

@JsonClass(generateAdapter = true)
data class SceneProject(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Untitled Animation",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
  val canvasWidth: Int = 1280,
  val canvasHeight: Int = 720,
  val aspectPreset: AspectPreset = AspectPreset.LANDSCAPE_16_9,
  val durationMs: Long = 8000L,
  val fps: Int = 30,
  val background: SceneBackground = SceneBackground(),
  val objects: List<SceneObject> = emptyList(),
  val audioClips: List<AudioTrackClip> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProjectSummary(
  val id: String,
  val name: String,
  val updatedAt: Long,
  val canvasWidth: Int,
  val canvasHeight: Int,
  val durationMs: Long,
  val objectCount: Int,
  val thumbnailFileName: String? = null,
)
