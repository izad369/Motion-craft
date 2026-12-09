package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AnimationEvaluator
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
import com.example.model.TextAlignOption
import com.example.ui.theme.StudioFontRegistry
import com.example.ui.theme.StudioKeyframeAmber
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.CanvasToolMode
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.RecordingState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.formatTimeMs
import kotlin.math.roundToInt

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
  onApplyPreset: (AnimationPreset, Long) -> Unit,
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
  modifier: Modifier = Modifier,
) {
  var colorPickerTitle by remember { mutableStateOf<String?>(null) }
  var colorPickerInitial by remember { mutableStateOf(0xFFFFFFFF.toInt()) }
  var colorPickerCallback by remember { mutableStateOf<(Int) -> Unit>({}) }

  fun openPicker(title: String, initial: Int, onDone: (Int) -> Unit) {
    colorPickerTitle = title
    colorPickerInitial = initial
    colorPickerCallback = onDone
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = modifier.fillMaxHeight(),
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
              text = { Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
            )
          }
        }
        IconButton(onClick = onCollapsePanel, modifier = Modifier.size(36.dp)) {
          Icon(Icons.Default.ChevronRight, contentDescription = "Collapse Inspector", modifier = Modifier.size(20.dp))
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
            val obj = state.primarySelectedObject
            if (obj == null) {
              EmptySelectionHint("Select an object on the canvas or in Layers to edit its properties.")
            } else {
              ObjectPropertiesEditor(
                obj = obj,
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

@OptIn(ExperimentalLayoutApi::class)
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
  SectionHeader("Transform")
  LabeledSlider("Position X", obj.x, -300f..(state.project.canvasWidth + 300f), "${obj.x.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(x = v) }
  }
  LabeledSlider("Position Y", obj.y, -300f..(state.project.canvasHeight + 300f), "${obj.y.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(y = v) }
  }
  LabeledSlider("Width", obj.width, 24f..(state.project.canvasWidth * 1.5f), "${obj.width.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(width = v) }
  }
  LabeledSlider("Height", obj.height, 24f..(state.project.canvasHeight * 1.5f), "${obj.height.roundToInt()} px") { v ->
    onUpdate(false) { it.copy(height = v) }
  }
  LabeledSlider("Rotation", obj.rotation, -360f..360f, "${obj.rotation.roundToInt()}°") { v ->
    onUpdate(false) { it.copy(rotation = v) }
  }
  LabeledSlider("Scale", obj.scaleX, 0.1f..4f, "${(obj.scaleX * 100).roundToInt()}%") { v ->
    onUpdate(false) { it.copy(scaleX = v, scaleY = v) }
  }
  LabeledSlider("Opacity", obj.opacity, 0f..1f, "${(obj.opacity * 100).roundToInt()}%") { v ->
    onUpdate(false) { it.copy(opacity = v) }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(
      onClick = { onUpdate(true) { it.copy(flipH = !it.flipH) } },
      modifier = Modifier.weight(1f),
    ) {
      Icon(Icons.Default.Flip, null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text("Flip H", style = MaterialTheme.typography.labelSmall)
    }
    OutlinedButton(
      onClick = { onUpdate(true) { it.copy(flipV = !it.flipV) } },
      modifier = Modifier.weight(1f),
    ) {
      Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text("Flip V", style = MaterialTheme.typography.labelSmall)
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
      SectionHeader("Image & Crop")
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
          Text(if (state.canvasToolMode == CanvasToolMode.CROP) "Done Cropping" else "Crop on Canvas", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = {
          onUpdate(true) { it.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f) }
        }) {
          Text("Reset", style = MaterialTheme.typography.labelSmall)
        }
      }
      LabeledSlider("Corner Radius", obj.cornerRadius, 0f..160f, "${obj.cornerRadius.roundToInt()}") { v ->
        onUpdate(false) { it.copy(cornerRadius = v) }
      }
      LabeledSlider("Border Width", obj.strokeWidth, 0f..32f, "${obj.strokeWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(strokeWidth = v) }
      }
      if (obj.strokeWidth > 0f) {
        Text("Border Color", style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.strokeColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker("Border Color", obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
        )
      }
    }

    ObjectType.SHAPE -> {
      SectionHeader("Shape Style", trailing = {
        Text(
          "Change",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable(onClick = onOpenShapePicker),
        )
      })
      Text("Fill Color", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.fillColor,
        includeTransparent = true,
        onSelectColor = { c -> onUpdate(true) { it.copy(fillColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Shape Fill", obj.fillColor) { c -> onUpdate(true) { it.copy(fillColor = c) } } },
      )
      LabeledSlider("Stroke Width", obj.strokeWidth, 0f..36f, "${obj.strokeWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(strokeWidth = v) }
      }
      Text("Stroke Color", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.strokeColor,
        onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Stroke Color", obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
      )
      if (obj.shapeKind == com.example.model.ShapeKind.ROUNDED_RECT) {
        LabeledSlider("Corner Radius", obj.cornerRadius, 0f..140f, "${obj.cornerRadius.roundToInt()}") { v ->
          onUpdate(false) { it.copy(cornerRadius = v) }
        }
      }
      if (obj.shapeKind == com.example.model.ShapeKind.STAR) {
        LabeledSlider("Star Points", obj.starPoints.toFloat(), 3f..12f, "${obj.starPoints}") { v ->
          onUpdate(false) { it.copy(starPoints = v.roundToInt()) }
        }
      }
    }

    ObjectType.STICKER -> {
      SectionHeader("Sticker Style", trailing = {
        Text(
          "Change",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable(onClick = onOpenStickerPicker),
        )
      })
      if (obj.customStickerFileName != null) {
        Text(
          "Custom Transparent Sticker (PNG / WebP) preserving alpha transparency.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onOpenStickerPicker, modifier = Modifier.fillMaxWidth()) {
          Text("Choose from Sticker Library", style = MaterialTheme.typography.labelSmall)
        }
      } else {
        Text("Primary Color", style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.fillColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(fillColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker("Primary Color", obj.fillColor) { c -> onUpdate(true) { it.copy(fillColor = c) } } },
        )
        Text("Accent Color", style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.strokeColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(strokeColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker("Accent Color", obj.strokeColor) { c -> onUpdate(true) { it.copy(strokeColor = c) } } },
        )
      }
    }

    ObjectType.TEXT -> {
      SectionHeader("Text & Typography", trailing = {
        Row(
          modifier = Modifier.clickable(onClick = onOpenTextEditor),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
          Text("Edit Popup", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
      })
      OutlinedTextField(
        value = obj.text,
        onValueChange = { txt -> onUpdate(false) { it.copy(text = txt, name = txt.take(18).ifBlank { "Text" }) } },
        label = { Text("Text Content") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )
      Text("Font Family", style = MaterialTheme.typography.labelSmall)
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

      LabeledSlider("Font Size", obj.fontSize, 14f..200f, "${obj.fontSize.roundToInt()} sp") { v ->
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
          label = { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "Align Left", modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.textAlign == TextAlignOption.CENTER,
          onClick = { onUpdate(true) { it.copy(textAlign = TextAlignOption.CENTER) } },
          label = { Icon(Icons.Default.FormatAlignCenter, "Align Center", modifier = Modifier.size(16.dp)) },
        )
        FilterChip(
          selected = obj.textAlign == TextAlignOption.RIGHT,
          onClick = { onUpdate(true) { it.copy(textAlign = TextAlignOption.RIGHT) } },
          label = { Icon(Icons.AutoMirrored.Filled.FormatAlignRight, "Align Right", modifier = Modifier.size(16.dp)) },
        )
      }

      LabeledSlider("Letter Spacing", obj.letterSpacing, -0.1f..0.6f, "%.2f".format(obj.letterSpacing)) { v ->
        onUpdate(false) { it.copy(letterSpacing = v) }
      }
      LabeledSlider("Line Height", obj.lineHeightMultiplier, 0.8f..2.2f, "%.2fx".format(obj.lineHeightMultiplier)) { v ->
        onUpdate(false) { it.copy(lineHeightMultiplier = v) }
      }

      Text("Text Color", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.textColor,
        onSelectColor = { c -> onUpdate(true) { it.copy(textColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Text Color", obj.textColor) { c -> onUpdate(true) { it.copy(textColor = c) } } },
      )

      LabeledSlider("Outline Width", obj.textOutlineWidth, 0f..18f, "${obj.textOutlineWidth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(textOutlineWidth = v) }
      }
      if (obj.textOutlineWidth > 0f) {
        Text("Outline Color", style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = obj.textOutlineColor,
          onSelectColor = { c -> onUpdate(true) { it.copy(textOutlineColor = c) } },
          onOpenCustomPicker = { onOpenColorPicker("Outline Color", obj.textOutlineColor) { c -> onUpdate(true) { it.copy(textOutlineColor = c) } } },
        )
      }

      LabeledSlider("Drop Shadow", obj.shadowRadius, 0f..28f, "${obj.shadowRadius.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(shadowRadius = v) }
      }

      Text("Text Box Fill", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = obj.textBgColor,
        includeTransparent = true,
        onSelectColor = { c -> onUpdate(true) { it.copy(textBgColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Text Background", obj.textBgColor) { c -> onUpdate(true) { it.copy(textBgColor = c) } } },
      )
    }

    ObjectType.GROUP -> {
      SectionHeader("Group Container")
      Text("Transforms applied to this group animate all child layers together.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimateInspectorTab(
  state: StudioUiState,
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
  onApplyPreset: (AnimationPreset, Long) -> Unit,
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
  val obj = state.primarySelectedObject
  var presetDurationMs by remember { mutableFloatStateOf(1000f) }

  // 1. Touch-Based Motion Recording Card
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, if (state.recordingState != RecordingState.IDLE) StudioRecordRed else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text("Touch Motion Recording", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (state.recordingState != RecordingState.IDLE) {
          Text(formatTimeMs(state.recordingElapsedMs), color = StudioRecordRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
      }
      Text(
        "Press Record, then drag, pinch-scale, or rotate the selected object directly on the canvas.",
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
            Text("Record Motion", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
        if (obj != null && (obj.track.hasRecordedMotion || obj.track.keyframes.isNotEmpty())) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onReplayRecorded, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Replay", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = onRecordAgain, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Replay, null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Record Again", style = MaterialTheme.typography.labelSmall)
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
            Text("Stop", style = MaterialTheme.typography.labelSmall)
          }
          OutlinedButton(
            onClick = { if (state.recordingState == RecordingState.RECORDING) onPauseRecording() else onResumeRecording() },
            modifier = Modifier.weight(1f),
          ) {
            Icon(if (state.recordingState == RecordingState.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (state.recordingState == RecordingState.RECORDING) "Pause" else "Resume", style = MaterialTheme.typography.labelSmall)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(onClick = onCancelRecording, modifier = Modifier.weight(1f)) {
            Text("Cancel", style = MaterialTheme.typography.labelSmall)
          }
          OutlinedButton(onClick = onRecordAgain, modifier = Modifier.weight(1f)) {
            Text("Restart Rec", style = MaterialTheme.typography.labelSmall)
          }
        }
        // Live Opacity slider during recording!
        val liveOp = state.liveRecordingTransform?.opacity ?: 1f
        LabeledSlider("Live Opacity", liveOp, 0.05f..1f, "${(liveOp * 100).roundToInt()}%") { v ->
          onCaptureLiveOpacity(v)
        }
      }
    }
  }

  if (obj == null) {
    EmptySelectionHint("Select an object to edit keyframes, presets, and motion settings.")
    return
  }

  // 2. Track Post-Recording & Loop Controls
  if (obj.track.keyframes.isNotEmpty()) {
    SectionHeader("Track Timing & Loop", trailing = {
      Text("Clear", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable { onClearTrack(obj.id) })
    })
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      LoopMode.entries.forEach { mode ->
        FilterChip(
          selected = obj.track.loopMode == mode,
          onClick = { onSetLoopMode(obj.id, mode) },
          label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }
    LabeledSlider("Playback Speed", obj.track.speedMultiplier, 0.25f..3f, "%.2fx".format(obj.track.speedMultiplier)) { v ->
      onSetSpeedMultiplier(obj.id, v)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedButton(onClick = { onReverseAnimation(obj.id) }) {
        Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Reverse", style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onScaleAnimationDuration(obj.id, 0.7f) }) {
        Text("Speed Up", style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onScaleAnimationDuration(obj.id, 1.4f) }) {
        Text("Slow Down", style = MaterialTheme.typography.labelSmall)
      }
      OutlinedButton(onClick = { onDuplicateAnimation(obj.id) }) {
        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Duplicate", style = MaterialTheme.typography.labelSmall)
      }
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

  // 3. Manual Keyframes & Easing
  SectionHeader("Manual Keyframes (${formatTimeMs(state.currentTimeMs)})")
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text("Auto-Keyframe on Edit", style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.autoKeyframeEnabled, onCheckedChange = { onToggleAutoKeyframe() })
  }

  Button(
    onClick = onAddManualKeyframe,
    modifier = Modifier.fillMaxWidth().testTag("add_keyframe_button"),
    colors = ButtonDefaults.buttonColors(containerColor = StudioKeyframeAmber, contentColor = Color.Black),
  ) {
    Icon(Icons.Default.Diamond, null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text("Add Keyframe at ${formatTimeMs(state.currentTimeMs)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
  }

  Text("Easing Curve", style = MaterialTheme.typography.labelSmall)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    EasingType.entries.forEach { easing ->
      FilterChip(
        selected = state.selectedEasing == easing,
        onClick = { onSetEasing(easing) },
        label = { Text(easing.label, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  Text("Keyframe Single Property", style = MaterialTheme.typography.labelSmall)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    listOf(
      KeyframeProperty.X,
      KeyframeProperty.Y,
      KeyframeProperty.ROTATION,
      KeyframeProperty.SCALE_X,
      KeyframeProperty.OPACITY,
      KeyframeProperty.WIDTH,
      KeyframeProperty.HEIGHT,
      KeyframeProperty.FILL_COLOR,
    ).forEach { prop ->
      FilterChip(
        selected = false,
        onClick = { onAddPropertyKeyframe(obj.id, prop) },
        label = { Text("+ ${prop.label}", style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  // Keyframes at selected timestamp (or nearest)
  val inspectTime = state.selectedKeyframeTimeMs ?: state.currentTimeMs
  val kfsAtTime = obj.track.keyframes.filter { kotlin.math.abs(it.timeMs - inspectTime) <= 40L }
  if (kfsAtTime.isNotEmpty()) {
    SectionHeader("Keyframes @ ${formatTimeMs(kfsAtTime.first().timeMs)}")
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
            Text(
              text = "${kf.property.label}: ${if (kf.property.isColor) "#%08X".format(kf.colorValue ?: 0) else "%.1f".format(kf.value)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Easing: ${kf.easing.label} (tap to cycle)",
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
            Icon(Icons.Default.Delete, contentDescription = "Delete Keyframe", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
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

  // 5. All 17 Animation Presets
  SectionHeader("Built-in Animation Presets")
  LabeledSlider("Preset Duration", presetDurationMs, 300f..3500f, "%.1fs".format(presetDurationMs / 1000f)) {
    presetDurationMs = it
  }
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    AnimationPreset.entries.forEach { preset ->
      FilterChip(
        selected = false,
        onClick = { onApplyPreset(preset, presetDurationMs.roundToInt().toLong()) },
        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      )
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
) {
  val proj = state.project
  var customW by remember(proj.id, proj.canvasWidth) { mutableStateOf(proj.canvasWidth.toString()) }
  var customH by remember(proj.id, proj.canvasHeight) { mutableStateOf(proj.canvasHeight.toString()) }

  SectionHeader("Canvas Dimensions")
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
        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    OutlinedTextField(
      value = customW,
      onValueChange = { customW = it.filter { ch -> ch.isDigit() }.take(4) },
      label = { Text("Width") },
      singleLine = true,
      modifier = Modifier.weight(1f),
    )
    OutlinedTextField(
      value = customH,
      onValueChange = { customH = it.filter { ch -> ch.isDigit() }.take(4) },
      label = { Text("Height") },
      singleLine = true,
      modifier = Modifier.weight(1f),
    )
    Button(onClick = {
      val w = customW.toIntOrNull() ?: proj.canvasWidth
      val h = customH.toIntOrNull() ?: proj.canvasHeight
      onUpdateSceneDimensions(AspectPreset.CUSTOM, w, h, proj.durationMs, proj.fps)
    }) {
      Text("Set")
    }
  }

  LabeledSlider(
    label = "Timeline Duration",
    value = proj.durationMs / 1000f,
    range = 2f..30f,
    valueText = "%.1fs".format(proj.durationMs / 1000f),
  ) { sec ->
    onUpdateSceneDimensions(proj.aspectPreset, proj.canvasWidth, proj.canvasHeight, (sec * 1000f).roundToInt().toLong(), proj.fps)
  }

  Text("Frame Rate (FPS)", style = MaterialTheme.typography.labelSmall)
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
  SectionHeader("Scene Background")

  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    BackgroundType.entries.forEach { bgType ->
      FilterChip(
        selected = proj.background.type == bgType,
        onClick = { onUpdateBackground { it.copy(type = bgType) } },
        label = { Text(bgType.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  when (proj.background.type) {
    BackgroundType.SOLID -> {
      Text("Background Color", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.solidColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(solidColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Background Color", proj.background.solidColor) { c -> onUpdateBackground { it.copy(solidColor = c) } } },
      )
    }
    BackgroundType.GRADIENT -> {
      Text("Gradient Start", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.gradientStartColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(gradientStartColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Gradient Start", proj.background.gradientStartColor) { c -> onUpdateBackground { it.copy(gradientStartColor = c) } } },
      )
      Text("Gradient End", style = MaterialTheme.typography.labelSmall)
      ColorSwatchRow(
        selectedColor = proj.background.gradientEndColor,
        onSelectColor = { c -> onUpdateBackground { it.copy(gradientEndColor = c) } },
        onOpenCustomPicker = { onOpenColorPicker("Gradient End", proj.background.gradientEndColor) { c -> onUpdateBackground { it.copy(gradientEndColor = c) } } },
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GradientDirection.entries.forEach { dir ->
          FilterChip(
            selected = proj.background.gradientDirection == dir,
            onClick = { onUpdateBackground { it.copy(gradientDirection = dir) } },
            label = { Text(dir.label, style = MaterialTheme.typography.labelSmall) },
          )
        }
      }
    }
    BackgroundType.IMAGE -> {
      Text("Built-in Studio Backdrops", style = MaterialTheme.typography.labelSmall)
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
        Text("Import Custom Background Image", style = MaterialTheme.typography.labelSmall)
      }
      LabeledSlider("Image Opacity", proj.background.imageOpacity, 0.1f..1f, "${(proj.background.imageOpacity * 100).roundToInt()}%") { v ->
        onUpdateBackground { it.copy(imageOpacity = v) }
      }
    }
    BackgroundType.TRANSPARENT -> {
      Text("Transparent canvas exports with alpha channel in Animated GIF.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }

  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  SectionHeader("Grid & Alignment")
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("Show Grid", style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.showGrid, onCheckedChange = onSetShowGrid)
  }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("Snap to Grid", style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.snapToGrid, onCheckedChange = onSetSnapGrid)
  }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("Smart Alignment Guides", style = MaterialTheme.typography.bodySmall)
    Switch(checked = state.snapToGuides, onCheckedChange = onSetSnapGuides)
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
