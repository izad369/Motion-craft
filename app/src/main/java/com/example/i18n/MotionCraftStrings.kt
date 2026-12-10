package com.example.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AnimationPreset
import com.example.model.AspectPreset
import com.example.model.BackgroundType
import com.example.model.EasingType
import com.example.model.GradientDirection
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.OutlineDashStyle
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import com.example.viewmodel.InspectorTab
import java.util.Locale

enum class AppLanguage(
  val code: String,
  val nativeName: String,
  val englishName: String,
  val isRtl: Boolean,
) {
  AUTO("auto", "Auto (System)", "System Default", false),
  EN("en", "English", "English", false),
  FA("fa", "فارسی", "Persian", true),
  AR("ar", "العربية", "Arabic", true),
  ES("es", "Español", "Spanish", false),
  FR("fr", "Français", "French", false),
  DE("de", "Deutsch", "German", false),
  ZH("zh", "简体中文", "Chinese (Simplified)", false),
  JA("ja", "日本語", "Japanese", false),
  KO("ko", "한국어", "Korean", false),
  PT("pt", "Português", "Portuguese", false),
  RU("ru", "Русский", "Russian", false),
  TR("tr", "Türkçe", "Turkish", false),
  HI("hi", "हिन्दी", "Hindi", false);

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO

    val selectableLanguages: List<AppLanguage> = entries
    val concreteLanguages: List<AppLanguage> = entries.filter { it != AUTO }
  }
}

object LocaleResolver {
  fun resolveLanguage(savedPrefCode: String?, systemLanguageTags: List<String>): AppLanguage {
    val pref = AppLanguage.fromCode(savedPrefCode)
    if (pref != AppLanguage.AUTO) return pref
    return matchSystemLocales(systemLanguageTags)
  }

  fun matchSystemLocales(systemLanguageTags: List<String>): AppLanguage {
    for (rawTag in systemLanguageTags) {
      val clean = rawTag.lowercase(Locale.ROOT).replace('_', '-')
      val primary = clean.substringBefore('-')
      val match = AppLanguage.concreteLanguages.firstOrNull { lang ->
        lang.code.equals(primary, ignoreCase = true)
      }
      if (match != null) return match
    }
    return AppLanguage.EN
  }

  fun getSystemLocaleTags(context: Context? = null): List<String> {
    val cfg: Configuration? = context?.resources?.configuration
    val out = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      val sysList = LocaleList.getDefault()
      for (i in 0 until sysList.size()) {
        out.add(sysList[i].toLanguageTag())
      }
      cfg?.locales?.let {
        for (i in 0 until it.size()) {
          out.add(it[i].toLanguageTag())
        }
      }
    } else {
      @Suppress("DEPRECATION")
      cfg?.locale?.let { out.add(it.toLanguageTag()) }
    }
    out.add(Locale.getDefault().toLanguageTag())
    return out.distinct()
  }
}

enum class PresetCategory(val id: String) {
  ALL("all"),
  POSITION("position"),
  ROTATION("rotation"),
  SCALE("scale"),
  COLOR("color"),
}

data class TutorialStepCopy(
  val title: String,
  val description: String,
)

/**
 * Zero-arg class (avoiding JVM's 255-parameter method signature limit on data class constructors)
 * initialized with complete English defaults and overridden cleanly per language via [appStrings].
 */
class AppStrings {
  var appName: String = "MotionCraft"
  var languageCode: String = "en"

  // Common actions
  var save: String = "Save"
  var cancel: String = "Cancel"
  var close: String = "Close"
  var done: String = "Done"
  var apply: String = "Apply"
  var setLabel: String = "Set"
  var reset: String = "Reset"
  var rename: String = "Rename"
  var duplicate: String = "Duplicate"
  var delete: String = "Delete"
  var clear: String = "Clear"
  var change: String = "Change"
  var custom: String = "Custom"
  var undo: String = "Undo"
  var redo: String = "Redo"

  // Top Bar & File Menu
  var projectsHubMenu: String = "Projects Hub (New / Open / Recent)"
  var saveProject: String = "Save Project"
  var saveAsCopy: String = "Save As Copy..."
  var renameProject: String = "Rename Project..."
  var duplicateProject: String = "Duplicate Project"
  var exportMcnMenu: String = "Export Project (.mcn)..."
  var importMcnMenu: String = "Import Project (.mcn)..."
  var languageSettingsMenu: String = "Language & Settings"
  var replayTutorialMenu: String = "Interactive Tutorial"
  var imageBtn: String = "Image"
  var gifBtn: String = "GIF"
  var textBtn: String = "Text"
  var shapeBtn: String = "Shape"
  var stickerBtn: String = "Sticker"
  var audioBtn: String = "Audio"
  var drawBtn: String = "Draw"
  var alignBtn: String = "Align"
  var alignLeft: String = "Align Left"
  var centerHorizontally: String = "Center Horizontally"
  var alignRight: String = "Align Right"
  var alignTop: String = "Align Top"
  var centerVertically: String = "Center Vertically"
  var alignBottom: String = "Align Bottom"
  var distributeH: String = "Distribute Horizontally (3+)"
  var distributeV: String = "Distribute Vertically (3+)"
  var showGrid: String = "Show Grid"
  var snapToGrid: String = "Snap to Grid"
  var smartGuides: String = "Smart Alignment Guides"
  var panCanvasDesc: String = "Pan Canvas"
  var multiSelectDesc: String = "Multi-Select"
  var toggleGridDesc: String = "Toggle Grid"
  var zoomOutDesc: String = "Zoom Out"
  var zoomInDesc: String = "Zoom In"
  var recordBtn: String = "RECORD"
  var stopBtn: String = "STOP"
  var playBtn: String = "Play"
  var pauseBtn: String = "Pause"
  var exportBtn: String = "Export"
  var exportMp4Menu: String = "Export MP4 Video"
  var exportGifMenu: String = "Export Animated GIF"
  var toggleLayersDesc: String = "Toggle Layers"
  var toggleInspectorDesc: String = "Toggle Inspector"
  var toggleTimelineDesc: String = "Toggle Timeline"
  var switchThemeDesc: String = "Switch Theme"

  // Layers Panel
  var layersTitle: String = "Layers"
  var multiShort: String = "Multi"
  var groupShort: String = "Group"
  var ungroupShort: String = "Ungroup"
  var noLayersTitle: String = "No Layers Yet"
  var noLayersSubtitle: String = "Add an Image, GIF, Text, Shape, or Sticker from the top bar."
  var addTextLayer: String = "Add Text Layer"
  var addShapeLayer: String = "Add Shape Layer"
  var addStickerLayer: String = "Add Sticker Layer"
  var recordedBadge: String = "Recorded"
  var kfShort: String = "KF"
  var bringForward: String = "Bring Forward"
  var sendBackward: String = "Send Backward"
  var bringToFront: String = "Bring to Front"
  var sendToBack: String = "Send to Back"
  var renameLayerTitle: String = "Rename Layer"
  var layerNameLabel: String = "Layer Name"

  // Inspector Tabs
  var tabProperties: String = "Properties"
  var tabAnimate: String = "Animate"
  var tabScene: String = "Scene"
  var selectObjectHint: String = "Select an object on the canvas or in Layers to edit its properties."
  var selectAnimateHint: String = "Select an object to edit keyframes, presets, and motion settings."

  // Properties Editor
  var transformHeader: String = "Transform"
  var positionX: String = "Position X"
  var positionY: String = "Position Y"
  var widthLabel: String = "Width"
  var heightLabel: String = "Height"
  var rotationLabel: String = "Rotation"
  var scaleLabel: String = "Scale"
  var opacityLabel: String = "Opacity"
  var flipH: String = "Flip H"
  var flipV: String = "Flip V"
  var timelineVisibilityHeader: String = "Timeline Visibility"
  var appearAtStart: String = "Appear At (Start)"
  var visibleUntilEnd: String = "Visible Until Project End"
  var disappearAtEnd: String = "Disappear At (End)"
  var startAtPlayhead: String = "Start @"
  var endAtPlayhead: String = "End @"
  var imageCropHeader: String = "Image & Crop"
  var cropOnCanvas: String = "Crop on Canvas"
  var doneCropping: String = "Done Cropping"
  var cornerRadius: String = "Corner Radius"
  var borderWidth: String = "Border Width"
  var borderColor: String = "Border Color"
  var shapeStyleHeader: String = "Shape Style"
  var fillColor: String = "Fill Color"
  var strokeWidth: String = "Stroke Width"
  var strokeColor: String = "Stroke Color"
  var starPoints: String = "Star Points"
  var stickerStyleHeader: String = "Sticker Style"
  var customStickerHint: String = "Custom Transparent Sticker (PNG / WebP) preserving alpha transparency."
  var chooseStickerLibrary: String = "Choose from Sticker Library"
  var primaryColor: String = "Primary Color"
  var accentColor: String = "Accent Color"
  var textTypographyHeader: String = "Text & Typography"
  var editPopup: String = "Edit Popup"
  var textContentLabel: String = "Text Content"
  var fontFamily: String = "Font Family"
  var fontSize: String = "Font Size"
  var letterSpacing: String = "Letter Spacing"
  var lineHeight: String = "Line Height"
  var textColor: String = "Text Color"
  var outlineWidth: String = "Outline Width"
  var outlineColor: String = "Outline Color"
  var dropShadow: String = "Drop Shadow"
  var textBoxFill: String = "Text Box Fill"
  var groupContainerHeader: String = "Group Container"
  var groupContainerHint: String = "Transforms applied to this group animate all child layers together."

  // Visual Shape Effects
  var visualEffectsHeader: String = "Visual Shape Effects"
  var outlineStyle: String = "Outline Style"
  var multiColorGradient: String = "Multi-Color Gradient"
  var linearLabel: String = "Linear"
  var radialLabel: String = "Radial"
  var twoStops: String = "2 Stops"
  var threeStops: String = "3 Stops"
  var angleLabel: String = "Angle"
  var stopPrefix: String = "Stop"
  var bevelTitle: String = "Bevel (3D Emboss)"
  var depthLabel: String = "Depth"
  var lightDirection: String = "Light Direction"
  var highlightLabel: String = "Highlight"
  var shadowLabel: String = "Shadow"
  var glowTitle: String = "Glow"
  var glowColor: String = "Glow Color"
  var radiusLabel: String = "Radius"
  var intensityLabel: String = "Intensity"
  var transparencyLabel: String = "Transparency"
  var blurRadius: String = "Blur Radius"
  var offsetX: String = "Offset X"
  var offsetY: String = "Offset Y"
  var floorReflection: String = "Floor Reflection"
  var gapLabel: String = "Gap"
  var lengthLabel: String = "Length"

  // Animate Tab & Motion Recorder
  var touchMotionRecording: String = "Touch Motion Recording"
  var recordingInstructions: String = "Press Record, then drag, scale, rotate, or edit properties in real time."
  var recordMotionBtn: String = "Record Motion"
  var replayBtn: String = "Replay"
  var recordAgainBtn: String = "Record Again"
  var resumeBtn: String = "Resume"
  var restartRecBtn: String = "Restart Rec"
  var liveOpacity: String = "Live Opacity"
  var recPausedBanner: String = "REC PAUSED"
  var recordingMotionBanner: String = "RECORDING MOTION"
  var recordingDragHint: String = "• Drag / Pinch / Rotate or edit Properties"
  var trackTimingLoop: String = "Track Timing & Loop"
  var playbackSpeed: String = "Playback Speed"
  var reverseBtn: String = "Reverse"
  var speedUpBtn: String = "Speed Up"
  var slowDownBtn: String = "Slow Down"
  var manualKeyframesHeader: String = "Manual Keyframes"
  var autoKeyframeOnEdit: String = "Auto-Keyframe on Edit"
  var addKeyframeAt: String = "Add Keyframe at"
  var easingCurve: String = "Easing Curve"
  var keyframeSingleProp: String = "Keyframe Single Property"
  var keyframesAtHeader: String = "Keyframes @"
  var tapToCycleEasing: String = "tap to cycle"

  // Custom & Built-in Presets
  var customMotionLibrary: String = "Custom Motion Library"
  var saveMotionAsPreset: String = "Save Motion as Custom Preset"
  var presetDurationSpeed: String = "Preset Duration & Speed"
  var durationLabel: String = "Duration"
  var speedLabel: String = "Speed"
  var customPresetsEmptyHint: String = "Record any object's movement on canvas, then save it here to reuse across objects and projects."
  var previewBtn: String = "Preview"
  var saveCustomPresetTitle: String = "Save Custom Motion Preset"
  var presetNameLabel: String = "Preset Name"
  var savePresetBtn: String = "Save Preset"
  var renamePresetTitle: String = "Rename Preset"
  var builtInPresetsHeader: String = "Built-in Animation Presets"
  var presetDuration: String = "Preset Duration"
  var presetIntensity: String = "Preset Intensity"
  var targetColor: String = "Target Color"
  var catAll: String = "All"
  var catPosition: String = "Position"
  var catRotation: String = "Rotation"
  var catScale: String = "Scale"
  var catColor: String = "Color"

  // Scene & Settings Tab
  var canvasDimensionsHeader: String = "Canvas Dimensions"
  var timelineDurationLabel: String = "Timeline Duration"
  var frameRateFps: String = "Frame Rate (FPS)"
  var sceneBackgroundHeader: String = "Scene Background"
  var backgroundColor: String = "Background Color"
  var gradientStart: String = "Gradient Start"
  var gradientEnd: String = "Gradient End"
  var builtInBackdrops: String = "Built-in Studio Backdrops"
  var importCustomBgImage: String = "Import Custom Background Image"
  var imageOpacity: String = "Image Opacity"
  var transparentBgHint: String = "Transparent canvas exports with alpha channel in Animated GIF."
  var gridAlignmentHeader: String = "Grid & Alignment"
  var appSettingsHeader: String = "Language & Help"
  var appLanguageLabel: String = "App Language"
  var activeLanguageHint: String = "Active language"
  var replayTutorialBtn: String = "Replay Interactive Tutorial"

  // Timeline Panel
  var showTimelineBar: String = "▲ Show Timeline & Transport Controls"
  var objectsLabel: String = "Objects"
  var audioTracksLabel: String = "Audio Tracks"
  var addShort: String = "+ Add"
  var audioDragHint: String = "Drag audio clip to move • Drag edges to trim"
  var volShort: String = "Vol"
  var atPlayhead: String = "At Playhead"
  var inShort: String = "In"
  var outShort: String = "Out"
  var addKeyframeShort: String = "+ Keyframe"
  var addAudioShort: String = "+ Audio"

  // Dialogs
  var projectsHubTitle: String = "Projects Hub"
  var recentProjectsTab: String = "Recent Projects"
  var createNewProjectTab: String = "Create New Project"
  var noSavedProjects: String = "No saved projects yet."
  var projectNameLabel: String = "Project Name"
  var aspectPresetLabel: String = "Aspect Ratio Preset"
  var widthPx: String = "Width (px)"
  var heightPx: String = "Height (px)"
  var secShort: String = "Sec"
  var includeStarterObjects: String = "Include animated starter scene objects"
  var createProjectBtn: String = "Create Project"
  var renameProjectTitle: String = "Rename Project"
  var saveProjectAsTitle: String = "Save Project As"
  var saveCopyBtn: String = "Save Copy"
  var editTextTitle: String = "Edit Text Content"
  var addShapeTitle: String = "Add Shape"
  var stickerLibraryTitle: String = "Sticker & Visual Asset Library"
  var builtInTab: String = "Built-in"
  var myStickersTab: String = "My Stickers"
  var importCustomStickerBtn: String = "Import Transparent PNG / WebP Sticker"
  var noCustomStickersHint: String = "No custom stickers yet. Import transparent PNG or WebP images for your personal library."
  var renameStickerTitle: String = "Rename Sticker"
  var stickerNameLabel: String = "Sticker Name"

  // Draw Path HUD
  var drawPathTapHint: String = "Tap canvas to place vertices"
  var closeShapeBtn: String = "Close Shape"
  var openLineBtn: String = "Open Line"

  // Export Dialogs
  var exportMp4Title: String = "Export MP4 Video"
  var exportGifTitle: String = "Export Animated GIF"
  var resolutionLabel: String = "Resolution"
  var dimensionsLabel: String = "Dimensions"
  var frameRateLabel: String = "Frame Rate"
  var rangeLabel: String = "Range"
  var compatibilityModeLabel: String = "Tablet Compatibility Mode (H.264 Baseline 3.1)"
  var compatibilityModeSub: String = "Caps to 720p @ 30fps for broad Samsung & Android Video Player playback"
  var loopingLabel: String = "Looping"
  var loopInfinite: String = "Infinite"
  var loopOnce: String = "Play Once"
  var loopThree: String = "3 Loops"
  var paletteOptimization: String = "Palette & Size Optimization"
  var ditheringLabel: String = "Floyd-Steinberg Dithering (smoother gradients)"
  var exportMp4Btn: String = "Export MP4"
  var exportGifBtn: String = "Export GIF"
  var cancelExportBtn: String = "Cancel Export"
  var savedToDevice: String = "Saved to Device"
  var locationPrefix: String = "Location"
  var framesPrefix: String = "Frames"
  var sizePrefix: String = "Size"
  var shareOpenFile: String = "Share / Open File"

  // .mcn Native Format Dialogs
  var exportMcnTitle: String = "Export Native Project (.mcn)"
  var exportMcnSubtitle: String = "Packages your full project, assets, audio tracks, and animations into a compressed .mcn archive."
  var protectWithPassword: String = "Encrypt with Password (AES-GCM)"
  var passwordOptionalLabel: String = "Password"
  var confirmPasswordLabel: String = "Confirm Password"
  var passwordMismatchError: String = "Passwords do not match."
  var exportMcnBtn: String = "Save .mcn File"
  var enterMcnPasswordTitle: String = "Encrypted .mcn Project"
  var enterMcnPasswordHint: String = "Enter the project password to decrypt and open this .mcn file."
  var unlockAndImport: String = "Unlock & Open"
  var mcnWrongPasswordError: String = "Incorrect password for this .mcn file."
  var mcnCorruptedError: String = "Invalid or corrupted .mcn project file."
  var mcnUnsupportedVersionError: String = "This .mcn file was saved with a newer unsupported version."
  var mcnExportSuccess: String = "Exported .mcn project successfully."
  var mcnImportSuccess: String = "Imported .mcn project successfully."

  // Onboarding Tutorial
  var tutorialSkip: String = "Skip"
  var tutorialPrevious: String = "Previous"
  var tutorialNext: String = "Next"
  var tutorialFinish: String = "Finish"
  var tutorialStepOf: String = "Step"
  var tutorialSteps: List<TutorialStepCopy> = listOf(
    TutorialStepCopy("Main Canvas", "Tap to select any object, drag to move, pinch or drag corner handles to resize/rotate, even when animations are applied."),
    TutorialStepCopy("Top Toolbar", "Add images, animated GIFs, text, shapes, stickers, custom drawn paths, and audio tracks, or control grid, alignment, and zoom."),
    TutorialStepCopy("Layers Panel", "Manage stacking order, toggle visibility or locks, rename items, and group or ungroup multiple layers together."),
    TutorialStepCopy("Properties Panel", "Fine-tune exact coordinates, size, rotation, color, typography, visual effects (bevel, glow, shadow), and visibility time windows."),
    TutorialStepCopy("Animation Timeline", "Scrub the playhead, adjust when objects appear or disappear, drag keyframes, and mix synchronized audio clips."),
    TutorialStepCopy("Keyframe Controls", "Create keyframes at the playhead, toggle Auto-Keyframe, or choose easing curves like Smooth, Bounce, and Elastic."),
    TutorialStepCopy("Animation Presets", "Apply categorized Position, Rotation, Scale, or Color animation presets and customize duration, intensity, and target color."),
    TutorialStepCopy("Motion Recorder", "Tap Record to capture live finger/stylus gestures and live property edits into smooth editable keyframes."),
    TutorialStepCopy("Project Saving (.mcn)", "Open the Project Menu to save/open projects, export self-contained encrypted .mcn project files, or switch language."),
    TutorialStepCopy("Export MP4 & GIF", "Export high-compatibility H.264 MP4 videos with audio or crisp Animated GIFs directly to your tablet gallery."),
  )

  // Color Picker
  var redShort: String = "R"
  var greenShort: String = "G"
  var blueShort: String = "B"
  var alphaLabel: String = "Alpha"

  // Enum Maps
  var inspectorTabLabels: Map<InspectorTab, String> = mapOf(
    InspectorTab.PROPERTIES to "Properties",
    InspectorTab.ANIMATE to "Animate",
    InspectorTab.SCENE to "Scene",
  )
  var aspectLabels: Map<AspectPreset, String> = mapOf(
    AspectPreset.LANDSCAPE_16_9 to "16:9 Landscape",
    AspectPreset.PORTRAIT_9_16 to "9:16 Portrait",
    AspectPreset.SQUARE_1_1 to "1:1 Square",
    AspectPreset.CLASSIC_4_3 to "4:3 Classic",
    AspectPreset.CUSTOM to "Custom",
  )
  var backgroundTypeLabels: Map<BackgroundType, String> = mapOf(
    BackgroundType.SOLID to "Solid",
    BackgroundType.GRADIENT to "Gradient",
    BackgroundType.IMAGE to "Image",
    BackgroundType.TRANSPARENT to "Transparent",
  )
  var gradientDirLabels: Map<GradientDirection, String> = mapOf(
    GradientDirection.TOP_TO_BOTTOM to "Vertical",
    GradientDirection.LEFT_TO_RIGHT to "Horizontal",
    GradientDirection.DIAGONAL_TL_BR to "Diagonal",
    GradientDirection.RADIAL to "Radial",
  )
  var dashStyleLabels: Map<OutlineDashStyle, String> = mapOf(
    OutlineDashStyle.SOLID to "Solid",
    OutlineDashStyle.DASHED to "Dashed",
    OutlineDashStyle.DOTTED to "Dotted",
  )
  var keyframePropLabels: Map<KeyframeProperty, String> = mapOf(
    KeyframeProperty.X to "Position X",
    KeyframeProperty.Y to "Position Y",
    KeyframeProperty.WIDTH to "Width",
    KeyframeProperty.HEIGHT to "Height",
    KeyframeProperty.ROTATION to "Rotation",
    KeyframeProperty.SCALE_X to "Scale X",
    KeyframeProperty.SCALE_Y to "Scale Y",
    KeyframeProperty.OPACITY to "Opacity",
    KeyframeProperty.FILL_COLOR to "Fill Color",
    KeyframeProperty.STROKE_COLOR to "Stroke Color",
  )
  var easingLabels: Map<EasingType, String> = mapOf(
    EasingType.LINEAR to "Linear",
    EasingType.EASE_IN to "Ease In",
    EasingType.EASE_OUT to "Ease Out",
    EasingType.EASE_IN_OUT to "Ease In Out",
    EasingType.SMOOTH to "Smooth",
    EasingType.BOUNCE to "Bounce",
    EasingType.ELASTIC to "Elastic",
  )
  var loopModeLabels: Map<LoopMode, String> = mapOf(
    LoopMode.NONE to "Once",
    LoopMode.LOOP to "Loop",
    LoopMode.PING_PONG to "Ping-Pong",
  )
  var presetLabels: Map<AnimationPreset, String> = mapOf(
    AnimationPreset.MOVE_LEFT to "Move Left",
    AnimationPreset.MOVE_RIGHT to "Move Right",
    AnimationPreset.MOVE_UP to "Move Up",
    AnimationPreset.MOVE_DOWN to "Move Down",
    AnimationPreset.MOVE_IN to "Move In",
    AnimationPreset.MOVE_OUT to "Move Out",
    AnimationPreset.BOUNCE to "Bounce",
    AnimationPreset.SHAKE to "Shake",
    AnimationPreset.FLOATING to "Floating",
    AnimationPreset.ROTATE_CW to "Rotate CW",
    AnimationPreset.ROTATE_CCW to "Rotate CCW",
    AnimationPreset.CONTINUOUS_SPIN to "Continuous Spin",
    AnimationPreset.SWING to "Swing",
    AnimationPreset.GROW to "Grow",
    AnimationPreset.SHRINK to "Shrink",
    AnimationPreset.PULSE to "Pulse",
    AnimationPreset.POP_IN to "Pop In",
    AnimationPreset.POP_OUT to "Pop Out",
    AnimationPreset.ZOOM_IN to "Zoom In",
    AnimationPreset.ZOOM_OUT to "Zoom Out",
    AnimationPreset.COLOR_TRANSITION to "Color Transition",
    AnimationPreset.FADE_BETWEEN_COLORS to "Fade Colors",
    AnimationPreset.COLOR_CYCLING to "Color Cycling",
    AnimationPreset.FLASH_HIGHLIGHT to "Flash Highlight",
    AnimationPreset.FADE_IN to "Fade In",
    AnimationPreset.FADE_OUT to "Fade Out",
  )
  var shapeLabels: Map<ShapeKind, String> = mapOf(
    ShapeKind.RECTANGLE to "Rectangle",
    ShapeKind.ROUNDED_RECT to "Rounded",
    ShapeKind.CIRCLE to "Circle",
    ShapeKind.ELLIPSE to "Ellipse",
    ShapeKind.TRIANGLE to "Triangle",
    ShapeKind.LINE to "Line",
    ShapeKind.ARROW to "Arrow",
    ShapeKind.DOUBLE_ARROW to "2-Way Arrow",
    ShapeKind.PENTAGON to "Pentagon",
    ShapeKind.HEXAGON to "Hexagon",
    ShapeKind.STAR to "Star",
    ShapeKind.DIAMOND to "Diamond",
    ShapeKind.SPEECH_BUBBLE to "Speech",
    ShapeKind.HEART to "Heart",
    ShapeKind.CROSS to "Cross",
    ShapeKind.CUSTOM_PATH to "Custom Path",
  )
  var stickerLabels: Map<StickerKind, String> = mapOf(
    StickerKind.ROCKET to "Rocket",
    StickerKind.SPARKLE to "Sparkle",
    StickerKind.CROWN to "Crown",
    StickerKind.TROPHY to "Trophy",
    StickerKind.LIGHTNING to "Lightning",
    StickerKind.SUN to "Sun",
    StickerKind.CLOUD to "Cloud",
    StickerKind.FIRE to "Flame",
    StickerKind.MUSIC_NOTE to "Music",
    StickerKind.CAMERA to "Camera",
    StickerKind.PLAY_BADGE to "Play",
    StickerKind.POINTER to "Pointer",
    StickerKind.CHECK_BADGE to "Verified",
    StickerKind.RIBBON to "Award",
    StickerKind.PLANET to "Planet",
    StickerKind.BUTTERFLY to "Butterfly",
    StickerKind.LEAF to "Leaf",
    StickerKind.GEAR to "Gear",
    StickerKind.TARGET to "Target",
    StickerKind.FLAG to "Flag",
    StickerKind.MEGAPHONE to "Announce",
    StickerKind.BELL to "Bell",
    StickerKind.CHAT_HEART to "Love",
    StickerKind.EXPLOSION to "Burst",
  )
  var textAlignLabels: Map<TextAlignOption, String> = mapOf(
    TextAlignOption.LEFT to "Left",
    TextAlignOption.CENTER to "Center",
    TextAlignOption.RIGHT to "Right",
  )

  fun presetCategoryLabel(cat: PresetCategory): String = when (cat) {
    PresetCategory.ALL -> catAll
    PresetCategory.POSITION -> catPosition
    PresetCategory.ROTATION -> catRotation
    PresetCategory.SCALE -> catScale
    PresetCategory.COLOR -> catColor
  }
}

fun appStrings(block: AppStrings.() -> Unit): AppStrings = AppStrings().apply(block)

val EnglishStrings = AppStrings()

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }

object StringsProvider {
  fun forLanguage(lang: AppLanguage, systemLocales: List<String> = emptyList()): AppStrings {
    val concrete = if (lang == AppLanguage.AUTO) {
      LocaleResolver.matchSystemLocales(systemLocales)
    } else {
      lang
    }
    return when (concrete) {
      AppLanguage.FA -> PersianStrings
      AppLanguage.AR -> ArabicStrings
      AppLanguage.ES -> SpanishStrings
      AppLanguage.FR -> FrenchStrings
      AppLanguage.DE -> GermanStrings
      AppLanguage.ZH -> ChineseStrings
      AppLanguage.JA -> JapaneseStrings
      AppLanguage.KO -> KoreanStrings
      AppLanguage.PT -> PortugueseStrings
      AppLanguage.RU -> RussianStrings
      AppLanguage.TR -> TurkishStrings
      AppLanguage.HI -> HindiStrings
      AppLanguage.EN, AppLanguage.AUTO -> EnglishStrings
    }
  }
}
