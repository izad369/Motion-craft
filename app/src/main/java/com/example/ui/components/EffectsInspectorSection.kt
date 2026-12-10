package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.ObjectType
import com.example.model.OutlineDashStyle
import com.example.model.SceneObject
import com.example.viewmodel.formatTimeMs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun ObjectVisibilitySection(
  obj: SceneObject,
  projectDurationMs: Long,
  currentTimeMs: Long,
  onSetTimeRange: (String, Long, Long?, Boolean) -> Unit,
  onAppearAtPlayhead: (String) -> Unit,
  onDisappearAtPlayhead: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val effEnd = obj.effectiveEndTimeMs(projectDurationMs)
  val isFullEnd = obj.endTimeMs == null

  SectionHeader(strings.timelineVisibilityHeader)
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      EffectSlider(
        label = strings.appearAtStart,
        value = obj.startTimeMs.toFloat(),
        range = 0f..max(200f, (effEnd - 150L).toFloat()),
        valueText = formatTimeMs(obj.startTimeMs),
      ) { v ->
        onSetTimeRange(obj.id, v.roundToLong(), obj.endTimeMs, false)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.visibleUntilEnd, style = MaterialTheme.typography.bodySmall)
        Switch(
          checked = isFullEnd,
          onCheckedChange = { full ->
            onSetTimeRange(obj.id, obj.startTimeMs, if (full) null else effEnd.coerceAtLeast(obj.startTimeMs + 200L), true)
          },
        )
      }

      if (!isFullEnd) {
        EffectSlider(
          label = strings.disappearAtEnd,
          value = effEnd.toFloat(),
          range = (obj.startTimeMs + 150L).toFloat()..projectDurationMs.toFloat().coerceAtLeast(obj.startTimeMs + 200f),
          valueText = formatTimeMs(effEnd),
        ) { v ->
          onSetTimeRange(obj.id, obj.startTimeMs, v.roundToLong(), false)
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { onAppearAtPlayhead(obj.id) }, modifier = Modifier.weight(1f)) {
          Text("${strings.startAtPlayhead} ${formatTimeMs(currentTimeMs).take(5)}", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = { onDisappearAtPlayhead(obj.id) }, modifier = Modifier.weight(1f)) {
          Text("${strings.endAtPlayhead} ${formatTimeMs(currentTimeMs).take(5)}", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualEffectsSection(
  obj: SceneObject,
  onUpdate: (Boolean, (SceneObject) -> SceneObject) -> Unit,
  onOpenColorPicker: (String, Int, (Int) -> Unit) -> Unit,
) {
  val strings = LocalAppStrings.current
  val fx = obj.effects
  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  SectionHeader(strings.visualEffectsHeader)

  // Outline Style (Solid / Dashed / Dotted) for Shape or Image
  if (obj.type == ObjectType.SHAPE || obj.type == ObjectType.IMAGE || obj.type == ObjectType.GIF) {
    Text(strings.outlineStyle, style = MaterialTheme.typography.labelSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlineDashStyle.entries.forEach { st ->
        FilterChip(
          selected = fx.outlineDashStyle == st,
          onClick = { onUpdate(true) { it.copy(effects = it.effects.copy(outlineDashStyle = st)) } },
          label = { Text(strings.dashStyleLabels[st] ?: st.label, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }
  }

  // 1. Multi-Color Gradient Fill (Shapes & Text)
  if (obj.type == ObjectType.SHAPE || obj.type == ObjectType.TEXT) {
    EffectCard(
      title = strings.multiColorGradient,
      enabled = fx.gradient.enabled,
      onToggle = { en ->
        onUpdate(true) { it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(enabled = en))) }
      },
    ) {
      val colors = fx.gradient.colors.ifEmpty { listOf(0xFF38BDF8.toInt(), 0xFF6366F1.toInt()) }
      val hasThirdStop = colors.size >= 3
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
          selected = !fx.gradient.isRadial,
          onClick = { onUpdate(true) { it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(isRadial = false))) } },
          label = { Text(strings.linearLabel, style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = fx.gradient.isRadial,
          onClick = { onUpdate(true) { it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(isRadial = true))) } },
          label = { Text(strings.radialLabel, style = MaterialTheme.typography.labelSmall) },
        )
        FilterChip(
          selected = hasThirdStop,
          onClick = {
            onUpdate(true) {
              val nextColors = if (hasThirdStop) colors.take(2) else colors.take(2) + 0xFFEC4899.toInt()
              val nextStops = if (nextColors.size == 3) listOf(0f, 0.5f, 1f) else listOf(0f, 1f)
              it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(colors = nextColors, stops = nextStops)))
            }
          },
          label = { Text(if (hasThirdStop) strings.threeStops else strings.twoStops, style = MaterialTheme.typography.labelSmall) },
        )
      }
      if (!fx.gradient.isRadial) {
        EffectSlider(strings.angleLabel, fx.gradient.angleDeg, 0f..360f, "${fx.gradient.angleDeg.roundToInt()}°") { ang ->
          onUpdate(false) { it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(angleDeg = ang))) }
        }
      }
      colors.forEachIndexed { idx, col ->
        Text("${strings.stopPrefix} ${idx + 1}", style = MaterialTheme.typography.labelSmall)
        ColorSwatchRow(
          selectedColor = col,
          onSelectColor = { c ->
            onUpdate(true) {
              val updated = colors.toMutableList().apply { set(idx, c) }
              it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(colors = updated)))
            }
          },
          onOpenCustomPicker = {
            onOpenColorPicker("${strings.stopPrefix} ${idx + 1}", col) { c ->
              onUpdate(true) {
                val updated = colors.toMutableList().apply { set(idx, c) }
                it.copy(effects = it.effects.copy(gradient = it.effects.gradient.copy(colors = updated)))
              }
            }
          },
        )
      }
    }
  }

  // 2. Bevel (3D raised edge)
  if (obj.type == ObjectType.SHAPE) {
    EffectCard(
      title = strings.bevelTitle,
      enabled = fx.bevel.enabled,
      onToggle = { en ->
        onUpdate(true) { it.copy(effects = it.effects.copy(bevel = it.effects.bevel.copy(enabled = en))) }
      },
    ) {
      EffectSlider(strings.depthLabel, fx.bevel.depth, 2f..32f, "${fx.bevel.depth.roundToInt()} px") { v ->
        onUpdate(false) { it.copy(effects = it.effects.copy(bevel = it.effects.bevel.copy(depth = v))) }
      }
      EffectSlider(strings.lightDirection, fx.bevel.lightAngleDeg, 0f..360f, "${fx.bevel.lightAngleDeg.roundToInt()}°") { v ->
        onUpdate(false) { it.copy(effects = it.effects.copy(bevel = it.effects.bevel.copy(lightAngleDeg = v))) }
      }
      EffectSlider(strings.highlightLabel, fx.bevel.highlightIntensity, 0f..1f, "${(fx.bevel.highlightIntensity * 100).roundToInt()}%") { v ->
        onUpdate(false) { it.copy(effects = it.effects.copy(bevel = it.effects.bevel.copy(highlightIntensity = v))) }
      }
      EffectSlider(strings.shadowLabel, fx.bevel.shadowIntensity, 0f..1f, "${(fx.bevel.shadowIntensity * 100).roundToInt()}%") { v ->
        onUpdate(false) { it.copy(effects = it.effects.copy(bevel = it.effects.bevel.copy(shadowIntensity = v))) }
      }
    }
  }

  // 3. Glow Effect
  EffectCard(
    title = strings.glowTitle,
    enabled = fx.glow.enabled,
    onToggle = { en ->
      onUpdate(true) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(enabled = en))) }
    },
  ) {
    Text(strings.glowColor, style = MaterialTheme.typography.labelSmall)
    ColorSwatchRow(
      selectedColor = fx.glow.color,
      onSelectColor = { c -> onUpdate(true) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(color = c))) } },
      onOpenCustomPicker = {
        onOpenColorPicker(strings.glowColor, fx.glow.color) { c ->
          onUpdate(true) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(color = c))) }
        }
      },
    )
    EffectSlider(strings.radiusLabel, fx.glow.blurRadius, 2f..72f, "${fx.glow.blurRadius.roundToInt()} px") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(blurRadius = v))) }
    }
    EffectSlider(strings.intensityLabel, fx.glow.intensity, 0.1f..1.5f, "${(fx.glow.intensity * 100).roundToInt()}%") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(intensity = v))) }
    }
    EffectSlider(strings.transparencyLabel, 1f - fx.glow.alpha, 0f..0.95f, "${((1f - fx.glow.alpha) * 100).roundToInt()}%") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(glow = it.effects.glow.copy(alpha = (1f - v).coerceIn(0.05f, 1f)))) }
    }
  }

  // 4. Drop Shadow
  EffectCard(
    title = strings.dropShadow,
    enabled = fx.shadow.enabled,
    onToggle = { en ->
      onUpdate(true) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(enabled = en))) }
    },
  ) {
    Text(strings.shadowLabel, style = MaterialTheme.typography.labelSmall)
    ColorSwatchRow(
      selectedColor = fx.shadow.color,
      onSelectColor = { c -> onUpdate(true) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(color = c))) } },
      onOpenCustomPicker = {
        onOpenColorPicker(strings.shadowLabel, fx.shadow.color) { c ->
          onUpdate(true) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(color = c))) }
        }
      },
    )
    EffectSlider(strings.blurRadius, fx.shadow.blurRadius, 0f..60f, "${fx.shadow.blurRadius.roundToInt()} px") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(blurRadius = v))) }
    }
    EffectSlider(strings.offsetX, fx.shadow.offsetX, -60f..60f, "${fx.shadow.offsetX.roundToInt()} px") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(offsetX = v))) }
    }
    EffectSlider(strings.offsetY, fx.shadow.offsetY, -60f..60f, "${fx.shadow.offsetY.roundToInt()} px") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(offsetY = v))) }
    }
    EffectSlider(strings.opacityLabel, fx.shadow.alpha, 0.05f..1f, "${(fx.shadow.alpha * 100).roundToInt()}%") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(shadow = it.effects.shadow.copy(alpha = v))) }
    }
  }

  // 5. Reflection
  EffectCard(
    title = strings.floorReflection,
    enabled = fx.reflection.enabled,
    onToggle = { en ->
      onUpdate(true) { it.copy(effects = it.effects.copy(reflection = it.effects.reflection.copy(enabled = en))) }
    },
  ) {
    EffectSlider(strings.opacityLabel, fx.reflection.alpha, 0.05f..0.85f, "${(fx.reflection.alpha * 100).roundToInt()}%") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(reflection = it.effects.reflection.copy(alpha = v))) }
    }
    EffectSlider(strings.gapLabel, fx.reflection.gapPx, 0f..48f, "${fx.reflection.gapPx.roundToInt()} px") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(reflection = it.effects.reflection.copy(gapPx = v))) }
    }
    EffectSlider(strings.lengthLabel, fx.reflection.heightRatio, 0.15f..1f, "${(fx.reflection.heightRatio * 100).roundToInt()}%") { v ->
      onUpdate(false) { it.copy(effects = it.effects.copy(reflection = it.effects.reflection.copy(heightRatio = v))) }
    }
  }
}

@Composable
private fun EffectCard(
  title: String,
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onToggle(!enabled) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Switch(checked = enabled, onCheckedChange = onToggle)
      }
      if (enabled) {
        content()
      }
    }
  }
}

@Composable
private fun EffectSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  valueText: String,
  onValueChange: (Float) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(valueText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(28.dp),
    )
  }
}
