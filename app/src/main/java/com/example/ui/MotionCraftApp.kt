package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.LocalAppStrings
import com.example.i18n.StringsProvider
import com.example.ui.components.ExportGifDialog
import com.example.ui.components.ExportMcnDialog
import com.example.ui.components.ExportMp4Dialog
import com.example.ui.components.InteractiveCanvas
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.LayersPanel
import com.example.ui.components.McnPasswordPromptDialog
import com.example.ui.components.OnboardingTutorialOverlay
import com.example.ui.components.ProjectHubDialog
import com.example.ui.components.ProjectNameDialog
import com.example.ui.components.PropertiesPanel
import com.example.ui.components.ShapePickerDialog
import com.example.ui.components.StickerPickerDialog
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TextEditorDialog
import com.example.ui.components.TutorialTarget
import com.example.ui.theme.MotionCraftTheme
import com.example.viewmodel.CanvasToolMode
import com.example.viewmodel.StudioViewModel

@Composable
fun MotionCraftApp(viewModel: StudioViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val density = LocalDensity.current

  val resolvedStrings = remember(state.resolvedLanguage) {
    StringsProvider.forLanguage(state.resolvedLanguage)
  }
  val layoutDir = if (state.resolvedLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

  var showProjectHub by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var showSaveAsDialog by remember { mutableStateOf(false) }
  var showShapePicker by remember { mutableStateOf(false) }
  var showStickerPicker by remember { mutableStateOf(false) }
  var showTextEditor by remember { mutableStateOf(false) }
  var showExportMp4 by remember { mutableStateOf(false) }
  var showExportGif by remember { mutableStateOf(false) }
  var showExportMcn by remember { mutableStateOf(false) }
  var pendingMcnPassword by remember { mutableStateOf<String?>(null) }
  var showLanguageDialog by remember { mutableStateOf(false) }

  val tutorialTargetBounds = remember { mutableStateMapOf<TutorialTarget, Rect>() }
  val reportBounds: (TutorialTarget, Rect) -> Unit = remember {
    { target, rect -> tutorialTargetBounds[target] = rect }
  }

  // Zero-permission Photo Picker for PNG, JPG, JPEG, WebP
  val imagePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> uri?.let { viewModel.importMediaObject(it) } },
  )

  val bgImagePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> uri?.let { viewModel.setBackgroundImageFromUri(it) } },
  )

  // Zero-permission Document Picker for animated GIFs (and any image MIME)
  val gifPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = { uri -> uri?.let { viewModel.importMediaObject(it) } },
  )

  // Zero-permission Document Picker for Audio files (MP3, WAV, AAC, M4A, OGG)
  val audioPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = { uri -> uri?.let { viewModel.importAudioFromUri(it) } },
  )

  // Zero-permission Document Picker for Transparent PNG / WebP Custom Stickers
  val customStickerPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = { uri -> uri?.let { viewModel.importCustomStickerFromUri(it) } },
  )

  // SAF Document Launchers for native .mcn binary project files
  val mcnExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    onResult = { uri -> uri?.let { viewModel.exportMcnToUri(it, pendingMcnPassword) } },
  )

  val mcnImportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = { uri -> uri?.let { viewModel.beginImportMcnFromUri(it) } },
  )

  val launchAudioPicker: () -> Unit = {
    audioPicker.launch(arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/aac", "audio/mp4", "audio/ogg", "audio/*"))
  }

  MotionCraftTheme(darkTheme = state.darkTheme) {
    CompositionLocalProvider(
      LocalAppStrings provides resolvedStrings,
      LocalLayoutDirection provides layoutDir,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Surface(
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
          Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Toolbar
            StudioTopBar(
              state = state,
              onOpenProjectHub = { showProjectHub = true },
              onSaveProject = { viewModel.saveCurrentProject(silent = false) },
              onSaveAs = { showSaveAsDialog = true },
              onRenameProject = { showRenameDialog = true },
              onDuplicateProject = { viewModel.duplicateProjectById(state.project.id) },
              onExportMcn = { showExportMcn = true },
              onImportMcn = { mcnImportLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
              onOpenLanguageDialog = { showLanguageDialog = true },
              onReplayTutorial = viewModel::startTutorial,
              onUndo = viewModel::undo,
              onRedo = viewModel::redo,
              onPickImage = {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              onPickGif = {
                gifPicker.launch(arrayOf("image/gif", "image/*"))
              },
              onAddText = { viewModel.addTextObject() },
              onOpenShapePicker = { showShapePicker = true },
              onOpenStickerPicker = { showStickerPicker = true },
              onImportAudio = launchAudioPicker,
              onToggleDrawPathMode = {
                viewModel.setCanvasToolMode(
                  if (state.canvasToolMode == CanvasToolMode.DRAW_PATH) CanvasToolMode.SELECT
                  else CanvasToolMode.DRAW_PATH
                )
              },
              onTogglePanMode = {
                viewModel.setCanvasToolMode(
                  if (state.canvasToolMode == CanvasToolMode.PAN) CanvasToolMode.SELECT
                  else CanvasToolMode.PAN
                )
              },
              onToggleMultiSelect = viewModel::toggleMultiSelectMode,
              onAlign = viewModel::alignSelected,
              onToggleGrid = { viewModel.setGridEnabled(!state.showGrid) },
              onToggleSnapGrid = { viewModel.setSnapToGrid(!state.snapToGrid) },
              onToggleSnapGuides = { viewModel.setSnapToGuides(!state.snapToGuides) },
              onZoomOut = { viewModel.adjustCanvasZoom(0.85f) },
              onZoomIn = { viewModel.adjustCanvasZoom(1.18f) },
              onResetZoom = viewModel::resetCanvasView,
              onToggleLeftPanel = viewModel::toggleLeftPanel,
              onToggleRightPanel = viewModel::toggleRightPanel,
              onToggleTimeline = viewModel::toggleTimeline,
              onToggleTheme = viewModel::toggleDarkTheme,
              onRecordClick = viewModel::startRecording,
              onStopRecordClick = viewModel::stopRecording,
              onPlayPauseClick = viewModel::togglePlayPause,
              onOpenExportMp4 = {
                viewModel.clearExportResult()
                showExportMp4 = true
              },
              onOpenExportGif = {
                viewModel.clearExportResult()
                showExportGif = true
              },
              onReportBounds = reportBounds,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 2. Main Studio Split Workspace (Adaptive for Tablet Landscape & Compact Windows)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
              val isWideWorkspace = maxWidth >= 720.dp
              Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  // Left Layers Panel
                  if (state.showLeftPanel && (isWideWorkspace || !state.showRightPanel)) {
                    LayersPanel(
                      state = state,
                      onSelectObject = viewModel::selectObject,
                      onToggleMultiSelect = viewModel::toggleMultiSelectMode,
                      onToggleVisibility = viewModel::toggleObjectVisibility,
                      onToggleLock = viewModel::toggleObjectLock,
                      onRenameObject = viewModel::renameObject,
                      onDuplicateObject = viewModel::duplicateObjectById,
                      onDeleteObject = viewModel::deleteObjectById,
                      onBringForward = viewModel::bringForward,
                      onSendBackward = viewModel::sendBackward,
                      onBringToFront = viewModel::bringToFront,
                      onSendToBack = viewModel::sendToBack,
                      onGroupSelected = viewModel::groupSelectedObjects,
                      onUngroupSelected = viewModel::ungroupSelected,
                      onQuickAddShape = { showShapePicker = true },
                      onQuickAddText = { viewModel.addTextObject() },
                      onQuickAddSticker = { showStickerPicker = true },
                      onCollapsePanel = viewModel::toggleLeftPanel,
                      onReportBounds = reportBounds,
                      modifier = Modifier.width(if (isWideWorkspace) state.leftPanelWidthDp.dp else 210.dp),
                    )

                    // Draggable resize handle
                    if (isWideWorkspace) {
                      Box(
                        modifier = Modifier
                          .width(6.dp)
                          .fillMaxHeight()
                          .background(MaterialTheme.colorScheme.outlineVariant)
                          .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                              change.consume()
                              val sign = if (layoutDir == LayoutDirection.Rtl) -1f else 1f
                              viewModel.resizeLeftPanel(with(density) { (dragAmount.x * sign).toDp().value })
                            }
                          },
                      )
                    }
                  }

                  // Central Editing Canvas (Keep LTR coordinate space inside canvas regardless of UI locale)
                  Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                      InteractiveCanvas(
                        state = state,
                        renderer = viewModel.renderer,
                        projectDir = viewModel.currentProjectDir(),
                        onSelectObject = viewModel::selectObject,
                        onUpdateObjectDuringDrag = { id, updater -> viewModel.updateObjectById(id, recordUndo = false, updater = updater) },
                        onCommitUndoSnapshot = viewModel::commitSnapshotForDrag,
                        onCaptureRecordingGesture = { x, y, w, h, rot, sx, sy, op ->
                          viewModel.captureLiveRecordingGesture(
                            x = x,
                            y = y,
                            width = w,
                            height = h,
                            rotation = rot,
                            scaleX = sx,
                            scaleY = sy,
                            opacity = op,
                          )
                        },
                        onPausePlayback = viewModel::pausePlayback,
                        onPanCanvas = viewModel::panCanvas,
                        onZoomCanvas = viewModel::adjustCanvasZoom,
                        onAddCustomPathPoint = viewModel::addCustomPathPoint,
                        onFinishCustomPath = viewModel::finishCustomPath,
                        onCancelCustomPath = { viewModel.setCanvasToolMode(CanvasToolMode.SELECT) },
                        onStartRecording = viewModel::startRecording,
                        onStopRecording = viewModel::stopRecording,
                        onPauseRecording = viewModel::pauseRecording,
                        onResumeRecording = viewModel::resumeRecording,
                        onCancelRecording = viewModel::cancelRecording,
                        onAddKeyframe = { viewModel.addManualKeyframeAllProps() },
                        onEditSelectedText = { showTextEditor = true },
                        onToggleCropMode = {
                          viewModel.setCanvasToolMode(
                            if (state.canvasToolMode == CanvasToolMode.CROP) CanvasToolMode.SELECT
                            else CanvasToolMode.CROP
                          )
                        },
                        onDuplicateSelected = viewModel::duplicateSelectedObjects,
                        onDeleteSelected = viewModel::deleteSelectedObjects,
                        onReportBounds = reportBounds,
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                  }

                  // Right Properties & Animation Inspector
                  if (state.showRightPanel) {
                    if (isWideWorkspace) {
                      Box(
                        modifier = Modifier
                          .width(6.dp)
                          .fillMaxHeight()
                          .background(MaterialTheme.colorScheme.outlineVariant)
                          .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                              change.consume()
                              val sign = if (layoutDir == LayoutDirection.Rtl) -1f else 1f
                              viewModel.resizeRightPanel(with(density) { (dragAmount.x * sign).toDp().value })
                            }
                          },
                      )
                    }
                    PropertiesPanel(
                      state = state,
                      onSelectTab = viewModel::setInspectorTab,
                      onCollapsePanel = viewModel::toggleRightPanel,
                      onUpdateSelectedObject = viewModel::updateSelectedObject,
                      onOpenTextEditor = { showTextEditor = true },
                      onToggleCropMode = {
                        viewModel.setCanvasToolMode(
                          if (state.canvasToolMode == CanvasToolMode.CROP) CanvasToolMode.SELECT
                          else CanvasToolMode.CROP
                        )
                      },
                      onOpenShapePicker = { showShapePicker = true },
                      onOpenStickerPicker = { showStickerPicker = true },
                      onStartRecording = viewModel::startRecording,
                      onStopRecording = viewModel::stopRecording,
                      onPauseRecording = viewModel::pauseRecording,
                      onResumeRecording = viewModel::resumeRecording,
                      onCancelRecording = viewModel::cancelRecording,
                      onReplayRecorded = viewModel::replayRecordedAnimation,
                      onRecordAgain = viewModel::recordAgain,
                      onCaptureLiveOpacity = { op -> viewModel.captureLiveRecordingGesture(opacity = op) },
                      onToggleAutoKeyframe = viewModel::toggleAutoKeyframe,
                      onSetEasing = viewModel::setSelectedEasing,
                      onAddManualKeyframe = { viewModel.addManualKeyframeAllProps() },
                      onAddPropertyKeyframe = viewModel::addPropertyKeyframe,
                      onDeleteKeyframe = viewModel::deleteSingleKeyframe,
                      onUpdateKeyframeEasing = viewModel::updateKeyframeEasing,
                      onApplyPreset = viewModel::applyAnimationPreset,
                      onSetLoopMode = viewModel::setObjectLoopMode,
                      onSetSpeedMultiplier = viewModel::setObjectSpeedMultiplier,
                      onReverseAnimation = viewModel::reverseObjectAnimation,
                      onScaleAnimationDuration = viewModel::scaleObjectAnimationDuration,
                      onDuplicateAnimation = viewModel::duplicateObjectAnimation,
                      onClearTrack = viewModel::clearObjectTrack,
                      onUpdateSceneDimensions = viewModel::updateSceneDimensions,
                      onUpdateBackground = viewModel::updateBackground,
                      onPickBackgroundImage = {
                        bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                      },
                      onSetShowGrid = viewModel::setGridEnabled,
                      onSetSnapGrid = viewModel::setSnapToGrid,
                      onSetSnapGuides = viewModel::setSnapToGuides,
                      onSetObjectTimeRange = viewModel::setObjectTimeRange,
                      onAppearAtPlayhead = viewModel::setObjectAppearAtPlayhead,
                      onDisappearAtPlayhead = viewModel::setObjectDisappearAtPlayhead,
                      onSaveCustomPreset = { presetName -> viewModel.saveRecordedMotionAsPreset(presetName) },
                      onApplyCustomPreset = viewModel::applyCustomMotionPreset,
                      onPreviewCustomPreset = viewModel::previewCustomMotionPreset,
                      onAdjustAppliedPresetTiming = viewModel::adjustAppliedPresetTiming,
                      onRenameCustomPreset = viewModel::renameCustomPreset,
                      onDeleteCustomPreset = viewModel::deleteCustomPreset,
                      onSelectLanguage = viewModel::setAppLanguage,
                      onReplayTutorial = viewModel::startTutorial,
                      onReportBounds = reportBounds,
                      modifier = Modifier.width(if (isWideWorkspace) state.rightPanelWidthDp.dp else 245.dp),
                    )
                  }
                }

                // 3. Bottom Resizable & Collapsible Multi-Track Timeline
                if (state.showTimeline) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(6.dp)
                      .background(MaterialTheme.colorScheme.outlineVariant)
                      .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                          change.consume()
                          viewModel.resizeTimeline(with(density) { dragAmount.y.toDp().value })
                        }
                      },
                  )
                  com.example.ui.components.TimelinePanel(
                    state = state,
                    onSeekTo = viewModel::seekTo,
                    onPlayPause = viewModel::togglePlayPause,
                    onStopPlayback = viewModel::stopPlayback,
                    onRestartPlayback = viewModel::restartPlayback,
                    onStepFrame = viewModel::stepFrame,
                    onToggleLoop = viewModel::toggleLoopPlayback,
                    onSetSpeed = viewModel::setPlaybackSpeed,
                    onSetTimelineZoom = viewModel::setTimelineZoom,
                    onStartRecording = viewModel::startRecording,
                    onStopRecording = viewModel::stopRecording,
                    onPauseRecording = viewModel::pauseRecording,
                    onResumeRecording = viewModel::resumeRecording,
                    onCancelRecording = viewModel::cancelRecording,
                    onReplayRecorded = viewModel::replayRecordedAnimation,
                    onRecordAgain = viewModel::recordAgain,
                    onAddKeyframe = { viewModel.addManualKeyframeAllProps() },
                    onSelectObject = { id -> viewModel.selectObject(id, additive = false) },
                    onSelectKeyframeTime = viewModel::selectKeyframeTime,
                    onMoveKeyframesAtTime = viewModel::moveKeyframesAtTime,
                    onDeleteKeyframesAtTime = viewModel::deleteKeyframesAtTime,
                    onToggleInsertAtPlayhead = viewModel::toggleInsertAtPlayhead,
                    onSetObjectTimeRange = viewModel::setObjectTimeRange,
                    onAppearAtPlayhead = viewModel::setObjectAppearAtPlayhead,
                    onDisappearAtPlayhead = viewModel::setObjectDisappearAtPlayhead,
                    onImportAudio = launchAudioPicker,
                    onSelectAudioClip = viewModel::selectAudioClip,
                    onMoveAudioClip = viewModel::moveAudioClip,
                    onTrimAudioClip = viewModel::trimAudioClip,
                    onSetAudioVolume = viewModel::setAudioClipVolume,
                    onToggleAudioMute = viewModel::toggleAudioClipMute,
                    onDeleteAudioClip = viewModel::deleteAudioClip,
                    onCollapseTimeline = viewModel::toggleTimeline,
                    onReportBounds = reportBounds,
                    modifier = Modifier.height(state.timelineHeightDp.dp),
                  )
                } else {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(30.dp)
                      .background(MaterialTheme.colorScheme.surface)
                      .clickable(onClick = viewModel::toggleTimeline)
                      .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      resolvedStrings.showTimelineBar,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          }

          // Modals & Dialogs
          if (showProjectHub) {
            ProjectHubDialog(
              currentProject = state.project,
              recentProjects = state.recentProjects,
              onDismiss = { showProjectHub = false },
              onOpenProject = viewModel::openProject,
              onDuplicateProject = viewModel::duplicateProjectById,
              onDeleteProject = viewModel::deleteProjectById,
              onCreateProject = viewModel::createNewProject,
            )
          }

          if (showRenameDialog) {
            ProjectNameDialog(
              title = resolvedStrings.renameProjectTitle,
              initialName = state.project.name,
              confirmLabel = resolvedStrings.rename,
              onDismiss = { showRenameDialog = false },
              onConfirm = viewModel::renameCurrentProject,
            )
          }

          if (showSaveAsDialog) {
            ProjectNameDialog(
              title = resolvedStrings.saveProjectAsTitle,
              initialName = "${state.project.name} v2",
              confirmLabel = resolvedStrings.saveCopyBtn,
              onDismiss = { showSaveAsDialog = false },
              onConfirm = viewModel::saveProjectAs,
            )
          }

          if (showShapePicker) {
            ShapePickerDialog(
              onDismiss = { showShapePicker = false },
              onSelectShape = { kind -> viewModel.addShapeObject(kind) },
            )
          }

          if (showStickerPicker) {
            StickerPickerDialog(
              customStickers = state.customStickers,
              customStickersDir = viewModel.repository.customStickersDir,
              onDismiss = { showStickerPicker = false },
              onSelectSticker = { kind -> viewModel.addStickerObject(kind) },
              onSelectCustomSticker = { sticker -> viewModel.addCustomStickerToScene(sticker) },
              onImportCustomSticker = { customStickerPicker.launch(arrayOf("image/png", "image/webp")) },
              onRenameCustomSticker = viewModel::renameCustomSticker,
              onDeleteCustomSticker = viewModel::deleteCustomSticker,
            )
          }

          if (showTextEditor) {
            val selText = state.primarySelectedObject?.takeIf { it.type == com.example.model.ObjectType.TEXT }?.text ?: ""
            TextEditorDialog(
              initialText = selText,
              onDismiss = { showTextEditor = false },
              onConfirm = { newTxt ->
                viewModel.updateSelectedObject(true) {
                  it.copy(text = newTxt, name = newTxt.take(18).ifBlank { "Text" })
                }
              },
            )
          }

          if (showExportMp4) {
            ExportMp4Dialog(
              project = state.project,
              exporter = viewModel.exporter,
              exportState = state.exportState,
              onStartExport = viewModel::exportMp4,
              onCancelExport = viewModel::cancelExport,
              onShareUri = { uri, mime ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = mime
                  putExtra(Intent.EXTRA_STREAM, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, resolvedStrings.shareOpenFile))
              },
              onDismiss = {
                viewModel.clearExportResult()
                showExportMp4 = false
              },
            )
          }

          if (showExportGif) {
            ExportGifDialog(
              project = state.project,
              exporter = viewModel.exporter,
              exportState = state.exportState,
              onStartExport = viewModel::exportGif,
              onCancelExport = viewModel::cancelExport,
              onShareUri = { uri, mime ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = mime
                  putExtra(Intent.EXTRA_STREAM, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, resolvedStrings.shareOpenFile))
              },
              onDismiss = {
                viewModel.clearExportResult()
                showExportGif = false
              },
            )
          }

          if (showExportMcn) {
            ExportMcnDialog(
              projectName = state.project.name,
              onDismiss = { showExportMcn = false },
              onConfirm = { password ->
                pendingMcnPassword = password
                val cleanName = state.project.name.replace(Regex("[^a-zA-Z0-9._-]+"), "_").ifBlank { "project" }
                mcnExportLauncher.launch("$cleanName.mcn")
              },
            )
          }

          if (state.pendingEncryptedMcnUri != null) {
            McnPasswordPromptDialog(
              errorMessage = state.mcnPasswordError,
              onDismiss = viewModel::dismissMcnPasswordPrompt,
              onSubmit = viewModel::submitMcnImportPassword,
            )
          }

          if (showLanguageDialog) {
            LanguagePickerDialog(
              currentPref = state.appLanguagePref,
              resolvedLanguage = state.resolvedLanguage,
              onDismiss = { showLanguageDialog = false },
              onSelectLanguage = viewModel::setAppLanguage,
            )
          }
        }

        // First-Launch / Replayable Onboarding Spotlight Tutorial (Root coordinates match boundsInRoot())
        if (state.showTutorial) {
          OnboardingTutorialOverlay(
            currentStep = state.currentTutorialStep,
            targetBounds = tutorialTargetBounds,
            onStepChange = viewModel::setTutorialStep,
            onDismiss = viewModel::completeTutorial,
          )
        }
      }
    }
  }
}
