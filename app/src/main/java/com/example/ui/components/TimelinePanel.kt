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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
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

private enum class ObjectTrackDragMode {
  NONE,
  KEYFRAME,
  CLIP_START,
  CLIP_END,
  CLIP_MOVE,
  SCRUB,
}

private enum class AudioTrackDragMode {
  NONE,
  TRIM_START,
  TRIM_END,
  MOVE,
  SCRUB,
}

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
  onToggleInsertAtPlayhead: () -> Unit,
  onSetObjectTimeRange: (String, Long, Long?, Boolean) -> Unit,
  onAppearAtPlayhead: (String) -> Unit,
  onDisappearAtPlayhead: (String) -> Unit,
  onImportAudio: () -> Unit,
  onSelectAudioClip: (String?) -> Unit,
  onMoveAudioClip: (String, Long, Boolean) -> Unit,
  onTrimAudioClip: (String, Long, Long, Boolean) -> Unit,
  onSetAudioVolume: (String, Float) -> Unit,
  onToggleAudioMute: (String) -> Unit,
  onDeleteAudioClip: (String) -> Unit,
  onCollapseTimeline: () -> Unit,
  onReportBounds: (TutorialTarget, Rect) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var showSpeedMenu by remember { mutableStateOf(false) }
  val hScroll = rememberScrollState()
  val vScroll = rememberScrollState()
  val density = LocalDensity.current
  val latestState by rememberUpdatedState(state)

  val pxPerSec = state.timelinePixelsPerSecond
  val durationSec = max(1f, state.project.durationMs / 1000f)
  val trackWidthDp = max(600f, durationSec * pxPerSec + 120f).dp
  val pxPerMs = with(density) { (pxPerSec / 1000f).dp.toPx() }

  val orderedTracks = remember(state.project.objects) {
    state.project.objects.filter { it.type != ObjectType.GROUP }.sortedByDescending { it.zIndex }
  }
  val audioClips = state.project.audioClips

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.TIMELINE, coords.boundsInRoot()) },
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
        val isRec = state.recordingState != RecordingState.IDLE
        if (!isRec) {
          TransportPill(
            label = strings.recordBtn,
            icon = Icons.Default.FiberManualRecord,
            bg = StudioRecordRed,
            fg = Color.White,
            tag = "timeline_record_button",
            onClick = onStartRecording,
          )
        } else {
          TransportPill(
            label = strings.stopBtn,
            icon = Icons.Default.Stop,
            bg = StudioRecordRed,
            fg = Color.White,
            tag = "timeline_stop_record_button",
            onClick = onStopRecording,
          )
          TransportIconBtn(
            icon = if (state.recordingState == RecordingState.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow,
            desc = if (state.recordingState == RecordingState.RECORDING) strings.pauseBtn else strings.resumeBtn,
            onClick = {
              if (state.recordingState == RecordingState.RECORDING) onPauseRecording() else onResumeRecording()
            },
          )
          TransportTextBtn(strings.cancel, onCancelRecording)
        }

        TransportIconBtn(Icons.Default.Replay, strings.recordAgainBtn, onClick = onRecordAgain)
        TransportTextBtn(strings.replayBtn, onReplayRecorded)

        VerticalDivider(modifier = Modifier.height(24.dp))

        // Playback Transport cluster
        TransportIconBtn(Icons.Default.SkipPrevious, strings.inShort) { onSeekTo(0L) }
        TransportIconBtn(Icons.Default.FastRewind, strings.tutorialPrevious) { onStepFrame(-1) }
        TransportIconBtn(
          icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          desc = if (state.isPlaying) strings.pauseBtn else strings.playBtn,
          tint = MaterialTheme.colorScheme.primary,
          tag = "timeline_play_button",
          onClick = onPlayPause,
        )
        TransportIconBtn(Icons.Default.Stop, strings.stopBtn, onClick = onStopPlayback)
        TransportIconBtn(Icons.Default.FastForward, strings.tutorialNext) { onStepFrame(1) }
        TransportIconBtn(Icons.Default.SkipNext, strings.outShort) { onSeekTo(state.project.durationMs) }
        TransportIconBtn(Icons.Default.RestartAltIcon, strings.replayBtn, onClick = onRestartPlayback)

        // Speed selector
        Box {
          TransportTextBtn("${state.playbackSpeed}x") { showSpeedMenu = true }
          DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
            listOf(0.25f, 0.5f, 1f, 1.5f, 2f).forEach { sp ->
              DropdownMenuItem(
                text = { Text("${sp}x ${strings.speedLabel}") },
                onClick = { showSpeedMenu = false; onSetSpeed(sp) },
              )
            }
          }
        }

        // Loop toggle
        TransportIconBtn(
          icon = Icons.Default.Loop,
          desc = strings.loopingLabel,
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
          label = strings.addKeyframeShort,
          icon = Icons.Default.Diamond,
          bg = StudioKeyframeAmber,
          fg = Color.Black,
          tag = "timeline_add_keyframe_button",
          onClick = onAddKeyframe,
        )

        // Insert new objects at current playhead toggle
        TransportTogglePill(
          label = strings.atPlayhead,
          icon = Icons.Default.Schedule,
          active = state.insertAtPlayhead,
          tag = "timeline_insert_at_playhead_button",
          onClick = onToggleInsertAtPlayhead,
        )

        // Quick Set Start / End shortcuts for selected object
        val selObj = state.primarySelectedObject
        if (selObj != null && selObj.type != ObjectType.GROUP) {
          TransportTextBtn(strings.inShort) { onAppearAtPlayhead(selObj.id) }
          TransportTextBtn(strings.outShort) { onDisappearAtPlayhead(selObj.id) }
        }

        // Delete Selected Keyframe shortcut
        if (selObj != null && state.selectedKeyframeTimeMs != null) {
          TransportIconBtn(
            icon = Icons.Default.Delete,
            desc = strings.delete,
            tint = MaterialTheme.colorScheme.error,
          ) {
            onDeleteKeyframesAtTime(selObj.id, state.selectedKeyframeTimeMs)
          }
        }

        VerticalDivider(modifier = Modifier.height(24.dp))

        // Add Audio Clip button
        if (state.isImportingAudio) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
          TransportPill(
            label = strings.addAudioShort,
            icon = Icons.Default.MusicNote,
            bg = MaterialTheme.colorScheme.secondaryContainer,
            fg = MaterialTheme.colorScheme.onSecondaryContainer,
            tag = "timeline_add_audio_button",
            onClick = onImportAudio,
          )
        }

        Spacer(Modifier.width(4.dp))

        // Timeline zoom
        TransportIconBtn(Icons.Default.ZoomOut, strings.zoomOutDesc) { onSetTimelineZoom(pxPerSec * 0.8f) }
        TransportIconBtn(Icons.Default.ZoomIn, strings.zoomInDesc) { onSetTimelineZoom(pxPerSec * 1.25f) }
        TransportIconBtn(Icons.Default.ExpandMore, strings.toggleTimelineDesc, onClick = onCollapseTimeline)
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Timeline Header + Tracks Area
      val headerColWidth = 200.dp
      val objectTrackHeight = 40.dp
      val audioHeaderHeight = 24.dp
      val audioTrackHeight = 48.dp

      Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
        // Left fixed column: Object & Audio Track Labels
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
            Text("${strings.objectsLabel} (${orderedTracks.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
              val effEnd = obj.effectiveEndTimeMs(state.project.durationMs)
              val hasCustomSpan = obj.startTimeMs > 0L || obj.endTimeMs != null
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(objectTrackHeight)
                  .background(if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                  .clickable { onSelectObject(obj.id) }
                  .padding(horizontal = 8.dp),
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
                        else -> Color(0xFF6366F1)
                      }
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = obj.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (hasCustomSpan) {
                    Text(
                      text = "${"%.1f".format(obj.startTimeMs / 1000f)}s–${"%.1f".format(effEnd / 1000f)}s",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                    )
                  }
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }

            // Audio Tracks Subheader
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(audioHeaderHeight)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                "${strings.audioTracksLabel} (${audioClips.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                strings.addShort,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onImportAudio),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            audioClips.forEach { clip ->
              val isSelAudio = state.selectedAudioClipId == clip.id
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(audioTrackHeight)
                  .background(if (isSelAudio) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                  .clickable { onSelectAudioClip(clip.id) }
                  .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.Center,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = if (clip.muted) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF10B981),
                  )
                  Text(
                    clip.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelAudio) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(
                    onClick = { onToggleAudioMute(clip.id) },
                    modifier = Modifier.size(22.dp),
                  ) {
                    Icon(
                      if (clip.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                      contentDescription = clip.name,
                      modifier = Modifier.size(14.dp),
                      tint = if (clip.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteAudioClip(clip.id) },
                    modifier = Modifier.size(22.dp),
                  ) {
                    Icon(
                      Icons.Default.Delete,
                      contentDescription = strings.delete,
                      modifier = Modifier.size(14.dp),
                      tint = MaterialTheme.colorScheme.error,
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    strings.volShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Slider(
                    value = clip.volume.coerceIn(0f, 1.5f),
                    onValueChange = { v -> onSetAudioVolume(clip.id, v) },
                    valueRange = 0f..1.5f,
                    modifier = Modifier.weight(1f).height(18.dp),
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
          }
        }

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Right scrollable area: Time Ruler + Object Visibility & Keyframe Tracks + Audio Waveform Tracks + Playhead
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
                  val latestObj by rememberUpdatedState(obj)
                  var dragMode by remember(obj.id) { mutableStateOf(ObjectTrackDragMode.NONE) }
                  var draggingKfTime by remember(obj.id) { mutableStateOf<Long?>(null) }
                  var dragOriginX by remember(obj.id) { mutableStateOf(0f) }
                  var dragInitStartMs by remember(obj.id) { mutableStateOf(0L) }
                  var dragInitEndMs by remember(obj.id) { mutableStateOf(0L) }

                  Canvas(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(objectTrackHeight)
                      .background(
                        if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.20f)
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
                            onSelectObject(obj.id)
                            val projDur = latestState.project.durationMs
                            val curStart = latestObj.startTimeMs
                            val curEnd = latestObj.effectiveEndTimeMs(projDur)
                            val sx = curStart * pxPerMs
                            val ex = curEnd * pxPerMs
                            val hitKf = distinctTimes.firstOrNull { kt ->
                              abs(kt * pxPerMs - startOffset.x) <= 22f
                            }
                            dragOriginX = startOffset.x
                            dragInitStartMs = curStart
                            dragInitEndMs = curEnd

                            dragMode = when {
                              hitKf != null -> {
                                draggingKfTime = hitKf
                                ObjectTrackDragMode.KEYFRAME
                              }
                              abs(startOffset.x - sx) <= 24f -> ObjectTrackDragMode.CLIP_START
                              abs(startOffset.x - ex) <= 24f -> ObjectTrackDragMode.CLIP_END
                              startOffset.x in sx..ex -> ObjectTrackDragMode.CLIP_MOVE
                              else -> ObjectTrackDragMode.SCRUB
                            }
                          },
                          onDragEnd = {
                            dragMode = ObjectTrackDragMode.NONE
                            draggingKfTime = null
                          },
                          onDragCancel = {
                            dragMode = ObjectTrackDragMode.NONE
                            draggingKfTime = null
                          },
                          onDrag = { change, _ ->
                            change.consume()
                            val projDur = latestState.project.durationMs
                            val pointerT = ((change.position.x / pxPerMs).roundToLong()).coerceIn(0L, projDur)
                            when (dragMode) {
                              ObjectTrackDragMode.KEYFRAME -> {
                                val curDrag = draggingKfTime
                                if (curDrag != null) {
                                  onMoveKeyframesAtTime(obj.id, curDrag, pointerT)
                                  draggingKfTime = pointerT
                                  onSeekTo(pointerT)
                                }
                              }
                              ObjectTrackDragMode.CLIP_START -> {
                                val maxStart = (latestObj.effectiveEndTimeMs(projDur) - 150L).coerceAtLeast(0L)
                                val nextStart = pointerT.coerceIn(0L, maxStart)
                                onSetObjectTimeRange(obj.id, nextStart, latestObj.endTimeMs, false)
                              }
                              ObjectTrackDragMode.CLIP_END -> {
                                val minEnd = (latestObj.startTimeMs + 150L).coerceAtMost(projDur)
                                val nextEnd = pointerT.coerceIn(minEnd, projDur)
                                onSetObjectTimeRange(
                                  obj.id,
                                  latestObj.startTimeMs,
                                  if (nextEnd >= projDur - 40L) null else nextEnd,
                                  false,
                                )
                              }
                              ObjectTrackDragMode.CLIP_MOVE -> {
                                val span = (dragInitEndMs - dragInitStartMs).coerceAtLeast(150L)
                                val deltaMs = ((change.position.x - dragOriginX) / pxPerMs).roundToLong()
                                val nextStart = (dragInitStartMs + deltaMs).coerceIn(0L, max(0L, projDur - span))
                                val nextEnd = (nextStart + span).coerceAtMost(projDur)
                                onSetObjectTimeRange(
                                  obj.id,
                                  nextStart,
                                  if (latestObj.endTimeMs == null && nextEnd >= projDur - 40L) null else nextEnd,
                                  false,
                                )
                              }
                              ObjectTrackDragMode.SCRUB, ObjectTrackDragMode.NONE -> {
                                onSeekTo(pointerT)
                              }
                            }
                          },
                        )
                      }
                  ) {
                    val projDur = state.project.durationMs
                    val clipStartX = obj.startTimeMs * pxPerMs
                    val clipEndX = obj.effectiveEndTimeMs(projDur) * pxPerMs
                    val clipW = max(16f, clipEndX - clipStartX)

                    // 1. Object Visibility Clip Bar (distinct from keyframes)
                    val clipFill = if (isSel) Color(0xFF4F46E5).copy(alpha = 0.28f) else Color(0xFF4F46E5).copy(alpha = 0.16f)
                    val clipStroke = if (isSel) Color(0xFF818CF8) else Color(0xFF6366F1).copy(alpha = 0.65f)
                    drawRoundRect(
                      color = clipFill,
                      topLeft = Offset(clipStartX, 5f),
                      size = Size(clipW, size.height - 10f),
                      cornerRadius = CornerRadius(7f, 7f),
                    )
                    drawRoundRect(
                      color = clipStroke,
                      topLeft = Offset(clipStartX, 5f),
                      size = Size(clipW, size.height - 10f),
                      cornerRadius = CornerRadius(7f, 7f),
                      style = Stroke(width = if (isSel) 2f else 1.2f),
                    )

                    // Left & right resize grip handles on visibility clip
                    drawRoundRect(
                      color = clipStroke,
                      topLeft = Offset(clipStartX + 2f, 9f),
                      size = Size(4f, size.height - 18f),
                      cornerRadius = CornerRadius(2f, 2f),
                    )
                    drawRoundRect(
                      color = clipStroke,
                      topLeft = Offset(clipStartX + clipW - 6f, 9f),
                      size = Size(4f, size.height - 18f),
                      cornerRadius = CornerRadius(2f, 2f),
                    )

                    // 2. Animation Keyframe Span Band (narrow inner strip)
                    if (distinctTimes.size >= 2) {
                      val sx = distinctTimes.first() * pxPerMs
                      val ex = distinctTimes.last() * pxPerMs
                      val barColor = if (obj.track.hasRecordedMotion) {
                        StudioRecordRed.copy(alpha = 0.55f)
                      } else {
                        StudioCyan.copy(alpha = 0.55f)
                      }
                      drawRect(
                        color = barColor,
                        topLeft = Offset(sx, size.height / 2f - 3f),
                        size = Size(max(6f, ex - sx), 6f),
                      )
                    }

                    // 3. Keyframe diamonds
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
                        drawPath(diamond, color = Color.White, style = Stroke(width = 2.5f))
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

                // Audio Tracks Header Divider Row
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(audioHeaderHeight)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(horizontal = 10.dp),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  Text(
                    strings.audioDragHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Audio Waveform Tracks
                audioClips.forEach { clip ->
                  val isSelAudio = state.selectedAudioClipId == clip.id
                  val latestClip by rememberUpdatedState(clip)
                  var audioDragMode by remember(clip.id) { mutableStateOf(AudioTrackDragMode.NONE) }
                  var dragStartOriginX by remember(clip.id) { mutableStateOf(0f) }
                  var initTimelineStart by remember(clip.id) { mutableStateOf(0L) }
                  var initTrimStart by remember(clip.id) { mutableStateOf(0L) }
                  var initTrimEnd by remember(clip.id) { mutableStateOf(0L) }

                  Canvas(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(audioTrackHeight)
                      .background(
                        if (isSelAudio) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f)
                        else Color.Transparent
                      )
                      .pointerInput(clip.id, pxPerMs) {
                        detectTapGestures { offset ->
                          onSelectAudioClip(clip.id)
                          val t = ((offset.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                          onSeekTo(t)
                        }
                      }
                      .pointerInput(clip.id, pxPerMs) {
                        detectDragGestures(
                          onDragStart = { startOffset ->
                            onSelectAudioClip(clip.id)
                            val c = latestClip
                            val cxStart = c.timelineStartMs * pxPerMs
                            val cxEnd = c.timelineEndMs * pxPerMs
                            dragStartOriginX = startOffset.x
                            initTimelineStart = c.timelineStartMs
                            initTrimStart = c.trimStartMs
                            initTrimEnd = c.trimEndMs

                            audioDragMode = when {
                              abs(startOffset.x - cxStart) <= 24f -> AudioTrackDragMode.TRIM_START
                              abs(startOffset.x - cxEnd) <= 24f -> AudioTrackDragMode.TRIM_END
                              startOffset.x in cxStart..cxEnd -> AudioTrackDragMode.MOVE
                              else -> AudioTrackDragMode.SCRUB
                            }
                          },
                          onDragEnd = { audioDragMode = AudioTrackDragMode.NONE },
                          onDragCancel = { audioDragMode = AudioTrackDragMode.NONE },
                          onDrag = { change, _ ->
                            change.consume()
                            val deltaMs = ((change.position.x - dragStartOriginX) / pxPerMs).roundToLong()
                            val c = latestClip
                            when (audioDragMode) {
                              AudioTrackDragMode.MOVE -> {
                                val nextStart = (initTimelineStart + deltaMs).coerceIn(0L, max(0L, latestState.project.durationMs - 150L))
                                onMoveAudioClip(clip.id, nextStart, false)
                              }
                              AudioTrackDragMode.TRIM_START -> {
                                val maxDelta = (initTrimEnd - initTrimStart - 150L).coerceAtLeast(0L)
                                val minDelta = max(-initTrimStart, -initTimelineStart)
                                val clampedDelta = deltaMs.coerceIn(minDelta, maxDelta)
                                onTrimAudioClip(clip.id, initTrimStart + clampedDelta, initTrimEnd, false)
                                onMoveAudioClip(clip.id, initTimelineStart + clampedDelta, false)
                              }
                              AudioTrackDragMode.TRIM_END -> {
                                val minEnd = (initTrimStart + 150L).coerceAtMost(c.durationMs)
                                val nextEnd = (initTrimEnd + deltaMs).coerceIn(minEnd, c.durationMs)
                                onTrimAudioClip(clip.id, initTrimStart, nextEnd, false)
                              }
                              AudioTrackDragMode.SCRUB, AudioTrackDragMode.NONE -> {
                                val t = ((change.position.x / pxPerMs).roundToLong()).coerceIn(0L, latestState.project.durationMs)
                                onSeekTo(t)
                              }
                            }
                          },
                        )
                      }
                  ) {
                    val sx = clip.timelineStartMs * pxPerMs
                    val ex = clip.timelineEndMs * pxPerMs
                    val clipW = max(18f, ex - sx)
                    val baseColor = if (clip.muted) Color(0xFF64748B) else Color(0xFF10B981)
                    val fillColor = if (isSelAudio) baseColor.copy(alpha = 0.34f) else baseColor.copy(alpha = 0.22f)

                    drawRoundRect(
                      color = fillColor,
                      topLeft = Offset(sx, 4f),
                      size = Size(clipW, size.height - 8f),
                      cornerRadius = CornerRadius(7f, 7f),
                    )
                    drawRoundRect(
                      color = baseColor,
                      topLeft = Offset(sx, 4f),
                      size = Size(clipW, size.height - 8f),
                      cornerRadius = CornerRadius(7f, 7f),
                      style = Stroke(width = if (isSelAudio) 2.2f else 1.4f),
                    )

                    // Waveform peaks inside trimmed region
                    val peaks = clip.waveformPeaks
                    if (peaks.isNotEmpty() && clip.durationMs > 0L && clipW > 12f) {
                      val innerX = sx + 6f
                      val innerW = max(4f, clipW - 12f)
                      val startRatio = (clip.trimStartMs.toFloat() / clip.durationMs.toFloat()).coerceIn(0f, 1f)
                      val endRatio = (clip.trimEndMs.toFloat() / clip.durationMs.toFloat()).coerceIn(startRatio, 1f)
                      val cy = size.height / 2f
                      val maxBarHalf = (size.height - 16f) / 2f
                      val barStep = 5f
                      val barCount = max(1, (innerW / barStep).toInt())
                      val volScale = clip.volume.coerceIn(0.15f, 1.3f)

                      for (b in 0 until barCount) {
                        val u = b.toFloat() / max(1, barCount - 1).toFloat()
                        val ratio = startRatio + u * (endRatio - startRatio)
                        val pIdx = (ratio * (peaks.size - 1)).toInt().coerceIn(0, peaks.size - 1)
                        val amp = (peaks[pIdx] * volScale).coerceIn(0.08f, 1f)
                        val bx = innerX + b * barStep
                        val halfH = amp * maxBarHalf
                        drawLine(
                          color = if (clip.muted) Color.LightGray.copy(alpha = 0.5f) else Color(0xFF34D399),
                          start = Offset(bx, cy - halfH),
                          end = Offset(bx, cy + halfH),
                          strokeWidth = 2.6f,
                        )
                      }
                    }

                    // Trim grip handles
                    drawRoundRect(
                      color = baseColor,
                      topLeft = Offset(sx + 2f, 9f),
                      size = Size(4f, size.height - 18f),
                      cornerRadius = CornerRadius(2f, 2f),
                    )
                    drawRoundRect(
                      color = baseColor,
                      topLeft = Offset(sx + clipW - 6f, 9f),
                      size = Size(4f, size.height - 18f),
                      cornerRadius = CornerRadius(2f, 2f),
                    )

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

@Composable
private fun TransportTogglePill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  active: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
  val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
  Row(
    modifier = Modifier
      .testTag(tag)
      .height(30.dp)
      .clip(RoundedCornerShape(15.dp))
      .background(bg)
      .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(15.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
  }
}
