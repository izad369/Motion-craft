package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings

val StudioPaletteColors: List<Int> = listOf(
  0xFFFFFFFF.toInt(),
  0xFF0F172A.toInt(),
  0xFF38BDF8.toInt(),
  0xFF6366F1.toInt(),
  0xFFFF3B5C.toInt(),
  0xFFF59E0B.toInt(),
  0xFF22C55E.toInt(),
  0xFFEC4899.toInt(),
  0xFFA855F7.toInt(),
  0xFF14B8A6.toInt(),
  0xFFFB923C.toInt(),
  0xFFEF4444.toInt(),
  0xFF94A3B8.toInt(),
  0x00000000, // Transparent
)

@Composable
fun ColorSwatchRow(
  selectedColor: Int,
  includeTransparent: Boolean = false,
  onSelectColor: (Int) -> Unit,
  onOpenCustomPicker: (() -> Unit)? = null,
) {
  val list = if (includeTransparent) StudioPaletteColors else StudioPaletteColors.filter { AndroidColor.alpha(it) > 0 }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    list.forEach { argb ->
      val isSel = argb == selectedColor
      val isTrans = AndroidColor.alpha(argb) == 0
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(CircleShape)
          .background(if (isTrans) Color.White else Color(argb))
          .border(
            width = if (isSel) 2.5.dp else 1.dp,
            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            shape = CircleShape,
          )
          .clickable { onSelectColor(argb) },
        contentAlignment = Alignment.Center,
      ) {
        if (isTrans) {
          Text("∅", color = Color(0xFFEF4444), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
      }
    }
    if (onOpenCustomPicker != null) {
      val strings = LocalAppStrings.current
      Box(
        modifier = Modifier
          .height(28.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHighest)
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
          .clickable(onClick = onOpenCustomPicker)
          .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(strings.custom, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
      }
    }
  }
}

@Composable
fun ColorPickerDialog(
  title: String,
  initialColor: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  var r by remember(initialColor) { mutableFloatStateOf(AndroidColor.red(initialColor).toFloat()) }
  var g by remember(initialColor) { mutableFloatStateOf(AndroidColor.green(initialColor).toFloat()) }
  var b by remember(initialColor) { mutableFloatStateOf(AndroidColor.blue(initialColor).toFloat()) }
  var a by remember(initialColor) { mutableFloatStateOf(AndroidColor.alpha(initialColor).toFloat()) }

  val previewArgb = AndroidColor.argb(a.toInt(), r.toInt(), g.toInt(), b.toInt())

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(Color(previewArgb))
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
          )
          Text(
            text = "#%08X".format(previewArgb),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        RgbSliderRow(strings.redShort, r, Color(0xFFEF4444)) { r = it }
        RgbSliderRow(strings.greenShort, g, Color(0xFF22C55E)) { g = it }
        RgbSliderRow(strings.blueShort, b, Color(0xFF3B82F6)) { b = it }
        RgbSliderRow(strings.alphaLabel, a, MaterialTheme.colorScheme.primary) { a = it }
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(previewArgb) }) { Text(strings.apply) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun RgbSliderRow(label: String, value: Float, color: Color, onChange: (Float) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, modifier = Modifier.width(44.dp), style = MaterialTheme.typography.bodySmall)
    Slider(
      value = value,
      onValueChange = onChange,
      valueRange = 0f..255f,
      modifier = Modifier.weight(1f),
      colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color),
    )
    Spacer(Modifier.width(8.dp))
    Text("${value.toInt()}", modifier = Modifier.width(32.dp), style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
fun SectionHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = FontWeight.Bold,
    )
    trailing?.invoke()
  }
}
