package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.absoluteOffset
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.StudioCyan
import kotlin.math.max
import kotlin.math.roundToInt

enum class TutorialTarget {
  CANVAS,
  TOP_TOOLBAR,
  LAYERS_PANEL,
  PROPERTIES_PANEL,
  TIMELINE,
  KEYFRAME_CONTROLS,
  ANIMATION_PRESETS,
  MOTION_RECORDER,
  PROJECT_SAVE_MENU,
  EXPORT_BUTTON,
}

fun tutorialTargetForStep(stepIndex: Int): TutorialTarget = when (stepIndex) {
  0 -> TutorialTarget.CANVAS
  1 -> TutorialTarget.TOP_TOOLBAR
  2 -> TutorialTarget.LAYERS_PANEL
  3 -> TutorialTarget.PROPERTIES_PANEL
  4 -> TutorialTarget.TIMELINE
  5 -> TutorialTarget.KEYFRAME_CONTROLS
  6 -> TutorialTarget.ANIMATION_PRESETS
  7 -> TutorialTarget.MOTION_RECORDER
  8 -> TutorialTarget.PROJECT_SAVE_MENU
  else -> TutorialTarget.EXPORT_BUTTON
}

@Composable
fun OnboardingTutorialOverlay(
  currentStep: Int,
  targetBounds: Map<TutorialTarget, Rect>,
  onStepChange: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val steps = strings.tutorialSteps
  val safeStep = currentStep.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
  val stepCopy = steps.getOrNull(safeStep) ?: return

  val target = tutorialTargetForStep(safeStep)
  val rawRect = targetBounds[target]
    ?: when (target) {
      TutorialTarget.KEYFRAME_CONTROLS,
      TutorialTarget.ANIMATION_PRESETS,
      TutorialTarget.MOTION_RECORDER,
      -> targetBounds[TutorialTarget.PROPERTIES_PANEL]
      TutorialTarget.PROJECT_SAVE_MENU,
      TutorialTarget.EXPORT_BUTTON,
      -> targetBounds[TutorialTarget.TOP_TOOLBAR]
      else -> null
    }

  val density = LocalDensity.current
  val padPx = with(density) { 8.dp.toPx() }
  val cornerPx = with(density) { 14.dp.toPx() }

  val pulse by rememberInfiniteTransition(label = "tutorialPulse").animateFloat(
    initialValue = 0.65f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
    label = "pulseAlpha",
  )

  var cardSize by remember { mutableStateOf(IntSize(840, 420)) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .testTag("onboarding_tutorial_overlay")
      // Consume taps outside card buttons so underlying controls aren't accidentally pressed
      .pointerInput(Unit) {
        detectTapGestures { }
      },
  ) {
    val rootW = with(density) { maxWidth.toPx() }
    val rootH = with(density) { maxHeight.toPx() }

    val highlightRect = remember(rawRect, rootW, rootH, padPx) {
      rawRect?.let { r ->
        Rect(
          left = (r.left - padPx).coerceIn(0f, rootW),
          top = (r.top - padPx).coerceIn(0f, rootH),
          right = (r.right + padPx).coerceIn(0f, rootW),
          bottom = (r.bottom + padPx).coerceIn(0f, rootH),
        )
      }
    }

    // Dimmed Scrim + Clear Spotlight Cutout
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
      drawRect(color = Color.Black.copy(alpha = 0.72f))
      if (highlightRect != null && highlightRect.width > 4f && highlightRect.height > 4f) {
        drawRoundRect(
          color = Color.Transparent,
          topLeft = Offset(highlightRect.left, highlightRect.top),
          size = Size(highlightRect.width, highlightRect.height),
          cornerRadius = CornerRadius(cornerPx, cornerPx),
          blendMode = BlendMode.Clear,
        )
        drawRoundRect(
          color = StudioCyan.copy(alpha = pulse),
          topLeft = Offset(highlightRect.left, highlightRect.top),
          size = Size(highlightRect.width, highlightRect.height),
          cornerRadius = CornerRadius(cornerPx, cornerPx),
          style = Stroke(width = 5f),
        )
      }
    }

    // Smart card placement avoiding the highlighted region & viewport edges
    val marginPx = with(density) { 18.dp.toPx() }
    val cardW = cardSize.width.toFloat().coerceAtLeast(320f)
    val cardH = cardSize.height.toFloat().coerceAtLeast(220f)

    val (cardX, cardY) = remember(highlightRect, rootW, rootH, cardW, cardH, marginPx) {
      if (highlightRect == null) {
        Pair(
          ((rootW - cardW) / 2f).coerceIn(marginPx, max(marginPx, rootW - cardW - marginPx)),
          ((rootH - cardH) / 2f).coerceIn(marginPx, max(marginPx, rootH - cardH - marginPx)),
        )
      } else {
        val gap = marginPx
        val candX = when {
          highlightRect.left > cardW + gap * 2 -> highlightRect.left - cardW - gap
          rootW - highlightRect.right > cardW + gap * 2 -> highlightRect.right + gap
          else -> (highlightRect.center.x - cardW / 2f)
        }
        val candY = when {
          highlightRect.bottom + cardH + gap * 2 <= rootH && highlightRect.height < rootH * 0.55f ->
            highlightRect.bottom + gap
          highlightRect.top - cardH - gap * 2 >= 0f && highlightRect.height < rootH * 0.55f ->
            highlightRect.top - cardH - gap
          else -> (rootH - cardH) / 2f
        }
        Pair(
          candX.coerceIn(marginPx, max(marginPx, rootW - cardW - marginPx)),
          candY.coerceIn(marginPx, max(marginPx, rootH - cardH - marginPx)),
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 10.dp,
      shadowElevation = 14.dp,
      modifier = Modifier
        .absoluteOffset { IntOffset(cardX.roundToInt(), cardY.roundToInt()) }
        .sizeIn(minWidth = 280.dp, maxWidth = 420.dp)
        .border(1.5.dp, StudioCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
        .onSizeChanged { cardSize = it },
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "${strings.tutorialStepOf} ${safeStep + 1} / ${steps.size}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .testTag("tutorial_skip_button")
              .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
          ) {
            Text(strings.tutorialSkip, style = MaterialTheme.typography.labelMedium)
          }
        }

        Text(
          text = stepCopy.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
          text = stepCopy.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (safeStep > 0) {
            OutlinedButton(
              onClick = { onStepChange(safeStep - 1) },
              modifier = Modifier
                .testTag("tutorial_prev_button")
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
              Text(strings.tutorialPrevious)
            }
          } else {
            Spacer(Modifier.width(4.dp))
          }

          val isLast = safeStep >= steps.lastIndex
          Button(
            onClick = {
              if (isLast) onDismiss() else onStepChange(safeStep + 1)
            },
            modifier = Modifier
              .testTag(if (isLast) "tutorial_finish_button" else "tutorial_next_button")
              .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          ) {
            Text(
              text = if (isLast) strings.tutorialFinish else strings.tutorialNext,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
