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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ExportResult
import com.example.engine.GifExportConfig
import com.example.engine.MediaExporter
import com.example.engine.Mp4CompatibilitySpec
import com.example.engine.Mp4ExportConfig
import com.example.engine.StickerRenderer
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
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
  val strings = LocalAppStrings.current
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
    title = { Text(strings.projectsHubTitle, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier
          .width(560.dp)
          .heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("${strings.recentProjectsTab} (${recentProjects.size})") },
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text(strings.createNewProjectTab) },
          )
        }

        if (selectedTab == 0) {
          if (recentProjects.isEmpty()) {
            Text(strings.noSavedProjects, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                          Icon(Icons.Default.ContentCopy, strings.duplicate, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { onDeleteProject(item.id) }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.Delete, strings.delete, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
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
              label = { Text(strings.projectNameLabel) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(strings.aspectPresetLabel, style = MaterialTheme.typography.labelSmall)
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
                  label = { Text(strings.aspectLabels[p] ?: p.label, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = widthText,
                onValueChange = { widthText = it.filter(Char::isDigit).take(4); newPreset = AspectPreset.CUSTOM },
                label = { Text(strings.widthPx) },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit).take(4); newPreset = AspectPreset.CUSTOM },
                label = { Text(strings.heightPx) },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = durationSec,
                onValueChange = { durationSec = it.filter(Char::isDigit).take(3) },
                label = { Text(strings.secShort) },
                singleLine = true,
                modifier = Modifier.width(80.dp),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Text("${strings.frameRateLabel}:", style = MaterialTheme.typography.labelSmall)
              listOf(24, 30, 60).forEach { f ->
                FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f") })
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { useStarter = !useStarter }) {
              Checkbox(checked = useStarter, onCheckedChange = { useStarter = it })
              Text(strings.includeStarterObjects, style = MaterialTheme.typography.bodySmall)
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
          Text(strings.createProjectBtn)
        }
      } else {
        TextButton(onClick = onDismiss) { Text(strings.close) }
      }
    },
    dismissButton = {
      if (selectedTab == 1) {
        TextButton(onClick = onDismiss) { Text(strings.cancel) }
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
  val strings = LocalAppStrings.current
  var name by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(strings.projectNameLabel) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(name); onDismiss() }) { Text(confirmLabel) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun TextEditorDialog(
  initialText: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var value by remember(initialText) { mutableStateOf(initialText) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.editTextTitle) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text(strings.textContentLabel) },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(value); onDismiss() }) { Text(strings.apply) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun ShapePickerDialog(
  onDismiss: () -> Unit,
  onSelectShape: (ShapeKind) -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.addShapeTitle) },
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
              Text(
                strings.shapeLabels[kind] ?: kind.label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } },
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
  val strings = LocalAppStrings.current
  val previewPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var renameTarget by remember { mutableStateOf<CustomSticker?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.stickerLibraryTitle) },
    text = {
      Column(
        modifier = Modifier.width(520.dp).heightIn(max = 440.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("${strings.builtInTab} (${StickerKind.entries.size})") },
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("${strings.myStickersTab} (${customStickers.size})") },
          )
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
                  Text(
                    strings.stickerLabels[kind] ?: kind.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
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
            Text(strings.importCustomStickerBtn, style = MaterialTheme.typography.labelMedium)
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
                strings.noCustomStickersHint,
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
                        Icon(Icons.Default.Edit, contentDescription = strings.rename, modifier = Modifier.size(14.dp))
                      }
                      IconButton(onClick = { onDeleteCustomSticker(sticker.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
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
    confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } },
  )

  renameTarget?.let { target ->
    var draft by remember(target.id) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text(strings.renameStickerTitle) },
      text = {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          label = { Text(strings.stickerNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          onRenameCustomSticker(target.id, draft)
          renameTarget = null
        }) { Text(strings.save) }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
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
  val strings = LocalAppStrings.current
  val aspect = project.canvasWidth.toFloat() / project.canvasHeight.toFloat()
  var resPreset by remember { mutableIntStateOf(720) } // 480, 720, 1080, 0 (native)
  var fps by remember { mutableIntStateOf(project.fps.coerceIn(24, 60)) }
  var compatibilityMode by remember { mutableStateOf(true) }
  var range by remember(project.durationMs) { mutableStateOf(0f..project.durationMs.toFloat()) }

  val targetH = when (resPreset) {
    480 -> 480
    720 -> 720
    1080 -> 1080
    else -> project.canvasHeight
  }
  val targetW = ((targetH * aspect).roundToInt()).let { if (it % 2 == 0) it else it + 1 }.coerceIn(128, 1920)
  val evenH = if (targetH % 2 == 0) targetH else targetH + 1
  val effective = Mp4CompatibilitySpec.computeEffectiveParams(targetW, evenH, fps, 4_000_000, compatibilityMode)
  val durMs = (range.endInclusive - range.start).roundToLong().coerceAtLeast(200L)
  val warning = exporter.estimateResourceWarning(effective.width, effective.height, effective.fps, durMs, isGif = false)

  AlertDialog(
    onDismissRequest = { if (!exportState.isExporting) onDismiss() },
    title = { Text(strings.exportMp4Title) },
    text = {
      Column(
        modifier = Modifier
          .width(460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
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
          Text(
            "${strings.resolutionLabel} (${effective.width} × ${effective.height} @ ${effective.fps} fps)",
            style = MaterialTheme.typography.labelSmall,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(480 to "480p", 720 to "720p HD", 1080 to "1080p FHD", 0 to "Native").forEach { (valP, label) ->
              FilterChip(selected = resPreset == valP, onClick = { resPreset = valP }, label = { Text(label) })
            }
          }

          Text(strings.frameRateLabel, style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(24, 30, 60).forEach { f ->
              FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f fps") })
            }
          }

          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(strings.compatibilityModeLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(strings.compatibilityModeSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(
                checked = compatibilityMode,
                onCheckedChange = { compatibilityMode = it },
                modifier = Modifier.testTag("mp4_compat_switch"),
              )
            }
          }

          Text(
            "${strings.rangeLabel}: ${formatTimeMs(range.start.toLong())} – ${formatTimeMs(range.endInclusive.toLong())}",
            style = MaterialTheme.typography.labelSmall,
          )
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
        exportState.result != null -> Button(onClick = onDismiss) { Text(strings.done) }
        exportState.isExporting -> TextButton(onClick = onCancelExport) { Text(strings.cancelExportBtn) }
        else -> Button(
          onClick = {
            onStartExport(
              Mp4ExportConfig(
                width = targetW,
                height = evenH,
                fps = fps,
                startMs = range.start.roundToLong(),
                endMs = range.endInclusive.roundToLong(),
                compatibilityMode = compatibilityMode,
              )
            )
          },
          modifier = Modifier.testTag("export_mp4_confirm_button"),
        ) { Text(strings.exportMp4Btn) }
      }
    },
    dismissButton = {
      if (!exportState.isExporting && exportState.result == null) {
        TextButton(onClick = onDismiss) { Text(strings.close) }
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
  val strings = LocalAppStrings.current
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
    title = { Text(strings.exportGifTitle) },
    text = {
      Column(
        modifier = Modifier
          .width(460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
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
          Text("${strings.dimensionsLabel} (${outW} × ${outH})", style = MaterialTheme.typography.labelSmall)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(360 to "360px", 480 to "480px", 720 to "720px", 960 to "960px").forEach { (sz, lbl) ->
              FilterChip(selected = maxEdge == sz, onClick = { maxEdge = sz }, label = { Text(lbl) })
            }
          }

          Text(strings.frameRateLabel, style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 12, 15, 24).forEach { f ->
              FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f fps") })
            }
          }

          Text(strings.loopingLabel, style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = loopCount == 0, onClick = { loopCount = 0 }, label = { Text(strings.loopInfinite) })
            FilterChip(selected = loopCount == -1, onClick = { loopCount = -1 }, label = { Text(strings.loopOnce) })
            FilterChip(selected = loopCount == 3, onClick = { loopCount = 3 }, label = { Text(strings.loopThree) })
          }

          Text(strings.paletteOptimization, style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(64 to "64", 128 to "128", 256 to "256").forEach { (c, lbl) ->
              FilterChip(selected = maxColors == c, onClick = { maxColors = c }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(strings.ditheringLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Switch(checked = dither, onCheckedChange = { dither = it })
          }

          Text(
            "${strings.rangeLabel}: ${formatTimeMs(range.start.toLong())} – ${formatTimeMs(range.endInclusive.toLong())}",
            style = MaterialTheme.typography.labelSmall,
          )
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
        exportState.result != null -> Button(onClick = onDismiss) { Text(strings.done) }
        exportState.isExporting -> TextButton(onClick = onCancelExport) { Text(strings.cancelExportBtn) }
        else -> Button(
          onClick = {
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
          },
          modifier = Modifier.testTag("export_gif_confirm_button"),
        ) { Text(strings.exportGifBtn) }
      }
    },
    dismissButton = {
      if (!exportState.isExporting && exportState.result == null) {
        TextButton(onClick = onDismiss) { Text(strings.close) }
      }
    },
  )
}

@Composable
fun ExportMcnDialog(
  projectName: String,
  onDismiss: () -> Unit,
  onConfirm: (password: String?) -> Unit,
) {
  val strings = LocalAppStrings.current
  var usePassword by remember { mutableStateOf(false) }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }

  val mismatch = usePassword && password != confirmPassword
  val emptyPwd = usePassword && password.isEmpty()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${strings.exportMcnTitle}: $projectName") },
    text = {
      Column(modifier = Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(strings.exportMcnSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier.fillMaxWidth().clickable { usePassword = !usePassword },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(strings.protectWithPassword, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
          }
          Switch(checked = usePassword, onCheckedChange = { usePassword = it })
        }

        if (usePassword) {
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(strings.passwordOptionalLabel) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("mcn_export_password_field"),
          )
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text(strings.confirmPasswordLabel) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            isError = mismatch,
            modifier = Modifier.fillMaxWidth().testTag("mcn_export_confirm_field"),
          )
          if (mismatch) {
            Text(strings.passwordMismatchError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(if (usePassword) password else null)
          onDismiss()
        },
        enabled = !mismatch && !emptyPwd,
        modifier = Modifier.testTag("export_mcn_confirm_button"),
      ) {
        Text(strings.exportMcnBtn)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun McnPasswordPromptDialog(
  errorMessage: String?,
  onDismiss: () -> Unit,
  onSubmit: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var password by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.enterMcnPasswordTitle) },
    text = {
      Column(modifier = Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.enterMcnPasswordHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(strings.passwordOptionalLabel) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          isError = errorMessage != null,
          modifier = Modifier.fillMaxWidth().testTag("mcn_unlock_password_field"),
        )
        if (!errorMessage.isNullOrBlank()) {
          Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(password) },
        enabled = password.isNotEmpty(),
        modifier = Modifier.testTag("mcn_unlock_button"),
      ) {
        Text(strings.unlockAndImport)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun LanguagePickerDialog(
  currentPref: AppLanguage,
  resolvedLanguage: AppLanguage,
  onDismiss: () -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.appLanguageLabel) },
    text = {
      Column(
        modifier = Modifier
          .width(380.dp)
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          "${strings.activeLanguageHint}: ${resolvedLanguage.nativeName}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        AppLanguage.selectableLanguages.forEach { lang ->
          val selected = lang == currentPref
          Surface(
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onSelectLanguage(lang)
                onDismiss()
              }
              .testTag("lang_option_${lang.code}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(lang.nativeName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  if (lang.isRtl) "${lang.englishName} • RTL" else lang.englishName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.close) }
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
  val strings = LocalAppStrings.current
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
      Text(strings.savedToDevice, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
    Text("${strings.locationPrefix}: ${result.displayLocation}", style = MaterialTheme.typography.bodySmall)
    Text(
      "${strings.framesPrefix}: ${result.frameCount} • ${strings.sizePrefix}: ${"%.1f".format(result.sizeBytes / 1024f)} KB",
      style = MaterialTheme.typography.labelSmall,
    )
    HorizontalDivider(color = StudioSuccessGreen.copy(alpha = 0.3f))
    OutlinedButton(onClick = { onShare(result.shareUri, mimeType) }, modifier = Modifier.fillMaxWidth()) {
      Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(strings.shareOpenFile)
    }
  }
}
