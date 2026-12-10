package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import com.example.engine.AnimationEvaluator
import com.example.engine.EvaluatedTransform
import com.example.engine.SceneRenderer
import com.example.i18n.LocalAppStrings
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioKeyframeAmber
import com.example.ui.theme.StudioRecordRed
import com.example.viewmodel.CanvasToolMode
import com.example.viewmodel.RecordingState
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.formatTimeMs
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class DragHandleMode {
  NONE,
  MOVE,
  ROTATE,
  RESIZE_TL, RESIZE_TR, RESIZE_BL, RESIZE_BR,
  RESIZE_T, RESIZE_B, RESIZE_L, RESIZE_R,
  CROP_L, CROP_R, CROP_T, CROP_B,
  PAN_CANVAS,
}

@Composable
fun InteractiveCanvas(
  state: StudioUiState,
  renderer: SceneRenderer,
  projectDir: File,
  onSelectObject: (String?, Boolean) -> Unit,
  onUpdateObjectDuringDrag: (String, (SceneObject) -> SceneObject) -> Unit,
  onCommitUndoSnapshot: (SceneProject) -> Unit,
  onCaptureRecordingGesture: (x: Float?, y: Float?, width: Float?, height: Float?, rotation: Float?, scaleX: Float?, scaleY: Float?, opacity: Float?) -> Unit,
  onPausePlayback: () -> Unit,
  onPanCanvas: (Float, Float) -> Unit,
  onZoomCanvas: (Float) -> Unit,
  onAddCustomPathPoint: (Float, Float) -> Unit,
  onFinishCustomPath: (Boolean) -> Unit,
  onCancelCustomPath: () -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onCancelRecording: () -> Unit,
  onAddKeyframe: () -> Unit,
  onEditSelectedText: () -> Unit,
  onToggleCropMode: () -> Unit,
  onDuplicateSelected: () -> Unit,
  onDeleteSelected: () -> Unit,
  onReportBounds: (TutorialTarget, Rect) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val latestState by rememberUpdatedState(state)
  var snapGuideX by remember { mutableStateOf<Float?>(null) }
  var snapGuideY by remember { mutableStateOf<Float?>(null) }
  val density = LocalDensity.current

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .clipToBounds()
      .onGloballyPositioned { coords -> onReportBounds(TutorialTarget.CANVAS, coords.boundsInRoot()) },
  ) {
    val boxW = with(density) { maxWidth.toPx() }
    val boxH = with(density) { maxHeight.toPx() }

    val proj = state.project
    val marginPx = with(density) { 28.dp.toPx() }
    val availW = max(64f, boxW - marginPx * 2f)
    val availH = max(64f, boxH - marginPx * 2f)
    val fitScale = min(availW / proj.canvasWidth.toFloat(), availH / proj.canvasHeight.toFloat())
    val scale = fitScale * state.canvasZoom

    val sceneScreenW = proj.canvasWidth * scale
    val sceneScreenH = proj.canvasHeight * scale
    val originX = (boxW - sceneScreenW) / 2f + state.canvasPanX
    val originY = (boxH - sceneScreenH) / 2f + state.canvasPanY

    // Build effective project for live rendering (overlays liveRecordingTransform including colors during motion capture)
    val effectiveProject = remember(state.project, state.recordingState, state.recordingObjectId, state.liveRecordingTransform) {
      val recId = state.recordingObjectId
      val liveTr = state.liveRecordingTransform
      if (state.recordingState != RecordingState.IDLE && recId != null && liveTr != null) {
        state.project.copy(
          objects = state.project.objects.map { o ->
            if (o.id == recId) {
              o.copy(
                x = liveTr.x,
                y = liveTr.y,
                width = liveTr.width,
                height = liveTr.height,
                rotation = liveTr.rotation,
                scaleX = liveTr.scaleX,
                scaleY = liveTr.scaleY,
                opacity = liveTr.opacity,
                fillColor = if (o.type == ObjectType.TEXT) o.fillColor else liveTr.fillColor,
                textColor = if (o.type == ObjectType.TEXT) liveTr.fillColor else o.textColor,
                strokeColor = liveTr.strokeColor,
                track = o.track.copy(keyframes = emptyList()),
              )
            } else o
          }
        )
      } else {
        state.project
      }
    }

    val byId = remember(effectiveProject.objects) { effectiveProject.objects.associateBy { it.id } }
    val selectedObj = state.primarySelectedObject
    val isSelectedVisibleAtTime = selectedObj != null && AnimationEvaluator.isObjectVisibleAt(
      selectedObj, state.currentTimeMs, effectiveProject.durationMs, byId
    )
    val selectedEval = remember(selectedObj, isSelectedVisibleAtTime, state.currentTimeMs, byId, state.liveRecordingTransform) {
      if (selectedObj == null || !isSelectedVisibleAtTime) null
      else if (state.recordingState != RecordingState.IDLE && selectedObj.id == state.recordingObjectId && state.liveRecordingTransform != null) {
        state.liveRecordingTransform
      } else {
        AnimationEvaluator.evaluateObject(selectedObj, state.currentTimeMs, byId)
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .testTag("editing_canvas")
        .pointerInput(proj.id, state.canvasToolMode) {
          awaitEachGesture {
            val st0 = latestState
            val curProj = st0.project
            val curScale = min(
              max(64f, size.width - marginPx * 2f) / curProj.canvasWidth.toFloat(),
              max(64f, size.height - marginPx * 2f) / curProj.canvasHeight.toFloat(),
            ) * st0.canvasZoom
            val curOriginX = (size.width - curProj.canvasWidth * curScale) / 2f + st0.canvasPanX
            val curOriginY = (size.height - curProj.canvasHeight * curScale) / 2f + st0.canvasPanY

            fun toScene(p: Offset): Offset = Offset(
              (p.x - curOriginX) / curScale,
              (p.y - curOriginY) / curScale,
            )

            val firstDown = awaitFirstDown(requireUnconsumed = false)
            val downScreen = firstDown.position
            val downScene = toScene(downScreen)

            if (st0.canvasToolMode == CanvasToolMode.DRAW_PATH) {
              onAddCustomPathPoint(downScene.x, downScene.y)
              firstDown.consume()
              return@awaitEachGesture
            }

            if (st0.canvasToolMode == CanvasToolMode.PAN) {
              firstDown.consume()
              while (true) {
                val ev = awaitPointerEvent()
                if (ev.changes.none { it.pressed }) break
                val pan = ev.calculatePan()
                val zoom = ev.calculateZoom()
                if (pan != Offset.Zero) onPanCanvas(pan.x, pan.y)
                if (abs(zoom - 1f) > 0.005f) onZoomCanvas(zoom)
                ev.changes.forEach { it.consume() }
              }
              return@awaitEachGesture
            }

            val curById = curProj.objects.associateBy { it.id }
            val selObj = st0.primarySelectedObject?.takeIf {
              AnimationEvaluator.isObjectVisibleAt(it, st0.currentTimeMs, curProj.durationMs, curById)
            }
            val selTr = selObj?.let {
              if (st0.recordingState != RecordingState.IDLE && it.id == st0.recordingObjectId && st0.liveRecordingTransform != null) {
                st0.liveRecordingTransform
              } else {
                AnimationEvaluator.evaluateObject(it, st0.currentTimeMs, curById)
              }
            }

            // Detect handle hit first on selected object (allowed during IDLE and RECORDING)
            var handleMode = DragHandleMode.NONE
            var targetObjId: String? = null
            if (selObj != null && selTr != null && !selObj.locked && st0.recordingState != RecordingState.PAUSED) {
              val hitHandle = hitTestHandles(
                screenPt = downScreen,
                tr = selTr,
                originX = curOriginX,
                originY = curOriginY,
                scale = curScale,
                isCropMode = st0.recordingState == RecordingState.IDLE && st0.canvasToolMode == CanvasToolMode.CROP && (selObj.type == ObjectType.IMAGE || selObj.type == ObjectType.GIF),
                handleRadiusPx = with(density) { 20.dp.toPx() },
              )
              if (hitHandle != DragHandleMode.NONE) {
                if (st0.isPlaying) onPausePlayback()
                handleMode = hitHandle
                targetObjId = selObj.id
              }
            }

            // Otherwise hit-test objects top-to-bottom (ignoring objects outside visibility range)
            if (handleMode == DragHandleMode.NONE) {
              val hitObj = hitTestObject(
                scenePt = downScene,
                objects = curProj.objects,
                timeMs = st0.currentTimeMs,
                projectDurationMs = curProj.durationMs,
                byId = curById,
              )
              if (hitObj != null) {
                if (st0.isPlaying) onPausePlayback()
                if (st0.recordingState == RecordingState.IDLE && hitObj.id !in st0.selectedObjectIds) {
                  onSelectObject(hitObj.id, st0.multiSelectMode)
                }
                if (!hitObj.locked) {
                  handleMode = DragHandleMode.MOVE
                  targetObjId = if (st0.recordingState != RecordingState.IDLE) st0.recordingObjectId else hitObj.id
                }
              } else if (st0.recordingState == RecordingState.IDLE) {
                if (st0.isPlaying) onPausePlayback()
                onSelectObject(null, false)
                handleMode = DragHandleMode.PAN_CANVAS
              } else {
                // Even if user touches anywhere on canvas during recording, drag the recording object!
                handleMode = DragHandleMode.MOVE
                targetObjId = st0.recordingObjectId
              }
            }

            val snapshotBeforeDrag = curProj
            val startObj = targetObjId?.let { id -> curProj.objects.firstOrNull { it.id == id } }
            val startEval = if (startObj != null) {
              if (st0.recordingState != RecordingState.IDLE && st0.liveRecordingTransform != null) st0.liveRecordingTransform
              else AnimationEvaluator.evaluateObject(startObj, st0.currentTimeMs, curById)
            } else null

            var accumDx = 0f
            var accumDy = 0f
            var accumScale = 1f
            var accumRot = 0f
            var didMove = false

            firstDown.consume()
            while (true) {
              val event = awaitPointerEvent()
              val pressedCount = event.changes.count { it.pressed }
              if (pressedCount == 0) break

              val latest = latestState
              val lProj = latest.project
              val lScale = min(
                max(64f, size.width - marginPx * 2f) / lProj.canvasWidth.toFloat(),
                max(64f, size.height - marginPx * 2f) / lProj.canvasHeight.toFloat(),
              ) * latest.canvasZoom
              val lOriginX = (size.width - lProj.canvasWidth * lScale) / 2f + latest.canvasPanX
              val lOriginY = (size.height - lProj.canvasHeight * lScale) / 2f + latest.canvasPanY

              val pan = event.calculatePan()
              val zoom = event.calculateZoom()
              val rot = event.calculateRotation()

              if (pressedCount >= 2 && handleMode == DragHandleMode.PAN_CANVAS) {
                if (pan != Offset.Zero) onPanCanvas(pan.x, pan.y)
                if (abs(zoom - 1f) > 0.004f) onZoomCanvas(zoom)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
                continue
              }

              if (handleMode == DragHandleMode.PAN_CANVAS) {
                // Two-finger pan or single-finger empty canvas pan only when dragging significantly
                if (pressedCount >= 2) {
                  if (pan != Offset.Zero) onPanCanvas(pan.x, pan.y)
                  if (abs(zoom - 1f) > 0.004f) onZoomCanvas(zoom)
                }
                event.changes.forEach { it.consume() }
                continue
              }

              if (startObj == null || startEval == null) {
                event.changes.forEach { it.consume() }
                continue
              }

              val primaryChange = event.changes.firstOrNull { it.pressed }
              if (pan != Offset.Zero || abs(zoom - 1f) > 0.002f || abs(rot) > 0.1f) {
                didMove = true
              }

              when (handleMode) {
                DragHandleMode.MOVE -> {
                  accumDx += pan.x / lScale
                  accumDy += pan.y / lScale
                  if (pressedCount >= 2) {
                    accumScale = (accumScale * zoom).coerceIn(0.1f, 6f)
                    accumRot += rot
                  }
                  var newX = startEval.x + accumDx
                  var newY = startEval.y + accumDy

                  if (latest.recordingState == RecordingState.RECORDING) {
                    onCaptureRecordingGesture(
                      newX,
                      newY,
                      null,
                      null,
                      if (pressedCount >= 2) startEval.rotation + accumRot else null,
                      if (pressedCount >= 2) startEval.scaleX * accumScale else null,
                      if (pressedCount >= 2) startEval.scaleY * accumScale else null,
                      null,
                    )
                  } else if (latest.recordingState == RecordingState.IDLE) {
                    // Grid & Smart Alignment Guides
                    if (latest.snapToGrid) {
                      val g = latest.gridSizePx
                      newX = (newX / g).roundToInt() * g
                      newY = (newY / g).roundToInt() * g
                    }
                    if (latest.snapToGuides) {
                      val snapped = computeSmartSnap(
                        x = newX,
                        y = newY,
                        w = startEval.width * startEval.scaleX,
                        h = startEval.height * startEval.scaleY,
                        objId = startObj.id,
                        project = lProj,
                        timeMs = latest.currentTimeMs,
                      )
                      newX = snapped.x
                      newY = snapped.y
                      snapGuideX = snapped.guideX
                      snapGuideY = snapped.guideY
                    }
                    val targetX = newX
                    val targetY = newY
                    val newRot = startEval.rotation + accumRot
                    val newSx = (startEval.scaleX * accumScale).coerceIn(0.08f, 6f)
                    val newSy = (startEval.scaleY * accumScale).coerceIn(0.08f, 6f)
                    onUpdateObjectDuringDrag(startObj.id) { o ->
                      o.copy(
                        x = targetX,
                        y = targetY,
                        rotation = if (pressedCount >= 2) newRot else o.rotation,
                        scaleX = if (pressedCount >= 2) newSx else o.scaleX,
                        scaleY = if (pressedCount >= 2) newSy else o.scaleY,
                      )
                    }
                  }
                }

                DragHandleMode.ROTATE -> {
                  val posScreen = primaryChange?.position ?: downScreen
                  val centerScreen = Offset(lOriginX + startEval.x * lScale, lOriginY + startEval.y * lScale)
                  val angleDeg = (atan2(posScreen.y - centerScreen.y, posScreen.x - centerScreen.x) * 180.0 / PI).toFloat() + 90f
                  val snappedAngle = if (abs(angleDeg % 45f) < 3f) (angleDeg / 45f).roundToInt() * 45f else angleDeg
                  if (latest.recordingState == RecordingState.RECORDING) {
                    onCaptureRecordingGesture(null, null, null, null, snappedAngle, null, null, null)
                  } else if (latest.recordingState == RecordingState.IDLE) {
                    onUpdateObjectDuringDrag(startObj.id) { it.copy(rotation = snappedAngle) }
                  }
                }

                DragHandleMode.RESIZE_TL, DragHandleMode.RESIZE_TR, DragHandleMode.RESIZE_BL, DragHandleMode.RESIZE_BR,
                DragHandleMode.RESIZE_T, DragHandleMode.RESIZE_B, DragHandleMode.RESIZE_L, DragHandleMode.RESIZE_R -> {
                  val posScene = toScene(primaryChange?.position ?: downScreen)
                  val local = worldToLocal(posScene - Offset(startEval.x, startEval.y), startEval.rotation)
                  val newW = when (handleMode) {
                    DragHandleMode.RESIZE_T, DragHandleMode.RESIZE_B -> startEval.width
                    else -> max(24f, abs(local.x) * 2f / max(0.1f, startEval.scaleX))
                  }
                  val newH = when (handleMode) {
                    DragHandleMode.RESIZE_L, DragHandleMode.RESIZE_R -> startEval.height
                    else -> max(24f, abs(local.y) * 2f / max(0.1f, startEval.scaleY))
                  }
                  if (latest.recordingState == RecordingState.RECORDING) {
                    onCaptureRecordingGesture(null, null, newW, newH, null, null, null, null)
                  } else if (latest.recordingState == RecordingState.IDLE) {
                    onUpdateObjectDuringDrag(startObj.id) { it.copy(width = newW, height = newH) }
                  }
                }

                DragHandleMode.CROP_L, DragHandleMode.CROP_R, DragHandleMode.CROP_T, DragHandleMode.CROP_B -> {
                  val posScene = toScene(primaryChange?.position ?: downScreen)
                  val local = worldToLocal(posScene - Offset(startEval.x, startEval.y), startEval.rotation)
                  val halfW = (startEval.width * startEval.scaleX) / 2f
                  val halfH = (startEval.height * startEval.scaleY) / 2f
                  val nx = ((local.x + halfW) / max(1f, halfW * 2f)).coerceIn(0f, 1f)
                  val ny = ((local.y + halfH) / max(1f, halfH * 2f)).coerceIn(0f, 1f)
                  onUpdateObjectDuringDrag(startObj.id) { o ->
                    when (handleMode) {
                      DragHandleMode.CROP_L -> o.copy(cropLeft = nx.coerceAtMost(o.cropRight - 0.08f))
                      DragHandleMode.CROP_R -> o.copy(cropRight = nx.coerceAtLeast(o.cropLeft + 0.08f))
                      DragHandleMode.CROP_T -> o.copy(cropTop = ny.coerceAtMost(o.cropBottom - 0.08f))
                      DragHandleMode.CROP_B -> o.copy(cropBottom = ny.coerceAtLeast(o.cropTop + 0.08f))
                      else -> o
                    }
                  }
                }

                else -> Unit
              }

              event.changes.forEach { if (it.positionChanged()) it.consume() }
            }

            snapGuideX = null
            snapGuideY = null
            if (didMove && latestState.recordingState == RecordingState.IDLE && handleMode != DragHandleMode.PAN_CANVAS) {
              onCommitUndoSnapshot(snapshotBeforeDrag)
            }
          }
        }
    ) {
      // Drop shadow behind artboard
      drawRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(originX + 6f, originY + 8f),
        size = Size(sceneScreenW, sceneScreenH),
      )

      // Render actual scene using shared SceneRenderer
      drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.translate(originX, originY)
        nc.scale(scale, scale)
        renderer.renderScene(
          canvas = nc,
          project = effectiveProject,
          projectDir = projectDir,
          timeMs = state.currentTimeMs,
          drawTransparentCheckerboard = true,
        )
        nc.restore()
      }

      // Artboard outline
      drawRect(
        color = if (state.recordingState != RecordingState.IDLE) StudioRecordRed else Color(0xFF475569),
        topLeft = Offset(originX, originY),
        size = Size(sceneScreenW, sceneScreenH),
        style = Stroke(width = if (state.recordingState != RecordingState.IDLE) 4f else 2f),
      )

      // Grid overlay
      if (state.showGrid) {
        val g = state.gridSizePx * scale
        if (g >= 12f) {
          val gridColor = Color.White.copy(alpha = 0.08f)
          var gx = originX + g
          while (gx < originX + sceneScreenW) {
            drawLine(gridColor, Offset(gx, originY), Offset(gx, originY + sceneScreenH), strokeWidth = 1f)
            gx += g
          }
          var gy = originY + g
          while (gy < originY + sceneScreenH) {
            drawLine(gridColor, Offset(originX, gy), Offset(originX + sceneScreenW, gy), strokeWidth = 1f)
            gy += g
          }
        }
      }

      // Smart Alignment Snap Guides
      snapGuideX?.let { sx ->
        val xPx = originX + sx * scale
        drawLine(StudioCyan, Offset(xPx, originY), Offset(xPx, originY + sceneScreenH), strokeWidth = 2.5f)
      }
      snapGuideY?.let { sy ->
        val yPx = originY + sy * scale
        drawLine(StudioCyan, Offset(originX, yPx), Offset(originX + sceneScreenW, yPx), strokeWidth = 2.5f)
      }

      // Recorded motion trail preview
      if (state.recordedMotionPathPreview.size >= 2) {
        val trail = Path()
        state.recordedMotionPathPreview.forEachIndexed { idx, pt ->
          val sx = originX + pt.x * sceneScreenW
          val sy = originY + pt.y * sceneScreenH
          if (idx == 0) trail.moveTo(sx, sy) else trail.lineTo(sx, sy)
        }
        drawPath(
          path = trail,
          color = StudioRecordRed.copy(alpha = 0.85f),
          style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))),
        )
      }

      // Selected object's keyframe motion path preview (when not playing/recording)
      if (selectedObj != null && state.recordingState == RecordingState.IDLE && !state.isPlaying) {
        val xKfs = selectedObj.track.keyframes.filter { it.property == com.example.model.KeyframeProperty.X }
        val yKfs = selectedObj.track.keyframes.filter { it.property == com.example.model.KeyframeProperty.Y }
        if (xKfs.size >= 2 || yKfs.size >= 2) {
          val minT = selectedObj.track.keyframes.minOf { it.timeMs }
          val maxT = selectedObj.track.keyframes.maxOf { it.timeMs }
          if (maxT > minT) {
            val motionPath = Path()
            val samples = 36
            for (i in 0..samples) {
              val t = minT + ((maxT - minT) * i) / samples
              val tr = AnimationEvaluator.evaluateObject(selectedObj, t, byId)
              val px = originX + tr.x * scale
              val py = originY + tr.y * scale
              if (i == 0) motionPath.moveTo(px, py) else motionPath.lineTo(px, py)
            }
            drawPath(
              path = motionPath,
              color = StudioKeyframeAmber.copy(alpha = 0.7f),
              style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
            )
          }
        }
      }

      // Custom path draft preview
      if (state.canvasToolMode == CanvasToolMode.DRAW_PATH && state.customPathDraft.isNotEmpty()) {
        val draftPath = Path()
        state.customPathDraft.forEachIndexed { idx, pt ->
          val px = originX + pt.x * sceneScreenW
          val py = originY + pt.y * sceneScreenH
          if (idx == 0) draftPath.moveTo(px, py) else draftPath.lineTo(px, py)
          drawCircle(StudioCyan, radius = 7f, center = Offset(px, py))
        }
        drawPath(draftPath, color = StudioCyan, style = Stroke(width = 3f))
      }

      // Selection gizmo & handles (visible during IDLE and active RECORDING)
      if (selectedObj != null && selectedEval != null && state.recordingState != RecordingState.PAUSED && !state.isPlaying) {
        val isCrop = state.recordingState == RecordingState.IDLE && state.canvasToolMode == CanvasToolMode.CROP && (selectedObj.type == ObjectType.IMAGE || selectedObj.type == ObjectType.GIF)
        drawSelectionGizmo(
          tr = selectedEval,
          originX = originX,
          originY = originY,
          scale = scale,
          isLocked = selectedObj.locked,
          isCropMode = isCrop,
          cropL = selectedObj.cropLeft,
          cropT = selectedObj.cropTop,
          cropR = selectedObj.cropRight,
          cropB = selectedObj.cropBottom,
        )
      }
    }

    // Floating Contextual Object Bar above selected object (when not playing/recording)
    if (selectedObj != null && selectedEval != null && state.recordingState == RecordingState.IDLE && !state.isPlaying && state.canvasToolMode != CanvasToolMode.DRAW_PATH) {
      val topScreenY = originY + (selectedEval.y - (selectedEval.height * selectedEval.scaleY) / 2f) * scale
      val centerScreenX = originX + selectedEval.x * scale
      val barY = (topScreenY - with(density) { 64.dp.toPx() }).coerceIn(12f, boxH - with(density) { 60.dp.toPx() })
      val barX = (centerScreenX - with(density) { 155.dp.toPx() }).coerceIn(12f, max(12f, boxW - with(density) { 320.dp.toPx() }))

      Surface(
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        modifier = Modifier
          .offset { IntOffset(barX.roundToInt(), barY.roundToInt()) }
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          QuickActionChip(icon = Icons.Default.FiberManualRecord, tint = StudioRecordRed, desc = strings.recordMotionBtn, onClick = onStartRecording)
          QuickActionChip(icon = Icons.Default.Diamond, tint = StudioKeyframeAmber, desc = strings.addKeyframeShort, onClick = onAddKeyframe)
          if (selectedObj.type == ObjectType.TEXT) {
            QuickActionChip(icon = Icons.Default.Edit, tint = MaterialTheme.colorScheme.primary, desc = strings.editTextTitle, onClick = onEditSelectedText)
          }
          if (selectedObj.type == ObjectType.IMAGE || selectedObj.type == ObjectType.GIF) {
            QuickActionChip(
              icon = Icons.Default.Crop,
              tint = if (state.canvasToolMode == CanvasToolMode.CROP) StudioCyan else MaterialTheme.colorScheme.onSurface,
              desc = strings.cropOnCanvas,
              onClick = onToggleCropMode,
            )
          }
          QuickActionChip(icon = Icons.Default.ContentCopy, tint = MaterialTheme.colorScheme.onSurface, desc = strings.duplicate, onClick = onDuplicateSelected)
          QuickActionChip(icon = Icons.Default.Delete, tint = MaterialTheme.colorScheme.error, desc = strings.delete, onClick = onDeleteSelected)
        }
      }
    }

    // Live Recording HUD Banner
    AnimatedVisibility(
      visible = state.recordingState != RecordingState.IDLE,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xEE1D0A10),
        shadowElevation = 8.dp,
        modifier = Modifier
          .testTag("recording_hud_banner")
          .border(1.5.dp, StudioRecordRed, RoundedCornerShape(26.dp)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(modifier = Modifier.size(11.dp).clip(CircleShape).background(StudioRecordRed))
          Text(
            text = if (state.recordingState == RecordingState.PAUSED) strings.recPausedBanner else strings.recordingMotionBanner,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = formatTimeMs(state.recordingElapsedMs),
            color = StudioRecordRed,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = strings.recordingDragHint,
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.bodySmall,
          )
          Spacer(Modifier.width(4.dp))
          if (state.recordingState == RecordingState.RECORDING) {
            HudBtn(Icons.Default.Pause, strings.pauseBtn, Color(0xFF334155), onPauseRecording)
          } else {
            HudBtn(Icons.Default.PlayArrow, strings.resumeBtn, Color(0xFF22C55E), onResumeRecording)
          }
          HudBtn(Icons.Default.Stop, strings.stopBtn, StudioRecordRed, onStopRecording)
          HudBtn(Icons.Default.Close, strings.cancel, Color(0xFF475569), onCancelRecording)
        }
      }
    }

    // Custom Path Drawing HUD
    AnimatedVisibility(
      visible = state.canvasToolMode == CanvasToolMode.DRAW_PATH,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("${strings.drawPathTapHint} (${state.customPathDraft.size})", style = MaterialTheme.typography.labelMedium)
          HudTextBtn(strings.closeShapeBtn, true) { onFinishCustomPath(true) }
          HudTextBtn(strings.openLineBtn, false) { onFinishCustomPath(false) }
          HudBtn(Icons.Default.Close, strings.cancel, MaterialTheme.colorScheme.surfaceVariant, onCancelCustomPath)
        }
      }
    }

    // Status Toast Banner
    AnimatedVisibility(
      visible = state.statusBanner != null && state.recordingState == RecordingState.IDLE,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 12.dp),
    ) {
      state.statusBanner?.let { msg ->
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.inverseSurface,
          shadowElevation = 4.dp,
        ) {
          Text(
            text = msg,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun QuickActionChip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, desc: String, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .size(34.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(18.dp))
  }
}

@Composable
private fun HudBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, bg: Color, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .size(32.dp)
      .clip(CircleShape)
      .background(bg)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(17.dp))
  }
}

@Composable
private fun HudTextBtn(label: String, primary: Boolean, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(14.dp))
      .background(if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSelectionGizmo(
  tr: EvaluatedTransform,
  originX: Float,
  originY: Float,
  scale: Float,
  isLocked: Boolean,
  isCropMode: Boolean,
  cropL: Float,
  cropT: Float,
  cropR: Float,
  cropB: Float,
) {
  val cx = originX + tr.x * scale
  val cy = originY + tr.y * scale
  val hw = (tr.width * tr.scaleX * scale) / 2f
  val hh = (tr.height * tr.scaleY * scale) / 2f
  val color = if (isLocked) StudioRecordRed else if (isCropMode) StudioKeyframeAmber else StudioCyan

  val corners = listOf(
    Offset(-hw, -hh), Offset(hw, -hh),
    Offset(hw, hh), Offset(-hw, hh),
  ).map { localToScreen(it, cx, cy, tr.rotation) }

  val boxPath = Path().apply {
    moveTo(corners[0].x, corners[0].y)
    lineTo(corners[1].x, corners[1].y)
    lineTo(corners[2].x, corners[2].y)
    lineTo(corners[3].x, corners[3].y)
    close()
  }
  drawPath(boxPath, color = color, style = Stroke(width = 2.5f))

  if (isLocked) return

  if (isCropMode) {
    val edgeMid = listOf(
      Offset(-hw, 0f), Offset(hw, 0f), Offset(0f, -hh), Offset(0f, hh)
    ).map { localToScreen(it, cx, cy, tr.rotation) }
    edgeMid.forEach { pt ->
      drawCircle(StudioKeyframeAmber, radius = 10f, center = pt)
      drawCircle(Color.White, radius = 5f, center = pt)
    }
    return
  }

  // Rotation stem
  val topMid = localToScreen(Offset(0f, -hh), cx, cy, tr.rotation)
  val rotKnob = localToScreen(Offset(0f, -hh - 34f), cx, cy, tr.rotation)
  drawLine(color, topMid, rotKnob, strokeWidth = 2.5f)
  drawCircle(color, radius = 11f, center = rotKnob)
  drawCircle(Color.White, radius = 5f, center = rotKnob)

  // 8 Resize Handles
  val handleLocals = listOf(
    Offset(-hw, -hh), Offset(0f, -hh), Offset(hw, -hh),
    Offset(hw, 0f), Offset(hw, hh), Offset(0f, hh),
    Offset(-hw, hh), Offset(-hw, 0f),
  )
  handleLocals.forEach { pt ->
    val sPt = localToScreen(pt, cx, cy, tr.rotation)
    drawCircle(Color.White, radius = 8.5f, center = sPt)
    drawCircle(color, radius = 8.5f, center = sPt, style = Stroke(width = 2.5f))
  }
}

private fun localToScreen(local: Offset, cx: Float, cy: Float, rotationDeg: Float): Offset {
  val rad = rotationDeg * PI / 180.0
  val c = cos(rad).toFloat()
  val s = sin(rad).toFloat()
  return Offset(cx + local.x * c - local.y * s, cy + local.x * s + local.y * c)
}

private fun worldToLocal(delta: Offset, rotationDeg: Float): Offset {
  val rad = -rotationDeg * PI / 180.0
  val c = cos(rad).toFloat()
  val s = sin(rad).toFloat()
  return Offset(delta.x * c - delta.y * s, delta.x * s + delta.y * c)
}

private fun hitTestHandles(
  screenPt: Offset,
  tr: EvaluatedTransform,
  originX: Float,
  originY: Float,
  scale: Float,
  isCropMode: Boolean,
  handleRadiusPx: Float,
): DragHandleMode {
  val cx = originX + tr.x * scale
  val cy = originY + tr.y * scale
  val hw = (tr.width * tr.scaleX * scale) / 2f
  val hh = (tr.height * tr.scaleY * scale) / 2f

  if (isCropMode) {
    val cropHandles = listOf(
      DragHandleMode.CROP_L to Offset(-hw, 0f),
      DragHandleMode.CROP_R to Offset(hw, 0f),
      DragHandleMode.CROP_T to Offset(0f, -hh),
      DragHandleMode.CROP_B to Offset(0f, hh),
    )
    for ((mode, local) in cropHandles) {
      val pt = localToScreen(local, cx, cy, tr.rotation)
      if (hypot(screenPt.x - pt.x, screenPt.y - pt.y) <= handleRadiusPx) return mode
    }
    return DragHandleMode.NONE
  }

  val rotKnob = localToScreen(Offset(0f, -hh - 34f), cx, cy, tr.rotation)
  if (hypot(screenPt.x - rotKnob.x, screenPt.y - rotKnob.y) <= handleRadiusPx) {
    return DragHandleMode.ROTATE
  }

  val handles = listOf(
    DragHandleMode.RESIZE_TL to Offset(-hw, -hh),
    DragHandleMode.RESIZE_TR to Offset(hw, -hh),
    DragHandleMode.RESIZE_BL to Offset(-hw, hh),
    DragHandleMode.RESIZE_BR to Offset(hw, hh),
    DragHandleMode.RESIZE_T to Offset(0f, -hh),
    DragHandleMode.RESIZE_B to Offset(0f, hh),
    DragHandleMode.RESIZE_L to Offset(-hw, 0f),
    DragHandleMode.RESIZE_R to Offset(hw, 0f),
  )
  for ((mode, local) in handles) {
    val pt = localToScreen(local, cx, cy, tr.rotation)
    if (hypot(screenPt.x - pt.x, screenPt.y - pt.y) <= handleRadiusPx) return mode
  }
  return DragHandleMode.NONE
}

private fun hitTestObject(
  scenePt: Offset,
  objects: List<SceneObject>,
  timeMs: Long,
  projectDurationMs: Long,
  byId: Map<String, SceneObject>,
): SceneObject? {
  val candidates = objects.filter {
    it.type != ObjectType.GROUP &&
      AnimationEvaluator.isObjectVisibleAt(it, timeMs, projectDurationMs, byId)
  }.sortedByDescending { it.zIndex }
  for (obj in candidates) {
    val tr = AnimationEvaluator.evaluateObject(obj, timeMs, byId)
    val local = worldToLocal(scenePt - Offset(tr.x, tr.y), tr.rotation)
    val hw = max(24f, (tr.width * tr.scaleX) / 2f + 12f)
    val hh = max(24f, (tr.height * tr.scaleY) / 2f + 12f)
    if (abs(local.x) <= hw && abs(local.y) <= hh) {
      return obj.parentGroupId?.let { gid -> byId[gid] } ?: obj
    }
  }
  return null
}

private data class SnapResult(val x: Float, val y: Float, val guideX: Float?, val guideY: Float?)

private fun computeSmartSnap(
  x: Float,
  y: Float,
  w: Float,
  h: Float,
  objId: String,
  project: SceneProject,
  timeMs: Long,
): SnapResult {
  val threshold = 14f
  val cw = project.canvasWidth.toFloat()
  val ch = project.canvasHeight.toFloat()
  val byId = project.objects.associateBy { it.id }

  val targetXs = mutableListOf(cw / 2f, cw / 3f, (cw * 2f) / 3f)
  val targetYs = mutableListOf(ch / 2f, ch / 3f, (ch * 2f) / 3f)
  project.objects.filter {
    it.id != objId && it.type != ObjectType.GROUP &&
      AnimationEvaluator.isObjectVisibleAt(it, timeMs, project.durationMs, byId)
  }.forEach { other ->
    val otr = AnimationEvaluator.evaluateObject(other, timeMs, byId)
    targetXs.add(otr.x)
    targetYs.add(otr.y)
  }

  var outX = x
  var guideX: Float? = null
  for (tx in targetXs) {
    if (abs(x - tx) < threshold) {
      outX = tx; guideX = tx; break
    }
    if (abs((x - w / 2f) - tx) < threshold) {
      outX = tx + w / 2f; guideX = tx; break
    }
    if (abs((x + w / 2f) - tx) < threshold) {
      outX = tx - w / 2f; guideX = tx; break
    }
  }

  var outY = y
  var guideY: Float? = null
  for (ty in targetYs) {
    if (abs(y - ty) < threshold) {
      outY = ty; guideY = ty; break
    }
    if (abs((y - h / 2f) - ty) < threshold) {
      outY = ty + h / 2f; guideY = ty; break
    }
    if (abs((y + h / 2f) - ty) < threshold) {
      outY = ty - h / 2f; guideY = ty; break
    }
  }

  return SnapResult(outX, outY, guideX, guideY)
}
