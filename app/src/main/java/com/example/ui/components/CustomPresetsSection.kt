package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.CustomMotionPreset
import com.example.model.SceneObject
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioRecordRed
import kotlin.math.roundToInt

@Composable
fun CustomPresetsLibrarySection(
  obj: SceneObject,
  customPresets: List<CustomMotionPreset>,
  onSaveAsPreset: (String) -> Unit,
  onApplyPreset: (CustomMotionPreset, Long, Float) -> Unit,
  onPreviewPreset: (CustomMotionPreset) -> Unit,
  onAdjustAppliedTiming: (String, Long, Float) -> Unit,
  onRenamePreset: (String, String) -> Unit,
  onDeletePreset: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var showSaveDialog by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<CustomMotionPreset?>(null) }

  SectionHeader("${strings.customMotionLibrary} (${customPresets.size})")

  if (obj.track.keyframes.isNotEmpty()) {
    OutlinedButton(
      onClick = { showSaveDialog = true },
      modifier = Modifier.fillMaxWidth().testTag("save_custom_preset_button"),
    ) {
      Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(strings.saveMotionAsPreset, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
  }

  // Post-apply duration & playback speed controls when object has an applied preset or recorded track
  if (obj.appliedCustomPresetId != null || obj.track.hasRecordedMotion) {
    val activeDur = (obj.appliedPresetDurationMs ?: (obj.track.recordedEndMs - obj.track.recordedStartMs).takeIf { it > 0L } ?: 1200L)
      .coerceIn(300L, 12000L)
    var durSlider by remember(obj.id, activeDur) { mutableFloatStateOf(activeDur.toFloat()) }
    var speedSlider by remember(obj.id, obj.track.speedMultiplier) { mutableFloatStateOf(obj.track.speedMultiplier) }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(strings.presetDurationSpeed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(strings.durationLabel, style = MaterialTheme.typography.bodySmall)
          Text("%.2fs".format(durSlider / 1000f), style = MaterialTheme.typography.labelSmall)
        }
        Slider(
          value = durSlider,
          onValueChange = { v ->
            durSlider = v
            onAdjustAppliedTiming(obj.id, v.roundToInt().toLong(), speedSlider)
          },
          valueRange = 300f..10000f,
          modifier = Modifier.height(28.dp),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(strings.speedLabel, style = MaterialTheme.typography.bodySmall)
          Text("%.2fx".format(speedSlider), style = MaterialTheme.typography.labelSmall)
        }
        Slider(
          value = speedSlider,
          onValueChange = { v ->
            speedSlider = v
            onAdjustAppliedTiming(obj.id, durSlider.roundToInt().toLong(), v)
          },
          valueRange = 0.25f..3f,
          modifier = Modifier.height(28.dp),
        )
      }
    }
  }

  if (customPresets.isEmpty()) {
    Text(
      strings.customPresetsEmptyHint,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      customPresets.forEach { preset ->
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
        ) {
          Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              // Mini recorded motion path preview canvas
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
              ) {
                Canvas(modifier = Modifier.size(38.dp)) {
                  val pts = preset.previewPath
                  if (pts.size >= 2) {
                    val p = Path()
                    pts.forEachIndexed { i, np ->
                      val px = np.x * size.width
                      val py = np.y * size.height
                      if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    drawPath(p, color = StudioCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))
                    drawCircle(
                      color = StudioRecordRed,
                      radius = 4f,
                      center = Offset(pts.first().x * size.width, pts.first().y * size.height),
                    )
                  } else {
                    drawCircle(color = StudioCyan, radius = 6f)
                  }
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("%.1fs • %d keyframes".format(preset.durationMs / 1000f, preset.relativeKeyframes.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              IconButton(onClick = { renameTarget = preset }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Edit, contentDescription = strings.rename, modifier = Modifier.size(15.dp))
              }
              IconButton(onClick = { onDeletePreset(preset.id) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.delete, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(onClick = { onPreviewPreset(preset) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.previewBtn, style = MaterialTheme.typography.labelSmall)
              }
              Button(
                onClick = { onApplyPreset(preset, preset.durationMs, 1f) },
                modifier = Modifier.weight(1f),
              ) {
                Text(strings.apply, style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    var presetName by remember { mutableStateOf("${obj.name} Motion") }
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      title = { Text(strings.saveCustomPresetTitle) },
      text = {
        OutlinedTextField(
          value = presetName,
          onValueChange = { presetName = it },
          label = { Text(strings.presetNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          onSaveAsPreset(presetName)
          showSaveDialog = false
        }) { Text(strings.savePresetBtn) }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) { Text(strings.cancel) }
      },
    )
  }

  renameTarget?.let { target ->
    var draft by remember(target.id) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text(strings.renamePresetTitle) },
      text = {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          label = { Text(strings.presetNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          onRenamePreset(target.id, draft)
          renameTarget = null
        }) { Text(strings.save) }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
      },
    )
  }
}
