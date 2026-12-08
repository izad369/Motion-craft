package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ObjectType
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioKeyframeAmber
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.RecordingState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.formatTimeMs
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

@Composable
fun TimelinePanel(
  state: StudioUiState,
  onSeekTo: (Long) -> Unit,
  onPlayPause: () -> Unit,
  onStopPlayback: () -> Unit,
  onRestartPlayback: () -> Unit,
  onStepFrame: (Int) -> Unit,
  onToggleLoop: () -> Unit,
  onSetSpeed: (Float) -> Unit,
  onSetTimelineZoom: (Float) -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onCancelRecording: () -> Unit,
  onReplayRecorded: () -> Unit,
  onRecordAgain: () -> Unit,
  onAddKeyframe: () -> Unit,
  onSelectObject: (String) -> Unit,
  onSelectKeyframeTime: (Long?) -> Unit,
  onMoveKeyframesAtTime: (String, Long, Long) -> Unit,
  onDeleteKeyframesAtTime: (String, Long) -> Unit,
  onCollapseTimeline: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSpeedMenu by remember { mutableStateOf(false) }
  val hScroll = rememberScrollState()
  val vScroll = rememberScrollState()
  val density = LocalDensity.current
  val latestState by rememberUpdatedState(state)

  val pxPerSec = state.timelinePixelsPerSecond
  val durationSec = max(1f, state.project.durationMs / 1000f)
  val trackWidthDp = max(600f, durationSec * pxPerSec + 120f).dp
  val trackWidthPx = with(density) { trackWidthDp.toPx() }
  val pxPerMs = with(density) { (pxPerSec / 1000f).dp.toPx() }

  val orderedTracks = remember(state.project.objects) {
    state.project.objects.filter { it.type != ObjectType.GROUP }.sortedByDescending { it.zIndex }
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Transport & Recording Control Strip
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(46.dp)
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
          .padding(horizontal = 10.dp)
          .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        // Recording cluster
        val isRec = state.recordingState != RecordingState.IDLE
        if (!isRec) {
          TransportPill(
            label = "REC",
            icon = Icons.Default.FiberManualRecord,
            bg = StudioRecordRed,
            fg = Color.White,
            tag = "timeline_record_button",
            onClick = onStartRecording,
          )
        } else {
          TransportPill(
            label = "STOP",
            icon = Icons.Default.Stop,
            bg = StudioRecordRed,
            fg = Color.White,
            tag = "timeline_stop_record_button",
            onClick = onStopRecording,
          )
          TransportIconBtn(
            icon = if (state.recordingState == RecordingState.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow,
            desc = if (state.recordingState == RecordingState.RECORDING) "Pause Recording" else "Resume Recording",
            onClick = {
              if (state.recordingState == RecordingState.RECORDING) onPauseRecording() else onResumeRecording()
            },
          )
          TransportTextBtn("Cancel", onCancelRecording)
        }

        TransportIconBtn(Icons.Default.Replay, "Record Again", onClick = onRecordAgain)
        TransportTextBtn("Replay", onReplayRecorded)

        VerticalDivider(modifier = Modifier.height(24.dp))

        // Playback Transport cluster
        TransportIconBtn(Icons.Default.SkipPrevious, "Jump to Start") { onSeekTo(0L) }
        TransportIconBtn(Icons.Default.FastRewind, "Previous Frame") { onStepFrame(-1) }
        TransportIconBtn(
          icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          desc = if (state.isPlaying) "Pause" else "Play",
          tint = MaterialTheme.colorScheme.primary,
          tag = "timeline_play_button",
          onClick = onPlayPause,
        )
        TransportIconBtn(Icons.Default.Stop, "Stop Playback", onClick = onStopPlayback)
        TransportIconBtn(Icons.Default.FastForward, "Next Frame") { onStepFrame(1) }
        TransportIconBtn(Icons.Default.SkipNext, "Jump to End") { onSeekTo(state.project.durationMs) }
        TransportIconBtn(Icons.Default.RestartAltIcon, "Restart Playback", onClick = onRestartPlayback)

        // Speed selector
        Box {
          TransportTextBtn("${state.playbackSpeed}x") { showSpeedMenu = true }
          DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
            listOf(0.25f, 0.5f, 1f, 1.5f, 2f).forEach { sp ->
              DropdownMenuItem(
                text = { Text("${sp}x Speed") },
                onClick = { showSpeedMenu = false; onSetSpeed(sp) },
              )
            }
          }
        }

        // Loop toggle
        TransportIconBtn(
          icon = Icons.Default.Loop,
          desc = "Loop Playback",
          tint = if (state.loopPlayback) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          onClick = onToggleLoop,
        )

        VerticalDivider(modifier = Modifier.height(24.dp))

        // Timecode readout
        Text(
          text = "${formatTimeMs(state.currentTimeMs)} / ${formatTimeMs(state.project.durationMs)}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = if (isRec) StudioRecordRed else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 6.dp),
        )

        // Add Keyframe shortcut
        TransportPill(
          label = "+ Keyframe",
          icon = Icons.Default.Diamond,
          bg = StudioKeyframeAmber,
          fg = Color.Black,
          tag = "timeline_add_keyframe_button",
          onClick = onAddKeyframe,
        )

        // Delete Selected Keyframe shortcut
        if (state.primarySelectedObject != null && state.selectedKeyframeTimeMs != null) {
          TransportIconBtn(
            icon = Icons.Default.Delete,
            desc = "Delete Selected Keyframe",
            tint = MaterialTheme.colorScheme.error,
          ) {
            onDeleteKeyframesAtTime(state.primarySelectedObject!!.id, state.selectedKeyframeTimeMs)
          }
        }

        Spacer(Modifier.width(8.dp))

        // Timeline zoom
        TransportIconBtn(Icons.Default.ZoomOut, "Zoom Out Timeline") { onSetTimelineZoom(pxPerSec * 0.8f) }
        TransportIconBtn(Icons.Default.ZoomIn, "Zoom In Timeline") { onSetTimelineZoom(pxPerSec * 1.25f) }
        TransportIconBtn(Icons.Default.ExpandMore, "Collapse Timeline", onClick = onCollapseTimeline)
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Timeline Header + Tracks Area
      val headerColWidth = 176.dp
      Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
        // Left fixed column: Track Labels
        Column(
          modifier = Modifier
            .width(headerColWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(28.dp)
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
              .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text("Tracks (${orderedTracks.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .verticalScroll(vScroll),
          ) {
            orderedTracks.forEach { obj ->
              val isSel = obj.id in state.selectedObjectIds
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(34.dp)
                  .background(if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                  .clickable { onSelectObject(obj.id) }
                  .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                      when {
                        obj.track.hasRecordedMotion -> StudioRecordRed
                        obj.track.keyframes.isNotEmpty() -> StudioKeyframeAmber
                        else -> MaterialTheme.colorScheme.outline
                      }
                    )
                )
                Text(
                  text = obj.name,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
          }
        }

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Right scrollable area: Time Ruler + Keyframe Tracks + Playhead
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .horizontalScroll(hScroll),
        ) {
          Column(modifier = Modifier.width(trackWidthDp).fillMaxHeight()) {
            // Time Ruler with Playhead Scrubbing
            val rulerColor = MaterialTheme.colorScheme.onSurfaceVariant
            Canvas(
              modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .pointerInput(state.project.durationMs, pxPerMs) {
                  detectTapGestures { offset ->
                    val t = ((offset.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                    onSeekTo(t)
                  }
                }
                .pointerInput(state.project.durationMs, pxPerMs) {
                  detectDragGestures { change, _ ->
                    change.consume()
                    val t = ((change.position.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                    onSeekTo(t)
                  }
                }
            ) {
              val stepMs = when {
                pxPerSec >= 180f -> 250L
                pxPerSec >= 90f -> 500L
                else -> 1000L
              }
              var t = 0L
              while (t <= state.project.durationMs) {
                val x = t * pxPerMs
                val isMajor = t % 1000L == 0L
                val tickH = if (isMajor) size.height * 0.55f else size.height * 0.28f
                drawLine(rulerColor.copy(alpha = if (isMajor) 0.8f else 0.4f), Offset(x, size.height - tickH), Offset(x, size.height), strokeWidth = if (isMajor) 2f else 1f)
                t += stepMs
              }

              // Playhead cap
              val phX = state.currentTimeMs * pxPerMs
              val head = Path().apply {
                moveTo(phX - 8f, 2f)
                lineTo(phX + 8f, 2f)
                lineTo(phX + 8f, 12f)
                lineTo(phX, 24f)
                lineTo(phX - 8f, 12f)
                close()
              }
              drawPath(head, color = StudioRecordRed)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Tracks body
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(vScroll),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                orderedTracks.forEach { obj ->
                  val isSel = obj.id in state.selectedObjectIds
                  val distinctTimes = remember(obj.track.keyframes) {
                    obj.track.keyframes.map { it.timeMs }.distinct().sorted()
                  }
                  var draggingKfTime by remember(obj.id) { mutableStateOf<Long?>(null) }

                  Canvas(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(34.dp)
                      .background(
                        if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                        else Color.Transparent
                      )
                      .pointerInput(obj.id, distinctTimes, pxPerMs) {
                        detectTapGestures { offset ->
                          onSelectObject(obj.id)
                          val hitT = distinctTimes.firstOrNull { kt ->
                            abs(kt * pxPerMs - offset.x) <= 18f
                          }
                          if (hitT != null) {
                            onSelectKeyframeTime(hitT)
                            onSeekTo(hitT)
                          } else {
                            onSelectKeyframeTime(null)
                            val t = ((offset.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                            onSeekTo(t)
                          }
                        }
                      }
                      .pointerInput(obj.id, distinctTimes, pxPerMs) {
                        detectDragGestures(
                          onDragStart = { startOffset ->
                            draggingKfTime = distinctTimes.firstOrNull { kt ->
                              abs(kt * pxPerMs - startOffset.x) <= 22f
                            }
                            onSelectObject(obj.id)
                          },
                          onDragEnd = { draggingKfTime = null },
                          onDragCancel = { draggingKfTime = null },
                          onDrag = { change, _ ->
                            change.consume()
                            val newT = ((change.position.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                            val curDrag = draggingKfTime
                            if (curDrag != null) {
                              onMoveKeyframesAtTime(obj.id, curDrag, newT)
                              draggingKfTime = newT
                              onSeekTo(newT)
                            } else {
                              onSeekTo(newT)
                            }
                          },
                        )
                      }
                  ) {
                    // Track active span bar
                    if (distinctTimes.size >= 2) {
                      val sx = distinctTimes.first() * pxPerMs
                      val ex = distinctTimes.last() * pxPerMs
                      val barColor = if (obj.track.hasRecordedMotion) {
                        StudioRecordRed.copy(alpha = 0.28f)
                      } else {
                        StudioCyan.copy(alpha = 0.22f)
                      }
                      drawRect(
                        color = barColor,
                        topLeft = Offset(sx, 7f),
                        size = Size(max(8f, ex - sx), size.height - 14f),
                      )
                    }

                    // Keyframe diamonds
                    val cy = size.height / 2f
                    distinctTimes.forEach { kt ->
                      val kx = kt * pxPerMs
                      val isSelectedKf = isSel && state.selectedKeyframeTimeMs == kt
                      val r = if (isSelectedKf) 9f else 7f
                      val diamond = Path().apply {
                        moveTo(kx, cy - r)
                        lineTo(kx + r, cy)
                        lineTo(kx, cy + r)
                        lineTo(kx - r, cy)
                        close()
                      }
                      val isRecKf = obj.track.keyframes.any { it.timeMs == kt && it.isRecorded }
                      drawPath(diamond, color = if (isRecKf) StudioRecordRed else StudioKeyframeAmber)
                      if (isSelectedKf) {
                        drawPath(diamond, color = Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f))
                      }
                    }

                    // Bottom hairline
                    drawLine(
                      color = Color.Gray.copy(alpha = 0.2f),
                      start = Offset(0f, size.height - 1f),
                      end = Offset(size.width, size.height - 1f),
                      strokeWidth = 1f,
                    )
                  }
                }
              }

              // Vertical Playhead Line across all tracks
              Canvas(modifier = Modifier.matchParentSize()) {
                val phX = state.currentTimeMs * pxPerMs
                drawLine(
                  color = StudioRecordRed,
                  start = Offset(phX, 0f),
                  end = Offset(phX, size.height),
                  strokeWidth = 2.5f,
                )
              }
            }
          }
        }
      }
    }
  }
}

private val Icons.Filled.RestartAltIcon: androidx.compose.ui.graphics.vector.ImageVector
  get() = Icons.Default.Replay

@Composable
private fun TransportIconBtn(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  tag: String? = null,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .then(if (tag != null) Modifier.testTag(tag) else Modifier)
      .size(34.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(19.dp))
  }
}

@Composable
private fun TransportTextBtn(label: String, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .height(30.dp)
      .clip(RoundedCornerShape(7.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
  }
}

@Composable
private fun TransportPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  bg: Color,
  fg: Color,
  tag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .testTag(tag)
      .height(32.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
  }
}
