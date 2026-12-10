package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.AlignHorizontalLeft
import androidx.compose.material.icons.filled.AlignHorizontalRight
import androidx.compose.material.icons.filled.AlignVerticalBottom
import androidx.compose.material.icons.filled.AlignVerticalCenter
import androidx.compose.material.icons.filled.AlignVerticalTop
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.AlignAction
import com.example.viewmodel.CanvasToolMode
import com.example.viewmodel.RecordingState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.formatTimeMs

@Composable
fun StudioTopBar(
  state: StudioUiState,
  onOpenProjectHub: () -> Unit,
  onSaveProject: () -> Unit,
  onSaveAs: () -> Unit,
  onRenameProject: () -> Unit,
  onDuplicateProject: () -> Unit,
  onExportMcn: () -> Unit,
  onImportMcn: () -> Unit,
  onOpenLanguageDialog: () -> Unit,
  onReplayTutorial: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onPickImage: () -> Unit,
  onPickGif: () -> Unit,
  onAddText: () -> Unit,
  onOpenShapePicker: () -> Unit,
  onOpenStickerPicker: () -> Unit,
  onImportAudio: () -> Unit,
  onToggleDrawPathMode: () -> Unit,
  onTogglePanMode: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onAlign: (AlignAction) -> Unit,
  onToggleGrid: () -> Unit,
  onToggleSnapGrid: () -> Unit,
  onToggleSnapGuides: () -> Unit,
  onZoomOut: () -> Unit,
  onZoomIn: () -> Unit,
  onResetZoom: () -> Unit,
  onToggleLeftPanel: () -> Unit,
  onToggleRightPanel: () -> Unit,
  onToggleTimeline: () -> Unit,
  onToggleTheme: () -> Unit,
  onRecordClick: () -> Unit,
  onStopRecordClick: () -> Unit,
  onPlayPauseClick: () -> Unit,
  onOpenExportMp4: () -> Unit,
  onOpenExportGif: () -> Unit,
  onReportBounds: (TutorialTarget, Rect) -> Unit = { _, _ -> },
) {
  val strings = LocalAppStrings.current
  var showFileMenu by remember { mutableStateOf(false) }
  var showAlignMenu by remember { mutableStateOf(false) }
  var showExportMenu by remember { mutableStateOf(false) }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 3.dp,
    modifier = Modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.TOP_TOOLBAR, coords.boundsInRoot()) },
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(58.dp)
        .padding(horizontal = 10.dp)
        .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Brand + Project Menu
      Box {
        Row(
          modifier = Modifier
            .testTag("project_menu_button")
            .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.PROJECT_SAVE_MENU, coords.boundsInRoot()) }
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable { showFileMenu = true }
            .padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.MovieCreation, contentDescription = strings.appName, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
          }
          Text(
            text = state.project.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(126.dp),
          )
          Icon(Icons.Default.FolderOpen, contentDescription = strings.projectsHubMenu, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        DropdownMenu(expanded = showFileMenu, onDismissRequest = { showFileMenu = false }) {
          DropdownMenuItem(
            text = { Text(strings.projectsHubMenu) },
            leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
            onClick = { showFileMenu = false; onOpenProjectHub() },
          )
          DropdownMenuItem(
            text = { Text(strings.saveProject) },
            leadingIcon = { Icon(Icons.Default.Save, null) },
            onClick = { showFileMenu = false; onSaveProject() },
          )
          DropdownMenuItem(
            text = { Text(strings.saveAsCopy) },
            onClick = { showFileMenu = false; onSaveAs() },
          )
          DropdownMenuItem(
            text = { Text(strings.renameProject) },
            onClick = { showFileMenu = false; onRenameProject() },
          )
          DropdownMenuItem(
            text = { Text(strings.duplicateProject) },
            onClick = { showFileMenu = false; onDuplicateProject() },
          )
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(strings.exportMcnMenu) },
            leadingIcon = { Icon(Icons.Default.Archive, null) },
            modifier = Modifier.testTag("export_mcn_menu_item"),
            onClick = { showFileMenu = false; onExportMcn() },
          )
          DropdownMenuItem(
            text = { Text(strings.importMcnMenu) },
            leadingIcon = { Icon(Icons.Default.FileOpen, null) },
            modifier = Modifier.testTag("import_mcn_menu_item"),
            onClick = { showFileMenu = false; onImportMcn() },
          )
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text("${strings.languageSettingsMenu} (${state.resolvedLanguage.nativeName})") },
            leadingIcon = { Icon(Icons.Default.Language, null) },
            modifier = Modifier.testTag("language_menu_item"),
            onClick = { showFileMenu = false; onOpenLanguageDialog() },
          )
          DropdownMenuItem(
            text = { Text(strings.replayTutorialMenu) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, null) },
            modifier = Modifier.testTag("tutorial_menu_item"),
            onClick = { showFileMenu = false; onReplayTutorial() },
          )
        }
      }

      ToolbarIconBtn(
        icon = Icons.AutoMirrored.Filled.Undo,
        contentDescription = strings.undo,
        enabled = state.canUndo,
        tag = "undo_button",
        onClick = onUndo,
      )
      ToolbarIconBtn(
        icon = Icons.AutoMirrored.Filled.Redo,
        contentDescription = strings.redo,
        enabled = state.canRedo,
        tag = "redo_button",
        onClick = onRedo,
      )

      VerticalDivider(modifier = Modifier.height(28.dp))

      // Insert Objects Strip
      ToolbarLabelBtn(icon = Icons.Default.AddPhotoAlternate, label = strings.imageBtn, tag = "add_image_button", onClick = onPickImage)
      ToolbarLabelBtn(icon = Icons.Default.GifBox, label = strings.gifBtn, tag = "add_gif_button", onClick = onPickGif)
      ToolbarLabelBtn(icon = Icons.Default.TextFields, label = strings.textBtn, tag = "add_text_button", onClick = onAddText)
      ToolbarLabelBtn(icon = Icons.Default.Category, label = strings.shapeBtn, tag = "add_shape_button", onClick = onOpenShapePicker)
      ToolbarLabelBtn(icon = Icons.Default.AutoAwesome, label = strings.stickerBtn, tag = "add_sticker_button", onClick = onOpenStickerPicker)
      ToolbarLabelBtn(icon = Icons.Default.MusicNote, label = strings.audioBtn, tag = "add_audio_button", onClick = onImportAudio)
      ToolbarLabelBtn(
        icon = Icons.Default.Draw,
        label = strings.drawBtn,
        active = state.canvasToolMode == CanvasToolMode.DRAW_PATH,
        tag = "draw_path_button",
        onClick = onToggleDrawPathMode,
      )

      VerticalDivider(modifier = Modifier.height(28.dp))

      // Canvas Tools, Align & Snap
      ToolbarIconBtn(
        icon = Icons.Default.OpenWith,
        contentDescription = strings.panCanvasDesc,
        active = state.canvasToolMode == CanvasToolMode.PAN,
        tag = "pan_tool_button",
        onClick = onTogglePanMode,
      )
      ToolbarIconBtn(
        icon = Icons.Default.SelectAll,
        contentDescription = strings.multiSelectDesc,
        active = state.multiSelectMode,
        tag = "multi_select_button",
        onClick = onToggleMultiSelect,
      )

      Box {
        ToolbarLabelBtn(
          icon = Icons.Default.AlignHorizontalCenter,
          label = strings.alignBtn,
          tag = "align_menu_button",
          onClick = { showAlignMenu = true },
        )
        DropdownMenu(expanded = showAlignMenu, onDismissRequest = { showAlignMenu = false }) {
          DropdownMenuItem(text = { Text(strings.alignLeft) }, leadingIcon = { Icon(Icons.Default.AlignHorizontalLeft, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.LEFT) })
          DropdownMenuItem(text = { Text(strings.centerHorizontally) }, leadingIcon = { Icon(Icons.Default.AlignHorizontalCenter, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.CENTER_H) })
          DropdownMenuItem(text = { Text(strings.alignRight) }, leadingIcon = { Icon(Icons.Default.AlignHorizontalRight, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.RIGHT) })
          HorizontalDivider()
          DropdownMenuItem(text = { Text(strings.alignTop) }, leadingIcon = { Icon(Icons.Default.AlignVerticalTop, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.TOP) })
          DropdownMenuItem(text = { Text(strings.centerVertically) }, leadingIcon = { Icon(Icons.Default.AlignVerticalCenter, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.MIDDLE_V) })
          DropdownMenuItem(text = { Text(strings.alignBottom) }, leadingIcon = { Icon(Icons.Default.AlignVerticalBottom, null) }, onClick = { showAlignMenu = false; onAlign(AlignAction.BOTTOM) })
          HorizontalDivider()
          DropdownMenuItem(text = { Text(strings.distributeH) }, onClick = { showAlignMenu = false; onAlign(AlignAction.DISTRIBUTE_H) })
          DropdownMenuItem(text = { Text(strings.distributeV) }, onClick = { showAlignMenu = false; onAlign(AlignAction.DISTRIBUTE_V) })
          HorizontalDivider()
          DropdownMenuItem(text = { Text(if (state.showGrid) "✓ ${strings.showGrid}" else strings.showGrid) }, onClick = { onToggleGrid() })
          DropdownMenuItem(text = { Text(if (state.snapToGrid) "✓ ${strings.snapToGrid}" else strings.snapToGrid) }, onClick = { onToggleSnapGrid() })
          DropdownMenuItem(text = { Text(if (state.snapToGuides) "✓ ${strings.smartGuides}" else strings.smartGuides) }, onClick = { onToggleSnapGuides() })
        }
      }

      ToolbarIconBtn(
        icon = Icons.Default.GridOn,
        contentDescription = strings.toggleGridDesc,
        active = state.showGrid,
        tag = "grid_toggle_button",
        onClick = onToggleGrid,
      )

      // Zoom pill
      Row(
        modifier = Modifier
          .height(38.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onZoomOut, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.ZoomOut, contentDescription = strings.zoomOutDesc, modifier = Modifier.size(16.dp))
        }
        Text(
          text = "${(state.canvasZoom * 100).toInt()}%",
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier
            .clickable(onClick = onResetZoom)
            .padding(horizontal = 4.dp),
        )
        IconButton(onClick = onZoomIn, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.ZoomIn, contentDescription = strings.zoomInDesc, modifier = Modifier.size(16.dp))
        }
      }

      VerticalDivider(modifier = Modifier.height(28.dp))

      // Prominent Recording & Playback Cluster
      val isRec = state.recordingState != RecordingState.IDLE
      val recBg by animateColorAsState(
        targetValue = if (isRec) StudioRecordRed else Color(0xFF3B1522),
        label = "recColor",
      )
      Row(
        modifier = Modifier
          .testTag("top_record_button")
          .height(40.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(if (isRec) recBg else MaterialTheme.colorScheme.tertiaryContainer)
          .border(1.5.dp, StudioRecordRed, RoundedCornerShape(20.dp))
          .clickable { if (isRec) onStopRecordClick() else onRecordClick() }
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (isRec) Color.White else StudioRecordRed)
        )
        Text(
          text = if (isRec) "${strings.stopBtn} ${formatTimeMs(state.recordingElapsedMs)}" else strings.recordBtn,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = if (isRec) Color.White else MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }

      Button(
        onClick = onPlayPauseClick,
        modifier = Modifier
          .testTag("top_play_button")
          .height(40.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (state.isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
          contentColor = if (state.isPlaying) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimaryContainer,
        ),
      ) {
        Icon(
          imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (state.isPlaying) strings.pauseBtn else strings.playBtn,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(if (state.isPlaying) strings.pauseBtn else strings.playBtn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
      }

      VerticalDivider(modifier = Modifier.height(28.dp))

      // Panel & Theme Toggles
      ToolbarIconBtn(Icons.Default.Layers, strings.toggleLayersDesc, state.showLeftPanel, tag = "toggle_layers_button", onClick = onToggleLeftPanel)
      ToolbarIconBtn(Icons.Default.Tune, strings.toggleInspectorDesc, state.showRightPanel, tag = "toggle_inspector_button", onClick = onToggleRightPanel)
      ToolbarIconBtn(Icons.Default.ViewTimeline, strings.toggleTimelineDesc, state.showTimeline, tag = "toggle_timeline_button", onClick = onToggleTimeline)
      ToolbarIconBtn(
        icon = if (state.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
        contentDescription = strings.switchThemeDesc,
        tag = "theme_toggle_button",
        onClick = onToggleTheme,
      )

      // Export MP4 / GIF
      Box {
        Button(
          onClick = { showExportMenu = true },
          modifier = Modifier
            .testTag("export_menu_button")
            .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.EXPORT_BUTTON, coords.boundsInRoot()) }
            .height(40.dp),
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) {
          Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings.exportBtn, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
        }
        DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
          DropdownMenuItem(
            text = { Text(strings.exportMp4Menu) },
            leadingIcon = { Icon(Icons.Default.MovieCreation, null) },
            onClick = { showExportMenu = false; onOpenExportMp4() },
          )
          DropdownMenuItem(
            text = { Text(strings.exportGifMenu) },
            leadingIcon = { Icon(Icons.Default.GifBox, null) },
            onClick = { showExportMenu = false; onOpenExportGif() },
          )
        }
      }
    }
  }
}

@Composable
private fun ToolbarIconBtn(
  icon: ImageVector,
  contentDescription: String,
  active: Boolean = false,
  enabled: Boolean = true,
  tag: String,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .testTag(tag)
      .size(40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      modifier = Modifier.size(20.dp),
      tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
      },
    )
  }
}

@Composable
private fun ToolbarLabelBtn(
  icon: ImageVector,
  label: String,
  active: Boolean = false,
  tag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .testTag(tag)
      .height(40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      modifier = Modifier.size(17.dp),
      tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
  }
}
