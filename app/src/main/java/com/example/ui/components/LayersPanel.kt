package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.ui.theme.StudioKeyframeAmber
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.StudioUiState

@Composable
fun LayersPanel(
  state: StudioUiState,
  onSelectObject: (String, Boolean) -> Unit,
  onToggleMultiSelect: () -> Unit,
  onToggleVisibility: (String) -> Unit,
  onToggleLock: (String) -> Unit,
  onRenameObject: (String, String) -> Unit,
  onDuplicateObject: (String) -> Unit,
  onDeleteObject: (String) -> Unit,
  onBringForward: (String) -> Unit,
  onSendBackward: (String) -> Unit,
  onBringToFront: (String) -> Unit,
  onSendToBack: (String) -> Unit,
  onGroupSelected: () -> Unit,
  onUngroupSelected: () -> Unit,
  onQuickAddShape: () -> Unit,
  onQuickAddText: () -> Unit,
  onQuickAddSticker: () -> Unit,
  onCollapsePanel: () -> Unit,
  onReportBounds: (TutorialTarget, Rect) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var renameTarget by remember { mutableStateOf<SceneObject?>(null) }
  var showAddMenu by remember { mutableStateOf(false) }

  // Top-most Z-order first in list
  val orderedObjects = remember(state.project.objects) {
    state.project.objects.sortedByDescending { it.zIndex }
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = modifier
      .fillMaxHeight()
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.LAYERS_PANEL, coords.boundsInRoot()) },
  ) {
    Column(modifier = Modifier.fillMaxHeight()) {
      // Panel Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
          Text(strings.layersTitle, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${state.project.objects.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box {
            IconButton(
              onClick = { showAddMenu = true },
              modifier = Modifier.testTag("layers_add_button").size(36.dp),
            ) {
              Icon(Icons.Default.Add, contentDescription = "Add Layer", modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }) {
              DropdownMenuItem(text = { Text(strings.addTextLayer) }, leadingIcon = { Icon(Icons.Default.TextFields, null) }, onClick = { showAddMenu = false; onQuickAddText() })
              DropdownMenuItem(text = { Text(strings.addShapeLayer) }, leadingIcon = { Icon(Icons.Default.Category, null) }, onClick = { showAddMenu = false; onQuickAddShape() })
              DropdownMenuItem(text = { Text(strings.addStickerLayer) }, leadingIcon = { Icon(Icons.Default.AutoAwesome, null) }, onClick = { showAddMenu = false; onQuickAddSticker() })
            }
          }
          IconButton(onClick = onCollapsePanel, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ChevronLeft, contentDescription = strings.toggleLayersDesc, modifier = Modifier.size(20.dp))
          }
        }
      }

      // Multi-select & Group Actions Strip
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val multi = state.multiSelectMode
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (multi) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onToggleMultiSelect)
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            if (multi) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = strings.multiShort,
            modifier = Modifier.size(15.dp),
            tint = if (multi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(strings.multiShort, style = MaterialTheme.typography.labelSmall)
        }

        val canGroup = state.selectedObjects.count { it.type != ObjectType.GROUP } >= 2
        val canUngroup = state.selectedObjects.any { it.type == ObjectType.GROUP }
        if (canGroup) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.secondaryContainer)
              .clickable(onClick = onGroupSelected)
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Default.GroupWork, contentDescription = strings.groupShort, modifier = Modifier.size(15.dp))
            Text(strings.groupShort, style = MaterialTheme.typography.labelSmall)
          }
        }
        if (canUngroup) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.secondaryContainer)
              .clickable(onClick = onUngroupSelected)
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.ungroupShort, style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (orderedObjects.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(20.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
            Text(strings.noLayersTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              strings.noLayersSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          items(orderedObjects, key = { it.id }) { obj ->
            val isSelected = obj.id in state.selectedObjectIds
            LayerRowItem(
              obj = obj,
              projectDurationMs = state.project.durationMs,
              isSelected = isSelected,
              isChild = obj.parentGroupId != null,
              onSelect = { onSelectObject(obj.id, state.multiSelectMode) },
              onToggleVisibility = { onToggleVisibility(obj.id) },
              onToggleLock = { onToggleLock(obj.id) },
              onRename = { renameTarget = obj },
              onDuplicate = { onDuplicateObject(obj.id) },
              onDelete = { onDeleteObject(obj.id) },
              onMoveUp = { onBringForward(obj.id) },
              onMoveDown = { onSendBackward(obj.id) },
              onBringToFront = { onBringToFront(obj.id) },
              onSendToBack = { onSendToBack(obj.id) },
            )
          }
        }
      }

      // Quick Z-order footer for primary selected layer
      state.primarySelectedObject?.let { sel ->
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { onBringForward(sel.id) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ArrowUpward, contentDescription = strings.bringForward, modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { onSendBackward(sel.id) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ArrowDownward, contentDescription = strings.sendBackward, modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { onDuplicateObject(sel.id) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = strings.duplicate, modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { onDeleteObject(sel.id) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    var draft by remember(target.id) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text(strings.renameLayerTitle) },
      text = {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          singleLine = true,
          label = { Text(strings.layerNameLabel) },
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onRenameObject(target.id, draft)
          renameTarget = null
        }) { Text(strings.save) }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
      },
    )
  }
}

@Composable
private fun LayerRowItem(
  obj: SceneObject,
  projectDurationMs: Long,
  isSelected: Boolean,
  isChild: Boolean,
  onSelect: () -> Unit,
  onToggleVisibility: () -> Unit,
  onToggleLock: () -> Unit,
  onRename: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onBringToFront: () -> Unit,
  onSendToBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var showMenu by remember { mutableStateOf(false) }

  val typeIcon = when (obj.type) {
    ObjectType.IMAGE -> Icons.Default.Image
    ObjectType.GIF -> Icons.Default.GifBox
    ObjectType.TEXT -> Icons.Default.TextFields
    ObjectType.SHAPE -> Icons.Default.Category
    ObjectType.STICKER -> Icons.Default.AutoAwesome
    ObjectType.GROUP -> Icons.Default.Folder
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = if (isChild) 18.dp else 6.dp, end = 6.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(
        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      )
      .border(
        width = if (isSelected) 1.5.dp else 0.5.dp,
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
      )
      .clickable(onClick = onSelect)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = typeIcon,
      contentDescription = obj.type.name,
      modifier = Modifier.size(16.dp),
      tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.width(7.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = obj.name,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = if (obj.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
      )
      val hasSpan = obj.startTimeMs > 0L || obj.endTimeMs != null
      if (obj.track.keyframes.isNotEmpty() || obj.track.hasRecordedMotion || hasSpan) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          if (obj.track.keyframes.isNotEmpty() || obj.track.hasRecordedMotion) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (obj.track.hasRecordedMotion) StudioRecordRed else StudioKeyframeAmber)
            )
            Text(
              text = if (obj.track.hasRecordedMotion) strings.recordedBadge else "${obj.track.keyframes.map { it.timeMs }.distinct().size} ${strings.kfShort}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (hasSpan) {
            val effEnd = obj.effectiveEndTimeMs(projectDurationMs)
            Text(
              text = "${"%.1f".format(obj.startTimeMs / 1000f)}–${"%.1f".format(effEnd / 1000f)}s",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    IconButton(onClick = onToggleVisibility, modifier = Modifier.size(30.dp)) {
      Icon(
        imageVector = if (obj.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
        contentDescription = obj.name,
        modifier = Modifier.size(15.dp),
        tint = if (obj.visible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
      )
    }
    IconButton(onClick = onToggleLock, modifier = Modifier.size(30.dp)) {
      Icon(
        imageVector = if (obj.locked) Icons.Default.Lock else Icons.Default.LockOpen,
        contentDescription = obj.name,
        modifier = Modifier.size(15.dp),
        tint = if (obj.locked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
      )
    }

    Box {
      IconButton(onClick = { showMenu = true }, modifier = Modifier.size(30.dp)) {
        Icon(Icons.Default.MoreVert, contentDescription = obj.name, modifier = Modifier.size(16.dp))
      }
      DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        DropdownMenuItem(text = { Text(strings.rename) }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { showMenu = false; onRename() })
        DropdownMenuItem(text = { Text(strings.duplicate) }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = { showMenu = false; onDuplicate() })
        HorizontalDivider()
        DropdownMenuItem(text = { Text(strings.bringForward) }, onClick = { showMenu = false; onMoveUp() })
        DropdownMenuItem(text = { Text(strings.sendBackward) }, onClick = { showMenu = false; onMoveDown() })
        DropdownMenuItem(text = { Text(strings.bringToFront) }, onClick = { showMenu = false; onBringToFront() })
        DropdownMenuItem(text = { Text(strings.sendToBack) }, onClick = { showMenu = false; onSendToBack() })
        HorizontalDivider()
        DropdownMenuItem(
          text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
          leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
          onClick = { showMenu = false; onDelete() },
        )
      }
    }
  }
}
