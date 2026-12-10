package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationEvaluator
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.PresetCategory
import com.example.model.AnimationPreset
import com.example.model.AspectPreset
import com.example.model.BackgroundType
import com.example.model.CustomMotionPreset
import com.example.model.EasingType
import com.example.model.GradientDirection
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import com.example.ui.theme.StudioFontRegistry
import com.example.ui.theme.StudioKeyframeAmber
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.CanvasToolMode
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.RecordingState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.formatTimeMs
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PropertiesPanel(
  state: StudioUiState,
  onSelectTab: (InspectorTab) -> Unit,
  onCollapsePanel: () -> Unit,
  onUpdateSelectedObject: (Boolean, (SceneObject) -> SceneObject) -> Unit,
  onOpenTextEditor: () -> Unit,
  onToggleCropMode: () -> Unit,
  onOpenShapePicker: () -> Unit,
  onOpenStickerPicker: () -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onCancelRecording: () -> Unit,
  onReplayRecorded: () -> Unit,
  onRecordAgain: () -> Unit,
  onCaptureLiveOpacity: (Float) -> Unit,
  onToggleAutoKeyframe: () -> Unit,
  onSetEasing: (EasingType) -> Unit,
  onAddManualKeyframe: () -> Unit,
  onAddPropertyKeyframe: (String, KeyframeProperty) -> Unit,
  onDeleteKeyframe: (String, String) -> Unit,
  onUpdateKeyframeEasing: (String, String, EasingType) -> Unit,
  onApplyPreset: (AnimationPreset, Long, Float, Int) -> Unit,
  onSetLoopMode: (String, LoopMode) -> Unit,
  onSetSpeedMultiplier: (String, Float) -> Unit,
  onReverseAnimation: (String) -> Unit,
  onScaleAnimationDuration: (String, Float) -> Unit,
  onDuplicateAnimation: (String) -> Unit,
  onClearTrack: (String) -> Unit,
  onUpdateSceneDimensions: (AspectPreset, Int, Int, Long, Int) -> Unit,
  onUpdateBackground: ((SceneBackground) -> SceneBackground) -> Unit,
  onPickBackgroundImage: () -> Unit,
  onSetShowGrid: (Boolean) -> Unit,
  onSetSnapGrid: (Boolean) -> Unit,
  onSetSnapGuides: (Boolean) -> Unit,
  onSetObjectTimeRange: (String, Long, Long?, Boolean) -> Unit,
  onAppearAtPlayhead: (String) -> Unit,
  onDisappearAtPlayhead: (String) -> Unit,
  onSaveCustomPreset: (String) -> Unit,
  onApplyCustomPreset: (CustomMotionPreset, Long, Float) -> Unit,
  onPreviewCustomPreset: (CustomMotionPreset) -> Unit,
  onAdjustAppliedPresetTiming: (String, Long, Float) -> Unit,
  onRenameCustomPreset: (String, String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
  onReplayTutorial: () -> Unit,
  onReportBounds: (TutorialTarget, Rect) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var colorPickerTitle by remember { mutableStateOf<String?>(null) }
  var colorPickerInitial by remember { mutableStateOf(0xFFFFFFFF.toInt()) }
  var colorPickerCallback by remember { mutableStateOf<(Int) -> Unit>({}) }

  val motionRecorderRequester = remember { BringIntoViewRequester() }
  val keyframeControlsRequester = remember { BringIntoViewRequester() }
  val presetsRequester = remember { BringIntoViewRequester() }

  LaunchedEffect(state.showTutorial, state.currentTutorialStep, state.activeInspectorTab) {
    if (state.showTutorial && state.activeInspectorTab == InspectorTab.ANIMATE) {
      when (state.currentTutorialStep) {
        5 -> keyframeControlsRequester.bringIntoView()
        6 -> presetsRequester.bringIntoView()
        7 -> motionRecorderRequester.bringIntoView()
      }
    }
  }

  fun openPicker(title: String, initial: Int, onDone: (Int) -> Unit) {
    colorPickerTitle = title
    colorPickerInitial = initial
    colorPickerCallback = onDone
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = modifier
      .fillMaxHeight()
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.PROPERTIES_PANEL, coords.boundsInRoot()) },
  ) {
    Column(modifier = Modifier.fillMaxHeight()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 10.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TabRow(
          selectedTabIndex = state.activeInspectorTab.ordinal,
          modifier = Modifier.weight(1f),
          containerColor = Color.Transparent,
        ) {
          InspectorTab.entries.forEach { tab ->
            Tab(
              selected = state.activeInspectorTab == tab,
              onClick = { onSelectTab(tab) },
              text = {
                Text(
                  text = strings.inspectorTabLabels[tab] ?: tab.label,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              },
            )
          }
        }
        IconButton(onClick = onCollapsePanel, modifier = Modifier.size(36.dp)) {
          Icon(Icons.Default.ChevronRight, contentDescription = strings.toggleInspectorDesc, modifier = Modifier.size(20.dp))
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when (state.activeInspectorTab) {
          InspectorTab.PROPERTIES -> {
            val rawObj = state.primarySelectedObject
            if (rawObj == null) {
              EmptySelectionHint(strings.selectObjectHint)
            } else {
              // Hydrate with evaluated/live-recording values so editing while animated or recording is accurate & non-locking
              val isLiveRec = state.recordingState != RecordingState.IDLE &&
                state.recordingObjectId == rawObj.id &&
                state.liveRecordingTransform != null
              val eval = if (isLiveRec) {
                state.liveRecordingTransform!!
              } else {
                AnimationEvaluator.evaluateLocal(rawObj, state.currentTimeMs)
              }
              val displayObj = rawObj.copy(
                x = eval.x,
                y = eval.y,
                width = eval.width,
                height = eval.height,
                rotation = eval.rotation,
                scaleX = eval.scaleX,
                scaleY = eval.scaleY,
                opacity = eval.opacity,
                fillColor = if (rawObj.type == ObjectType.TEXT) rawObj.fillColor else eval.fillColor,
                textColor = if (rawObj.type == ObjectType.TEXT) eval.fillColor else rawObj.textColor,
                strokeColor = eval.strokeColor,
              )

              if (state.recordingState == RecordingState.RECORDING && state.recordingObjectId == rawObj.id) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = StudioRecordRed.copy(alpha = 0.16f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioRecordRed.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                ) {
                  Text(
                    text = "● ${strings.recordingMotionBanner} — ${strings.recordingDragHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioRecordRed,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }

              ObjectPropertiesEditor(
                obj = displayObj,
                state = state,
                onUpdate = onUpdateSelectedObject,
                onOpenTextEditor = onOpenTextEditor,
                onToggleCropMode = onToggleCropMode,
                onOpenShapePicker = onOpenShapePicker,
                onOpenStickerPicker = onOpenStickerPicker,
                onOpenColorPicker = ::openPicker,
                onSetTimeRange = onSetObjectTimeRange,
                onAppearAtPlayhead = onAppearAtPlayhead,
                onDisappearAtPlayhead = onDisappearAtPlayhead,
              )
            }
          }

          InspectorTab.ANIMATE -> {
            AnimateInspectorTab(
              state = state,
              motionRecorderRequester = motionRecorderRequester,
              keyframeControlsRequester = keyframeControlsRequester,
              presetsRequester = presetsRequester,
              onReportBounds = onReportBounds,
              onStartRecording = onStartRecording,
              onStopRecording = onStopRecording,
              onPauseRecording = onPauseRecording,
              onResumeRecording = onResumeRecording,
              onCancelRecording = onCancelRecording,
              onReplayRecorded = onReplayRecorded,
              onRecordAgain = onRecordAgain,
              onCaptureLiveOpacity = onCaptureLiveOpacity,
              onToggleAutoKeyframe = onToggleAutoKeyframe,
              onSetEasing = onSetEasing,
              onAddManualKeyframe = onAddManualKeyframe,
              onAddPropertyKeyframe = onAddPropertyKeyframe,
              onDeleteKeyframe = onDeleteKeyframe,
              onUpdateKeyframeEasing = onUpdateKeyframeEasing,
              onApplyPreset = onApplyPreset,
              onSaveCustomPreset = onSaveCustomPreset,
              onApplyCustomPreset = onApplyCustomPreset,
              onPreviewCustomPreset = onPreviewCustomPreset,
              onAdjustAppliedPresetTiming = onAdjustAppliedPresetTiming,
              onRenameCustomPreset = onRenameCustomPreset,
              onDeleteCustomPreset = onDeleteCustomPreset,
              onSetLoopMode = onSetLoopMode,
              onSetSpeedMultiplier = onSetSpeedMultiplier,
              onReverseAnimation = onReverseAnimation,
              onScaleAnimationDuration = onScaleAnimationDuration,
              onDuplicateAnimation = onDuplicateAnimation,
              onClearTrack = onClearTrack,
            )
          }

          InspectorTab.SCENE -> {
            SceneSettingsTab(
              state = state,
              onUpdateSceneDimensions = onUpdateSceneDimensions,
              onUpdateBackground = onUpdateBackground,
              onPickBackgroundImage = onPickBackgroundImage,
              onOpenColorPicker = ::openPicker,
              onSetShowGrid = onSetShowGrid,
              onSetSnapGrid = onSetSnapGrid,
              onSetSnapGuides = onSetSnapGuides,
              onSelectLanguage = onSelectLanguage,
              onReplayTutorial = onReplayTutorial,
            )
          }
        }
      }
    }
  }

  colorPickerTitle?.let { title ->
    ColorPickerDialog(
      title = title,
      initialColor = colorPickerInitial,
      onDismiss = { colorPickerTitle = null },
      onConfirm = { picked ->
        colorPickerCallback(picked)
        colorPickerTitle = null
      },
    )
  }
}

@Composable
private fun EmptySelectionHint(msg: String) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .padding(18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun ObjectPropertiesEditor(
  obj: SceneObject,
  state: StudioUiState,
  onUpdate: (Boolean, (SceneObject) -> SceneObject) -> Unit,
  onOpenTextEditor: () -> Unit,
  onToggleCropMode: () -> Unit,
  onOpenShapePicker: () -> Unit,
  onOpenStickerPicker: () -> Unit,
  onOpenColorPicker: (String, Int, (Int) -> Unit) -> Unit,
  onSetTimeRange: (String, Long, Long?, Boolean) -> Unit,
  onAppearAtPlayhead: (String) -> Unit,
  onDisappearAtPlayhead: (String) -> Unit,
) {
  val strings = LocalAppStrings.current

  SectionHeader(strings.transformHeader)
  LabeledSlider(strings.positionX, obj.x, -300f..(state.project.canvasWidth + 300f), "${obj.x.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(x = v) }
  }
  LabeledSlider(strings.positionY, obj.y, -300f..(state.project.canvasHeight + 300f), "${obj.y.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(y = v) }
  }
  LabeledSlider(strings.widthLabel, obj.width, 24f..(state.project.canvasWidth * 1.5f), "${obj.width.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(width = v) }
  }
  LabeledSlider(strings.heightLabel, obj.height, 24f..(state.project.canvasHeight * 1.5f), "${obj.height.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(height = v) }
  }
  LabeledSlider(strings.rotationLabel, obj.rotation, -360f..360f, "${obj.rotation.roundToInt()}°") { v ->
    onUpdate(false) { it.copy(rotation = v) }
  }
  LabeledSlider(strings.scaleLabel, obj.scaleX, 0.1f..4f, "${(obj.scaleX * 100).roundToInt()}%") { v ->
    onUpdate(false) { it.copy(scaleX = v, scaleY = v) }
  }
  LabeledSlider(strings.opacityLabel, obj.opacity, 0f..1f, "${(obj.opacity * 100).roundToInt()}%") { v ->
    onUpdate(false) { it.copy(opacity = v) }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(
      onClick = { onUpdate(true) { it.copy(flipH = !it.flipH) } },
      modifier = Modifier.weight(1f),
    ) {
      Icon(Icons.Default.Flip, null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text(strings.flipH, style = MaterialTheme.typography.labelSmall)
    }
    OutlinedButton(
      onClick = { onUpdate(true) { it.copy(flipV = !it.flipV) } },
      modifier = Modifier.weight(1f),
    ) {
      Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text(strings.flipV, style = MaterialTheme.typography.labelSmall)
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  ObjectVisibilitySection(
    obj = obj,
    projectDurationMs = state.project.durationMs,
    currentTimeMs = state.currentTimeMs,
    onSetTimeRange = onSetTimeRange,
    onAppearAtPlayhead = onAppearAtPlayhead,
    onDisappearAtPlayhead = onDisappearAtPlayhead,
  )

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  when (obj.type) {
    ObjectType.IMAGE, ObjectType.GIF -> {
      SectionHeader(strings.imageCropHeader)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onToggleCropMode,
          modifier = Modifier.weight(1f),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (state.canvasToolMode == CanvasToolMode.CROP) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (state.canvasToolMode == CanvasToolMode.CROP) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        ) {
          Icon(Icons.Default.Crop, null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (state.canvasToolMode == CanvasToolMode.CROP) strings.doneCropping else strings.cropOnCanvas, style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = {
          onUpdate(true) { it.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f) }
        }) {
          Text(strings.reset, style = MaterialTheme.typography.labelSmall)
        }
      }
      LabeledSlider(strings.cornerRadius, obj.cornerRadius, 0f..160f, "${obj.cornerRadius.roundToInt()}") { v ->
        onUpdate(false) { it.copy(cornerRadius = v) }
      }
      LabeledSlider(strings.borderWidth, obj.strokeWidth, 0f..32f, "${obj.strokeWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(strokeWidth = v) }
      }
      if (obj.strokeWidth > 0f) {
        Text(strings.borderColor, style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.strokeColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker(strings.borderColor, obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
        )
      }
    }

    ObjectType.SHAPE -> {
      SectionHeader(strings.shapeStyleHeader, trailing = {
        Text(
          strings.change,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable(onClick = onOpenShapePicker),
        )
      })
      Text(strings.fillColor, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.fillColor,
        includeTransparent = true,
        onSelectColor = { c -> onUpdate(true) { it.copy(fillColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.fillColor, obj.fillColor) { c -> onUpdate(true) { it.copy(fillColor = c) } } },
      )
      LabeledSlider(strings.strokeWidth, obj.strokeWidth, 0f..36f, "${obj.strokeWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(strokeWidth = v) }
      }
      Text(strings.strokeColor, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.strokeColor,
        onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.strokeColor, obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
      )
      if (obj.shapeKind == ShapeKind.ROUNDED_RECT) {
        LabeledSlider(strings.cornerRadius, obj.cornerRadius, 0f..140f, "${obj.cornerRadius.roundToInt()}") { v ->
          onUpdate(false) { it.copy(cornerRadius = v) }
        }
      }
      if (obj.shapeKind == ShapeKind.STAR) {
        LabeledSlider(strings.starPoints, obj.starPoints.toFloat(), 3f..12f, "${obj.starPoints}") { v ->
          onUpdate(false) { it.copy(starPoints = v.roundToInt()) }
        }
      }
    }

    ObjectType.STICKER -> {
      SectionHeader(strings.stickerStyleHeader, trailing = {
        Text(
          strings.change,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable(onClick = onOpenStickerPicker),
        )
      })
      if (obj.customStickerFileName != null) {
        Text(
          strings.customStickerHint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onOpenStickerPicker, modifier = Modifier.fillMaxWidth()) {
          Text(strings.chooseStickerLibrary, style = MaterialTheme.typography.labelSmall)
        }
      } else {
        Text(strings.primaryColor, style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.fillColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(fillColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker(strings.primaryColor, obj.fillColor) { c -> onUpdate(true) { it.copy(fillColor = c) } } },
        )
        Text(strings.accentColor, style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.strokeColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker(strings.accentColor, obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
        )
      }
    }

    ObjectType.TEXT -> {
      SectionHeader(strings.textTypographyHeader, trailing = {
        Row(
          modifier = Modifier.clickable(onClick = onOpenTextEditor),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
          Text(strings.editPopup, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
      })
      OutlinedTextField(
        value = obj.text,
        onValueChange = { txt -> onUpdate(false) { it.copy(text = txt, name = txt.take(18).ifBlank { strings.textBtn }) } },
        label = { Text(strings.textContentLabel) },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(strings.fontFamily, style = MaterialTheme.typography.labelSmall)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StudioFontRegistry.fonts.forEach { fontOpt ->
          val sel = obj.fontId == fontOpt.id
          FilterChip(
            selected = sel,
            onClick = { onUpdate(true) { it.copy(fontId = fontOpt.id) } },
            label = {
              Text(
                fontOpt.displayName,
                fontFamily = fontOpt.composeFamily,
                maxLines = 1,
              )
            },
          )
        }
      }

      LabeledSlider(strings.fontSize, obj.fontSize, 14f..200f, "${obj.fontSize.roundToInt()} sp") { v ->
        onUpdate(false) { it.copy(fontSize = v) }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
          selected = obj.isBold,
          onClick = { onUpdate(true) { it.copy(isBold = !it.isBold) } },
          label = { Icon(Icons.Default.FormatBold, "Bold", modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.isItalic,
          onClick = { onUpdate(true) { it.copy(isItalic = !it.isItalic) } },
          label = { Icon(Icons.Default.FormatItalic, "Italic", modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.textAlign == TextAlignOption.LEFT,
          onClick = { onUpdate(true) { it.copy(textAlign = TextAlignOption.LEFT) } },
          label = { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, strings.alignLeft, modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.textAlign == TextAlignOption.CENTER,
          onClick = { onUpdate(true) { it.copy(textAlign = TextAlignOption.CENTER) } },
          label = { Icon(Icons.Default.FormatAlignCenter, strings.centerHorizontally, modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.textAlign == TextAlignOption.RIGHT,
          onClick = { onUpdate(true) { it.copy(textAlign = TextAlignOption.RIGHT) } },
          label = { Icon(Icons.AutoMirrored.Filled.FormatAlignRight, strings.alignRight, modifier = Modifier.size(16.dp)) },
        )
      }

      LabeledSlider(strings.letterSpacing, obj.letterSpacing, -0.1f..0.6f, "%.2f".format(obj.letterSpacing)) { v ->
        onUpdate(false) { it.copy(letterSpacing = v) }
      }
      LabeledSlider(strings.lineHeight, obj.lineHeightMultiplier, 0.8f..2.2f, "%.2fx".format(obj.lineHeightMultiplier)) { v ->
        onUpdate(false) { it.copy(lineHeightMultiplier = v) }
      }

      Text(strings.textColor, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.textColor,
        onSelectColor = { c -> onUpdate(true) { it.copy(textColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.textColor, obj.textColor) { c -> onUpdate(true) { it.copy(textColor = c) } } },
      )

      LabeledSlider(strings.outlineWidth, obj.textOutlineWidth, 0f..18f, "${obj.textOutlineWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(textOutlineWidth = v) }
      }
      if (obj.textOutlineWidth > 0f) {
        Text(strings.outlineColor, style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.textOutlineColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(textOutlineColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker(strings.outlineColor, obj.textOutlineColor) { c -> onUpdate(true) { it.copy(textOutlineColor = c) } } },
        )
      }

      LabeledSlider(strings.dropShadow, obj.shadowRadius, 0f..28f, "${obj.shadowRadius.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(shadowRadius = v) }
      }

      Text(strings.textBoxFill, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.textBgColor,
        includeTransparent = true,
        onSelectColor = { c -> onUpdate(true) { it.copy(textBgColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.textBoxFill, obj.textBgColor) { c -> onUpdate(true) { it.copy(textBgColor = c) } } },
      )
    }

    ObjectType.GROUP -> {
      SectionHeader(strings.groupContainerHeader)
      Text(strings.groupContainerHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }

  if (obj.type != ObjectType.GROUP) {
    VisualEffectsSection(
      obj = obj,
      onUpdate = onUpdate,
      onOpenColorPicker = onOpenColorPicker,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun AnimateInspectorTab(
  state: StudioUiState,
  motionRecorderRequester: BringIntoViewRequester,
  keyframeControlsRequester: BringIntoViewRequester,
  presetsRequester: BringIntoViewRequester,
  onReportBounds: (TutorialTarget, Rect) -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onCancelRecording: () -> Unit,
  onReplayRecorded: () -> Unit,
  onRecordAgain: () -> Unit,
  onCaptureLiveOpacity: (Float) -> Unit,
  onToggleAutoKeyframe: () -> Unit,
  onSetEasing: (EasingType) -> Unit,
  onAddManualKeyframe: () -> Unit,
  onAddPropertyKeyframe: (String, KeyframeProperty) -> Unit,
  onDeleteKeyframe: (String, String) -> Unit,
  onUpdateKeyframeEasing: (String, String, EasingType) -> Unit,
  onApplyPreset: (AnimationPreset, Long, Float, Int) -> Unit,
  onSaveCustomPreset: (String) -> Unit,
  onApplyCustomPreset: (CustomMotionPreset, Long, Float) -> Unit,
  onPreviewCustomPreset: (CustomMotionPreset) -> Unit,
  onAdjustAppliedPresetTiming: (String, Long, Float) -> Unit,
  onRenameCustomPreset: (String, String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onSetLoopMode: (String, LoopMode) -> Unit,
  onSetSpeedMultiplier: (String, Float) -> Unit,
  onReverseAnimation: (String) -> Unit,
  onScaleAnimationDuration: (String, Float) -> Unit,
  onDuplicateAnimation: (String) -> Unit,
  onClearTrack: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val obj = state.primarySelectedObject
  var presetDurationMs by remember { mutableFloatStateOf(1000f) }
  var presetIntensity by remember { mutableFloatStateOf(1f) }
  var selectedCategory by remember { mutableStateOf(PresetCategory.ALL) }
  var targetPresetColor by remember { mutableIntStateOf(0xFFF43F5E.toInt()) }

  // 1. Touch-Based Motion Recording Card
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(motionRecorderRequester)
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.MOTION_RECORDER, coords.boundsInRoot()) }
      .border(1.dp, if (state.recordingState != RecordingState.IDLE) StudioRecordRed else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(strings.touchMotionRecording, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (state.recordingState != RecordingState.IDLE) {
          Text(formatTimeMs(state.recordingElapsedMs), color = StudioRecordRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
      }
      Text(
        strings.recordingInstructions,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (state.recordingState == RecordingState.IDLE) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onStartRecording,
            modifier = Modifier.weight(1f).testTag("inspector_record_button"),
            colors = ButtonDefaults.buttonColors(containerColor = StudioRecordRed, contentColor = Color.White),
          ) {
            Icon(Icons.Default.FiberManualRecord, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.recordMotionBtn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
        if (obj != null && (obj.track.hasRecordedMotion || obj.track.keyframes.isNotEmpty())) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onReplayRecorded, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.replayBtn, style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = onRecordAgain, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Replay, null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.recordAgainBtn, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onStopRecording,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = StudioRecordRed, contentColor = Color.White),
          ) {
            Icon(Icons.Default.Stop, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.stopBtn, style = MaterialTheme.typography.labelSmall)
          }
          OutlinedButton(
            onClick = { if (state.recordingState == RecordingState.RECORDING) onPauseRecording() else onResumeRecording() },
            modifier = Modifier.weight(1f),
          ) {
            Icon(if (state.recordingState == RecordingState.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (state.recordingState == RecordingState.RECORDING) strings.pauseBtn else strings.resumeBtn, style = MaterialTheme.typography.labelSmall)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(onClick = onCancelRecording, modifier = Modifier.weight(1f)) {
            Text(strings.cancel, style = MaterialTheme.typography.labelSmall)
          }
          OutlinedButton(onClick = onRecordAgain, modifier = Modifier.weight(1f)) {
            Text(strings.restartRecBtn, style = MaterialTheme.typography.labelSmall)
          }
        }
        // Live Opacity slider during recording!
        val liveOp = state.liveRecordingTransform?.opacity ?: 1f
        LabeledSlider(strings.liveOpacity, liveOp, 0.05f..1f, "${(liveOp * 100).roundToInt()}%") { v ->
          onCaptureLiveOpacity(v)
        }
      }
    }
  }

  if (obj == null) {
    EmptySelectionHint(strings.selectAnimateHint)
    return
  }

  // 2. Track Post-Recording & Loop Controls
  if (obj.track.keyframes.isNotEmpty()) {
    SectionHeader(strings.trackTimingLoop, trailing = {
      Text(strings.clear, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable { onClearTrack(obj.id) })
    })
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      LoopMode.entries.forEach { mode ->
        FilterChip(
          selected = obj.track.loopMode == mode,
          onClick = { onSetLoopMode(obj.id, mode) },
          label = { Text(strings.loopModeLabels[mode] ?: mode.label, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }
    LabeledSlider(strings.playbackSpeed, obj.track.speedMultiplier, 0.25f..3f, "%.2fx".format(obj.track.speedMultiplier)) { v ->
      onSetSpeedMultiplier(obj.id, v)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedButton(onClick = { onReverseAnimation(obj.id) }) {
        Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(strings.reverseBtn, style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onScaleAnimationDuration(obj.id, 0.7f) }) {
        Text(strings.speedUpBtn, style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onScaleAnimationDuration(obj.id, 1.4f) }) {
        Text(strings.slowDownBtn, style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onDuplicateAnimation(obj.id) }) {
        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(strings.duplicate, style = MaterialTheme.typography.labelSmall)
      }
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  // 3. Manual Keyframes & Easing
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(keyframeControlsRequester)
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.KEYFRAME_CONTROLS, coords.boundsInRoot()) },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionHeader("${strings.manualKeyframesHeader} (${formatTimeMs(state.currentTimeMs)})")
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(strings.autoKeyframeOnEdit, style = MaterialTheme.typography.bodySmall)
      Switch(checked = state.autoKeyframeEnabled, onCheckedChange = { onToggleAutoKeyframe() })
    }

    Button(
      onClick = onAddManualKeyframe,
      modifier = Modifier.fillMaxWidth().testTag("add_keyframe_button"),
      colors = ButtonDefaults.buttonColors(containerColor = StudioKeyframeAmber, contentColor = Color.Black),
    ) {
      Icon(Icons.Default.Diamond, null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("${strings.addKeyframeAt} ${formatTimeMs(state.currentTimeMs)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
    }

    Text(strings.easingCurve, style = MaterialTheme.typography.labelSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      EasingType.entries.forEach { easing ->
        FilterChip(
          selected = state.selectedEasing == easing,
          onClick = { onSetEasing(easing) },
          label = { Text(strings.easingLabels[easing] ?: easing.label, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }

    Text(strings.keyframeSingleProp, style = MaterialTheme.typography.labelSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      KeyframeProperty.entries.forEach { prop ->
        FilterChip(
          selected = false,
          onClick = { onAddPropertyKeyframe(obj.id, prop) },
          label = { Text("+ ${strings.keyframePropLabels[prop] ?: prop.label}", style = MaterialTheme.typography.labelSmall) },
        )
      }
    }

    // Keyframes at selected timestamp (or nearest)
    val inspectTime = state.selectedKeyframeTimeMs ?: state.currentTimeMs
    val kfsAtTime = obj.track.keyframes.filter { abs(it.timeMs - inspectTime) <= 40L }
    if (kfsAtTime.isNotEmpty()) {
      SectionHeader("${strings.keyframesAtHeader} ${formatTimeMs(kfsAtTime.first().timeMs)}")
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        kfsAtTime.forEach { kf ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              val propTitle = strings.keyframePropLabels[kf.property] ?: kf.property.label
              Text(
                text = "$propTitle: ${if (kf.property.isColor) "#%08X".format(kf.colorValue ?: 0) else "%.1f".format(kf.value)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
              )
              val easeTitle = strings.easingLabels[kf.easing] ?: kf.easing.label
              Text(
                text = "${strings.easingCurve}: $easeTitle (${strings.tapToCycleEasing})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable {
                  val all = EasingType.entries
                  val next = all[(kf.easing.ordinal + 1) % all.size]
                  onUpdateKeyframeEasing(obj.id, kf.id, next)
                },
              )
            }
            IconButton(onClick = { onDeleteKeyframe(obj.id, kf.id) }, modifier = Modifier.size(30.dp)) {
              Icon(Icons.Default.Delete, contentDescription = strings.delete, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  // 4. Custom Reusable Motion Presets Library
  CustomPresetsLibrarySection(
    obj = obj,
    customPresets = state.customPresets,
    onSaveAsPreset = onSaveCustomPreset,
    onApplyPreset = onApplyCustomPreset,
    onPreviewPreset = onPreviewCustomPreset,
    onAdjustAppliedTiming = onAdjustAppliedPresetTiming,
    onRenamePreset = onRenameCustomPreset,
    onDeletePreset = onDeleteCustomPreset,
  )

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  // 5. Expanded Categorized Built-in Animation Presets
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(presetsRequester)
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.ANIMATION_PRESETS, coords.boundsInRoot()) },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionHeader(strings.builtInPresetsHeader)

    // Category filter tabs
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      PresetCategory.entries.forEach { cat ->
        FilterChip(
          selected = selectedCategory == cat,
          onClick = { selectedCategory = cat },
          label = { Text(strings.presetCategoryLabel(cat), style = MaterialTheme.typography.labelSmall) },
        )
      }
    }

    LabeledSlider(strings.presetDuration, presetDurationMs, 300f..4000f, "%.1fs".format(presetDurationMs / 1000f)) {
      presetDurationMs = it
    }
    LabeledSlider(strings.presetIntensity, presetIntensity, 0.25f..2.5f, "%.2fx".format(presetIntensity)) {
      presetIntensity = it
    }

    if (selectedCategory == PresetCategory.COLOR || selectedCategory == PresetCategory.ALL) {
      Text(strings.targetColor, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = targetPresetColor,
        onSelectColor = { targetPresetColor = it },
      )
    }

    val filteredPresets = remember(selectedCategory) {
      AnimationPreset.entries.filter {
        selectedCategory == PresetCategory.ALL || it.category == selectedCategory
      }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      filteredPresets.forEach { preset ->
        FilterChip(
          selected = false,
          onClick = {
            onApplyPreset(
              preset,
              presetDurationMs.roundToInt().toLong(),
              presetIntensity,
              targetPresetColor,
            )
          },
          label = {
            Text(
              strings.presetLabels[preset] ?: preset.label,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneSettingsTab(
  state: StudioUiState,
  onUpdateSceneDimensions: (AspectPreset, Int, Int, Long, Int) -> Unit,
  onUpdateBackground: ((SceneBackground) -> SceneBackground) -> Unit,
  onPickBackgroundImage: () -> Unit,
  onOpenColorPicker: (String, Int, (Int) -> Unit) -> Unit,
  onSetShowGrid: (Boolean) -> Unit,
  onSetSnapGrid: (Boolean) -> Unit,
  onSetSnapGuides: (Boolean) -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
  onReplayTutorial: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val proj = state.project
  var customW by remember(proj.id, proj.canvasWidth) { mutableStateOf(proj.canvasWidth.toString()) }
  var customH by remember(proj.id, proj.canvasHeight) { mutableStateOf(proj.canvasHeight.toString()) }
  var showLangMenu by remember { mutableStateOf(false) }

  SectionHeader(strings.canvasDimensionsHeader)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    AspectPreset.entries.forEach { preset ->
      FilterChip(
        selected = proj.aspectPreset == preset,
        onClick = {
          if (preset != AspectPreset.CUSTOM) {
            customW = preset.defaultWidth.toString()
            customH = preset.defaultHeight.toString()
            onUpdateSceneDimensions(preset, preset.defaultWidth, preset.defaultHeight, proj.durationMs, proj.fps)
          } else {
            onUpdateSceneDimensions(AspectPreset.CUSTOM, proj.canvasWidth, proj.canvasHeight, proj.durationMs, proj.fps)
          }
        },
        label = { Text(strings.aspectLabels[preset] ?: preset.label, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    OutlinedTextField(
      value = customW,
      onValueChange = { customW = it.filter { ch -> ch.isDigit() }.take(4) },
      label = { Text(strings.widthLabel) },
      singleLine = true,
      modifier = Modifier.weight(1f),
    )
    OutlinedTextField(
      value = customH,
      onValueChange = { customH = it.filter { ch -> ch.isDigit() }.take(4) },
      label = { Text(strings.heightLabel) },
      singleLine = true,
      modifier = Modifier.weight(1f),
    )
    Button(onClick = {
      val w = customW.toIntOrNull() ?: proj.canvasWidth
      val h = customH.toIntOrNull() ?: proj.canvasHeight
      onUpdateSceneDimensions(AspectPreset.CUSTOM, w, h, proj.durationMs, proj.fps)
    }) {
      Text(strings.setLabel)
    }
  }

  LabeledSlider(
    label = strings.timelineDurationLabel,
    value = proj.durationMs / 1000f,
    range = 2f..30f,
    valueText = "%.1fs".format(proj.durationMs / 1000f),
  ) { sec ->
    onUpdateSceneDimensions(proj.aspectPreset, proj.canvasWidth, proj.canvasHeight, (sec * 1000f).roundToInt().toLong(), proj.fps)
  }

  Text(strings.frameRateFps, style = MaterialTheme.typography.labelSmall)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf(24, 30, 60).forEach { fpsOpt ->
      FilterChip(
        selected = proj.fps == fpsOpt,
        onClick = { onUpdateSceneDimensions(proj.aspectPreset, proj.canvasWidth, proj.canvasHeight, proj.durationMs, fpsOpt) },
        label = { Text("$fpsOpt fps", style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  SectionHeader(strings.sceneBackgroundHeader)

  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    BackgroundType.entries.forEach { bgType ->
      FilterChip(
        selected = proj.background.type == bgType,
        onClick = { onUpdateBackground { it.copy(type = bgType) } },
        label = { Text(strings.backgroundTypeLabels[bgType] ?: bgType.name, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  when (proj.background.type) {
    BackgroundType.SOLID -> {
      Text(strings.backgroundColor, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.solidColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(solidColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.backgroundColor, proj.background.solidColor) { c -> onUpdateBackground { it.copy(solidColor = c) } } },
      )
    }
    BackgroundType.GRADIENT -> {
      Text(strings.gradientStart, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.gradientStartColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(gradientStartColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.gradientStart, proj.background.gradientStartColor) { c -> onUpdateBackground { it.copy(gradientStartColor = c) } } },
      )
      Text(strings.gradientEnd, style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.gradientEndColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(gradientEndColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker(strings.gradientEnd, proj.background.gradientEndColor) { c -> onUpdateBackground { it.copy(gradientEndColor = c) } } },
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GradientDirection.entries.forEach { dir ->
          FilterChip(
            selected = proj.background.gradientDirection == dir,
            onClick = { onUpdateBackground { it.copy(gradientDirection = dir) } },
            label = { Text(strings.gradientDirLabels[dir] ?: dir.label, style = MaterialTheme.typography.labelSmall) },
          )
        }
      }
    }
    BackgroundType.IMAGE -> {
      Text(strings.builtInBackdrops, style = MaterialTheme.typography.labelSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
          "img_bg_sunset_studio" to "Sunset Hills",
          "img_bg_space_nebula" to "Space Nebula",
          "img_bg_paper_craft" to "Paper Craft",
        ).forEach { (resName, label) ->
          FilterChip(
            selected = proj.background.builtInDrawableName == resName,
            onClick = { onUpdateBackground { it.copy(type = BackgroundType.IMAGE, builtInDrawableName = resName, imageAssetFileName = null) } },
            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
          )
        }
      }
      OutlinedButton(onClick = onPickBackgroundImage, modifier = Modifier.fillMaxWidth()) {
        Text(strings.importCustomBgImage, style = MaterialTheme.typography.labelSmall)
      }
      LabeledSlider(strings.imageOpacity, proj.background.imageOpacity, 0.1f..1f, "${(proj.background.imageOpacity * 100).roundToInt()}%") { v ->
        onUpdateBackground { it.copy(imageOpacity = v) }
      }
    }
    BackgroundType.TRANSPARENT -> {
      Text(strings.transparentBgHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  SectionHeader(strings.gridAlignmentHeader)
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(strings.showGrid, style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.showGrid, onCheckedChange = onSetShowGrid)
  }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(strings.snapToGrid, style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.snapToGrid, onCheckedChange = onSetSnapGrid)
  }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(strings.smartGuides, style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.snapToGuides, onCheckedChange = onSetSnapGuides)
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  SectionHeader(strings.appSettingsHeader)
  Text(strings.appLanguageLabel, style = MaterialTheme.typography.labelSmall)
  Box(modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(
      onClick = { showLangMenu = true },
      modifier = Modifier
        .fillMaxWidth()
        .testTag("language_selector_button"),
    ) {
      Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(8.dp))
      Text(
        text = "${state.appLanguagePref.nativeName} (${state.resolvedLanguage.nativeName})",
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }
    DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
      AppLanguage.selectableLanguages.forEach { lang ->
        DropdownMenuItem(
          text = {
            Text(
              if (lang == AppLanguage.AUTO) "${lang.nativeName} • ${state.resolvedLanguage.nativeName}"
              else "${lang.nativeName} (${lang.englishName})"
            )
          },
          leadingIcon = {
            if (state.appLanguagePref == lang) {
              Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
          },
          onClick = {
            showLangMenu = false
            onSelectLanguage(lang)
          },
        )
      }
    }
  }
  Text(
    text = "${strings.activeLanguageHint}: ${state.resolvedLanguage.nativeName}",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  OutlinedButton(
    onClick = onReplayTutorial,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("replay_tutorial_button"),
  ) {
    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text(strings.replayTutorialBtn, style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  valueText: String,
  onValueChange: (Float) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(valueText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(30.dp),
    )
  }
}
