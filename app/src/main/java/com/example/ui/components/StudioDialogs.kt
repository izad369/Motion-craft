package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ExportResult
import com.example.engine.GifExportConfig
import com.example.engine.MediaExporter
import com.example.engine.Mp4ExportConfig
import com.example.engine.StickerRenderer
import com.example.model.AspectPreset
import com.example.model.CustomSticker
import com.example.model.ProjectSummary
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.ui.theme.StudioSuccessGreen
import com.example.ui.theme.StudioWarningOrange
import com.example.viewmodel.ExportUiState
import com.example.viewmodel.formatTimeMs
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectHubDialog(
  currentProject: SceneProject,
  recentProjects: List<ProjectSummary>,
  onDismiss: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onCreateProject: (name: String, preset: AspectPreset, w: Int, h: Int, durMs: Long, fps: Int, starter: Boolean) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var newName by remember { mutableStateOf("My Animation") }
  var newPreset by remember { mutableStateOf(AspectPreset.LANDSCAPE_16_9) }
  var widthText by remember { mutableStateOf("1280") }
  var heightText by remember { mutableStateOf("720") }
  var durationSec by remember { mutableStateOf("6") }
  var fps by remember { mutableIntStateOf(30) }
  var useStarter by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Projects Hub", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier
          .width(560.dp)
          .heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Recent Projects (${recentProjects.size})") })
          Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Create New Project") })
        }

        if (selectedTab == 0) {
          if (recentProjects.isEmpty()) {
            Text("No saved projects yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            LazyVerticalGrid(
              columns = GridCells.Fixed(2),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              items(recentProjects, key = { it.id }) { item ->
                val isCurrent = item.id == currentProject.id
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier
                    .border(
                      width = if (isCurrent) 2.dp else 1.dp,
                      color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                      shape = RoundedCornerShape(12.dp),
                    )
                    .clickable {
                      onOpenProject(item.id)
                      onDismiss()
                    },
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val thumbBmp = remember(item.thumbnailFileName, item.updatedAt) {
                      item.thumbnailFileName?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                    }
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A)),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (thumbBmp != null) {
                        Image(
                          bitmap = thumbBmp.asImageBitmap(),
                          contentDescription = item.name,
                          contentScale = ContentScale.Fit,
                          modifier = Modifier.fillMaxWidth().height(92.dp),
                        )
                      } else {
                        Text("${item.canvasWidth}x${item.canvasHeight}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                      }
                    }
                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        "${item.canvasWidth}x${item.canvasHeight} • ${item.durationMs / 1000}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Row {
                        IconButton(onClick = { onDuplicateProject(item.id) }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.ContentCopy, "Duplicate", modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { onDeleteProject(item.id) }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.Delete, "Delete", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          Column(
            modifier = Modifier
              .weight(1f)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = newName,
              onValueChange = { newName = it },
              label = { Text("Project Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Text("Aspect Ratio Preset", style = MaterialTheme.typography.labelSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              AspectPreset.entries.forEach { p ->
                FilterChip(
                  selected = newPreset == p,
                  onClick = {
                    newPreset = p
                    if (p != AspectPreset.CUSTOM) {
                      widthText = p.defaultWidth.toString()
                      heightText = p.defaultHeight.toString()
                    }
                  },
                  label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = widthText,
                onValueChange = { widthText = it.filter(Char::isDigit).take(4); newPreset = AspectPreset.CUSTOM },
                label = { Text("Width (px)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit).take(4); newPreset = AspectPreset.CUSTOM },
                label = { Text("Height (px)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = durationSec,
                onValueChange = { durationSec = it.filter(Char::isDigit).take(3) },
                label = { Text("Sec") },
                singleLine = true,
                modifier = Modifier.width(80.dp),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Text("FPS:", style = MaterialTheme.typography.labelSmall)
              listOf(24, 30, 60).forEach { f ->
                FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f") })
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { useStarter = !useStarter }) {
              Checkbox(checked = useStarter, onCheckedChange = { useStarter = it })
              Text("Include animated starter scene objects", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }
    },
    confirmButton = {
      if (selectedTab == 1) {
        Button(onClick = {
          val w = widthText.toIntOrNull() ?: 1280
          val h = heightText.toIntOrNull() ?: 720
          val d = (durationSec.toLongOrNull() ?: 6L).coerceIn(1L, 120L) * 1000L
          onCreateProject(newName, newPreset, w, h, d, fps, useStarter)
          onDismiss()
        }) {
          Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Create Project")
        }
      } else {
        TextButton(onClick = onDismiss) { Text("Close") }
      }
    },
    dismissButton = {
      if (selectedTab == 1) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun ProjectNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Project Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(name); onDismiss() }) { Text(confirmLabel) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun TextEditorDialog(
  initialText: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var value by remember(initialText) { mutableStateOf(initialText) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit Text Content") },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text("Text") },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(value); onDismiss() }) { Text("Apply") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun ShapePickerDialog(
  onDismiss: () -> Unit,
  onSelectShape: (ShapeKind) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Shape") },
    text = {
      LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(460.dp).heightIn(max = 360.dp),
      ) {
        items(ShapeKind.entries.filter { it != ShapeKind.CUSTOM_PATH }) { kind ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .clickable {
                onSelectShape(kind)
                onDismiss()
              },
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = when (kind) {
                  ShapeKind.RECTANGLE -> "▭"
                  ShapeKind.ROUNDED_RECT -> "▢"
                  ShapeKind.CIRCLE -> "●"
                  ShapeKind.ELLIPSE -> "⬭"
                  ShapeKind.TRIANGLE -> "▲"
                  ShapeKind.LINE -> "―"
                  ShapeKind.ARROW -> "➔"
                  ShapeKind.DOUBLE_ARROW -> "⬌"
                  ShapeKind.PENTAGON -> "⬠"
                  ShapeKind.HEXAGON -> "⬡"
                  ShapeKind.STAR -> "★"
                  ShapeKind.DIAMOND -> "◆"
                  ShapeKind.SPEECH_BUBBLE -> "💬"
                  ShapeKind.HEART -> "♥"
                  ShapeKind.CROSS -> "✚"
                  ShapeKind.CUSTOM_PATH -> "✎"
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(kind.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

@Composable
fun StickerPickerDialog(
  customStickers: List<CustomSticker>,
  customStickersDir: File,
  onDismiss: () -> Unit,
  onSelectSticker: (StickerKind) -> Unit,
  onSelectCustomSticker: (CustomSticker) -> Unit,
  onImportCustomSticker: () -> Unit,
  onRenameCustomSticker: (String, String) -> Unit,
  onDeleteCustomSticker: (String) -> Unit,
) {
  val previewPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var renameTarget by remember { mutableStateOf<CustomSticker?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Sticker & Visual Asset Library") },
    text = {
      Column(
        modifier = Modifier.width(520.dp).heightIn(max = 440.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Built-in (${StickerKind.entries.size})") })
          Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("My Stickers (${customStickers.size})") })
        }

        if (selectedTab == 0) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            items(StickerKind.entries) { kind ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                  .clickable {
                    onSelectSticker(kind)
                    onDismiss()
                  },
              ) {
                Column(
                  modifier = Modifier.padding(8.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Canvas(modifier = Modifier.size(44.dp)) {
                    drawIntoCanvas { canvas ->
                      val nc = canvas.nativeCanvas
                      nc.save()
                      nc.translate(size.width / 2f, size.height / 2f)
                      StickerRenderer.drawSticker(
                        canvas = nc,
                        kind = kind,
                        w = size.width * 0.9f,
                        h = size.height * 0.9f,
                        primaryColor = 0xFFFF3B5C.toInt(),
                        accentColor = 0xFF38BDF8.toInt(),
                        paint = previewPaint,
                      )
                      nc.restore()
                    }
                  }
                  Text(kind.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        } else {
          Button(
            onClick = onImportCustomSticker,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Import Transparent PNG / WebP Sticker", style = MaterialTheme.typography.labelMedium)
          }

          if (customStickers.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(20.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                "No custom stickers yet. Import transparent PNG or WebP images to build a reusable personal sticker library across all projects.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyVerticalGrid(
              columns = GridCells.Fixed(3),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              items(customStickers, key = { it.id }) { sticker ->
                val bmp = remember(sticker.fileName) {
                  runCatching {
                    BitmapFactory.decodeFile(
                      File(customStickersDir, sticker.fileName).absolutePath,
                      BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 },
                    )
                  }.getOrNull()
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    .clickable {
                      onSelectCustomSticker(sticker)
                      onDismiss()
                    },
                ) {
                  Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(8.dp)),
                      contentAlignment = Alignment.Center,
                    ) {
                      // Checkerboard background to verify PNG/WebP transparency
                      Canvas(modifier = Modifier.matchParentSize()) {
                        val step = 10.dp.toPx()
                        val cols = (size.width / step).toInt() + 1
                        val rows = (size.height / step).toInt() + 1
                        for (r in 0..rows) {
                          for (c in 0..cols) {
                            drawRect(
                              color = if ((r + c) % 2 == 0) Color(0xFFCBD5E1) else Color(0xFF94A3B8),
                              topLeft = androidx.compose.ui.geometry.Offset(c * step, r * step),
                              size = androidx.compose.ui.geometry.Size(step, step),
                            )
                          }
                        }
                      }
                      if (bmp != null) {
                        Image(
                          bitmap = bmp.asImageBitmap(),
                          contentDescription = sticker.name,
                          contentScale = ContentScale.Fit,
                          modifier = Modifier.size(64.dp),
                        )
                      }
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        sticker.name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      IconButton(onClick = { renameTarget = sticker }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(14.dp))
                      }
                      IconButton(onClick = { onDeleteCustomSticker(sticker.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )

  renameTarget?.let { target ->
    var draft by remember(target.id) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Sticker") },
      text = {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          label = { Text("Sticker Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          onRenameCustomSticker(target.id, draft)
          renameTarget = null
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportMp4Dialog(
  project: SceneProject,
  exporter: MediaExporter,
  exportState: ExportUiState,
  onStartExport: (Mp4ExportConfig) -> Unit,
  onCancelExport: () -> Unit,
  onShareUri: (android.net.Uri, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val aspect = project.canvasWidth.toFloat() / project.canvasHeight.toFloat()
  var resPreset by remember { mutableIntStateOf(720) } // 480, 720, 1080, 0 (native)
  var fps by remember { mutableIntStateOf(project.fps.coerceIn(24, 60)) }
  var range by remember(project.durationMs) { mutableStateOf(0f..project.durationMs.toFloat()) }

  val targetH = when (resPreset) {
    480 -> 480
    720 -> 720
    1080 -> 1080
    else -> project.canvasHeight
  }
  val targetW = ((targetH * aspect).roundToInt()).let { if (it % 2 == 0) it else it + 1 }.coerceIn(128, 1920)
  val evenH = if (targetH % 2 == 0) targetH else targetH + 1
  val durMs = (range.endInclusive - range.start).roundToLong().coerceAtLeast(200L)
  val warning = exporter.estimateResourceWarning(targetW, evenH, fps, durMs, isGif = false)

  AlertDialog(
    onDismissRequest = { if (!exportState.isExporting) onDismiss() },
    title = { Text("Export MP4 Video") },
    text = {
      Column(modifier = Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (exportState.result != null) {
          ExportSuccessCard(
            result = exportState.result,
            mimeType = "video/mp4",
            onShare = onShareUri,
          )
        } else if (exportState.isExporting) {
          Text(exportState.statusMessage, style = MaterialTheme.typography.bodyMedium)
          LinearProgressIndicator(progress = { exportState.progress }, modifier = Modifier.fillMaxWidth())
          Text("${(exportState.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        } else {
          Text("Resolution (${targetW} × ${evenH})", style = MaterialTheme.typography.labelSmall)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(480 to "480p", 720 to "720p HD", 1080 to "1080p FHD", 0 to "Native").forEach { (valP, label) ->
              FilterChip(selected = resPreset == valP, onClick = { resPreset = valP }, label = { Text(label) })
            }
          }

          Text("Frame Rate", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(24, 30, 60).forEach { f ->
              FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f fps") })
            }
          }

          Text("Range: ${formatTimeMs(range.start.toLong())} – ${formatTimeMs(range.endInclusive.toLong())}", style = MaterialTheme.typography.labelSmall)
          RangeSlider(
            value = range,
            onValueChange = { if (it.endInclusive - it.start >= 200f) range = it },
            valueRange = 0f..project.durationMs.toFloat(),
          )

          warning?.let { WarningBanner(it) }
          exportState.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    },
    confirmButton = {
      when {
        exportState.result != null -> Button(onClick = onDismiss) { Text("Done") }
        exportState.isExporting -> TextButton(onClick = onCancelExport) { Text("Cancel Export") }
        else -> Button(onClick = {
          onStartExport(
            Mp4ExportConfig(
              width = targetW,
              height = evenH,
              fps = fps,
              startMs = range.start.roundToLong(),
              endMs = range.endInclusive.roundToLong(),
            )
          )
        }) { Text("Export MP4") }
      }
    },
    dismissButton = {
      if (!exportState.isExporting && exportState.result == null) {
        TextButton(onClick = onDismiss) { Text("Close") }
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportGifDialog(
  project: SceneProject,
  exporter: MediaExporter,
  exportState: ExportUiState,
  onStartExport: (GifExportConfig) -> Unit,
  onCancelExport: () -> Unit,
  onShareUri: (android.net.Uri, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val aspect = project.canvasWidth.toFloat() / project.canvasHeight.toFloat()
  var maxEdge by remember { mutableIntStateOf(480) }
  var fps by remember { mutableIntStateOf(12) }
  var loopCount by remember { mutableIntStateOf(0) } // 0 = Infinite, -1 = Once, 3 = 3x
  var maxColors by remember { mutableIntStateOf(128) }
  var dither by remember { mutableStateOf(true) }
  var range by remember(project.durationMs) { mutableStateOf(0f..project.durationMs.toFloat()) }

  val outW = if (aspect >= 1f) maxEdge else (maxEdge * aspect).roundToInt()
  val outH = if (aspect >= 1f) (maxEdge / aspect).roundToInt() else maxEdge
  val durMs = (range.endInclusive - range.start).roundToLong().coerceAtLeast(200L)
  val warning = exporter.estimateResourceWarning(outW, outH, fps, durMs, isGif = true)

  AlertDialog(
    onDismissRequest = { if (!exportState.isExporting) onDismiss() },
    title = { Text("Export Animated GIF") },
    text = {
      Column(modifier = Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (exportState.result != null) {
          ExportSuccessCard(
            result = exportState.result,
            mimeType = "image/gif",
            onShare = onShareUri,
          )
        } else if (exportState.isExporting) {
          Text(exportState.statusMessage, style = MaterialTheme.typography.bodyMedium)
          LinearProgressIndicator(progress = { exportState.progress }, modifier = Modifier.fillMaxWidth())
          Text("${(exportState.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        } else {
          Text("Dimensions (${outW} × ${outH})", style = MaterialTheme.typography.labelSmall)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(360 to "360px", 480 to "480px", 720 to "720px", 960 to "960px").forEach { (sz, lbl) ->
              FilterChip(selected = maxEdge == sz, onClick = { maxEdge = sz }, label = { Text(lbl) })
            }
          }

          Text("Frame Rate", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 12, 15, 24).forEach { f ->
              FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f fps") })
            }
          }

          Text("Looping", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = loopCount == 0, onClick = { loopCount = 0 }, label = { Text("Infinite") })
            FilterChip(selected = loopCount == -1, onClick = { loopCount = -1 }, label = { Text("Play Once") })
            FilterChip(selected = loopCount == 3, onClick = { loopCount = 3 }, label = { Text("3 Loops") })
          }

          Text("Palette & Size Optimization", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(64 to "Compact (64)", 128 to "Balanced (128)", 256 to "High (256)").forEach { (c, lbl) ->
              FilterChip(selected = maxColors == c, onClick = { maxColors = c }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Floyd-Steinberg Dithering (smoother gradients)", style = MaterialTheme.typography.bodySmall)
            Switch(checked = dither, onCheckedChange = { dither = it })
          }

          Text("Range: ${formatTimeMs(range.start.toLong())} – ${formatTimeMs(range.endInclusive.toLong())}", style = MaterialTheme.typography.labelSmall)
          RangeSlider(
            value = range,
            onValueChange = { if (it.endInclusive - it.start >= 200f) range = it },
            valueRange = 0f..project.durationMs.toFloat(),
          )

          warning?.let { WarningBanner(it) }
          exportState.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    },
    confirmButton = {
      when {
        exportState.result != null -> Button(onClick = onDismiss) { Text("Done") }
        exportState.isExporting -> TextButton(onClick = onCancelExport) { Text("Cancel Export") }
        else -> Button(onClick = {
          onStartExport(
            GifExportConfig(
              width = outW,
              height = outH,
              fps = fps,
              startMs = range.start.roundToLong(),
              endMs = range.endInclusive.roundToLong(),
              loopCount = loopCount,
              maxColors = maxColors,
              dither = dither,
            )
          )
        }) { Text("Export GIF") }
      }
    },
    dismissButton = {
      if (!exportState.isExporting && exportState.result == null) {
        TextButton(onClick = onDismiss) { Text("Close") }
      }
    },
  )
}

@Composable
private fun WarningBanner(message: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(StudioWarningOrange.copy(alpha = 0.16f))
      .border(1.dp, StudioWarningOrange.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
      .padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Default.Warning, contentDescription = null, tint = StudioWarningOrange, modifier = Modifier.size(18.dp))
    Text(message, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun ExportSuccessCard(
  result: ExportResult,
  mimeType: String,
  onShare: (android.net.Uri, String) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(StudioSuccessGreen.copy(alpha = 0.14f))
      .border(1.dp, StudioSuccessGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioSuccessGreen)
      Text("Saved to Device", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
    Text("Location: ${result.displayLocation}", style = MaterialTheme.typography.bodySmall)
    Text("Frames: ${result.frameCount} • Size: ${"%.1f".format(result.sizeBytes / 1024f)} KB", style = MaterialTheme.typography.labelSmall)
    HorizontalDivider(color = StudioSuccessGreen.copy(alpha = 0.3f))
    OutlinedButton(onClick = { onShare(result.shareUri, mimeType) }, modifier = Modifier.fillMaxWidth()) {
      Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Share / Open File")
    }
  }
}
