package com.example.ui.screens

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MouseActionMode
import com.example.data.model.NodeAccent
import com.example.data.model.NodeShape
import com.example.data.model.PresetBindings
import com.example.ui.components.KeycapBadge
import com.example.ui.components.TacticalCard
import com.example.ui.components.toColor

@Composable
fun NodeInspectorPanel(
  node: ControlNode,
  isCapturing: Boolean,
  onStartCapture: () -> Unit,
  onCancelCapture: () -> Unit,
  onUpdate: (ControlNode) -> Unit,
  onBind: (InputBinding) -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit
) {
  var showManualPicker by remember(node.id) { mutableStateOf(false) }
  val accentColor = node.accent.toColor()

  val pulseTransition = rememberInfiniteTransition(label = "bind_pulse")
  val captureBorder by pulseTransition.animateColor(
    initialValue = MaterialTheme.colorScheme.primary,
    targetValue = MaterialTheme.colorScheme.secondary,
    animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
    label = "capture_border"
  )

  TacticalCard(
    borderColor = if (isCapturing) captureBorder else accentColor.copy(alpha = 0.65f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("node_inspector_panel")
  ) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        KeycapBadge(text = node.primaryBinding.label, accent = accentColor)
        Spacer(Modifier.width(10.dp))
        Column {
          Text(
            text = node.actionName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = "${node.type.displayName} · X:${(node.xFraction * 100).toInt()}% Y:${(node.yFraction * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      IconButton(onClick = onClose, modifier = Modifier.testTag("inspector_close_btn")) {
        Icon(Icons.Default.Close, contentDescription = "Close inspector")
      }
    }

    Spacer(Modifier.height(12.dp))

    // Live Binding Capture Controls
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = if (isCapturing) onCancelCapture else onStartCapture,
        modifier = Modifier
          .weight(1f)
          .testTag("bind_capture_btn"),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isCapturing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary
        )
      ) {
        Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          if (isCapturing) "Press Key or Mouse..." else "Assign Input",
          style = MaterialTheme.typography.labelLarge
        )
      }
      OutlinedButton(
        onClick = { showManualPicker = !showManualPicker },
        modifier = Modifier.testTag("manual_bind_picker_btn")
      ) {
        Text(if (showManualPicker) "Hide Keys" else "Pick Key", style = MaterialTheme.typography.labelLarge)
      }
    }

    if (showManualPicker) {
      Spacer(Modifier.height(10.dp))
      Text(
        text = "QUICK KEY / MOUSE PICKER",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        PresetBindings.quickKeys.forEach { binding ->
          val selected = node.primaryBinding.type == binding.type && node.primaryBinding.code == binding.code
          FilterChip(
            selected = selected,
            onClick = { onBind(binding) },
            label = { Text(binding.label, style = MaterialTheme.typography.labelSmall) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary
            )
          )
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    // Label & Action Name
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = node.label,
        onValueChange = { onUpdate(node.copy(label = it.take(8).uppercase())) },
        label = { Text("Badge") },
        singleLine = true,
        modifier = Modifier.weight(0.4f)
      )
      OutlinedTextField(
        value = node.actionName,
        onValueChange = { onUpdate(node.copy(actionName = it.take(28))) },
        label = { Text("Action Name") },
        singleLine = true,
        modifier = Modifier.weight(0.6f)
      )
    }

    // Tap vs Hold toggle for standard buttons (editable anytime even after saving)
    if (node.type == ControlType.SINGLE_TAP || node.type == ControlType.HOLD) {
      Spacer(Modifier.height(12.dp))
      Text(
        text = "TRIGGER MODE (TAP / HOLD)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
      )
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = node.type == ControlType.SINGLE_TAP,
          onClick = { onUpdate(node.copy(type = ControlType.SINGLE_TAP, repeatWhileHeld = false)) },
          label = { Text("Tap (Press)", style = MaterialTheme.typography.labelMedium) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.secondary
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("node_mode_tap_chip")
        )
        FilterChip(
          selected = node.type == ControlType.HOLD,
          onClick = { onUpdate(node.copy(type = ControlType.HOLD)) },
          label = { Text("Hold (While Down)", style = MaterialTheme.typography.labelMedium) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("node_mode_hold_chip")
        )
      }
      if (node.type == ControlType.SINGLE_TAP) {
        Spacer(Modifier.height(4.dp))
        LabeledSlider(
          label = "Tap Duration",
          valueText = "${node.durationMs}ms",
          value = node.durationMs.toFloat(),
          range = 25f..260f,
          onValueChange = { onUpdate(node.copy(durationMs = it.toLong())) }
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Continuous hold (switch on for rapid-tap)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
          )
          Switch(
            checked = node.repeatWhileHeld,
            onCheckedChange = { onUpdate(node.copy(repeatWhileHeld = it)) },
            modifier = Modifier.testTag("node_repeat_switch")
          )
        }
      }
    }

    // Independent Mouse Action Mode for LMB / RMB
    if (node.type == ControlType.LEFT_CLICK || node.type == ControlType.RIGHT_CLICK) {
      Spacer(Modifier.height(12.dp))
      Text(
        text = if (node.type == ControlType.LEFT_CLICK) "LEFT MOUSE BUTTON ACTION" else "RIGHT MOUSE BUTTON ACTION",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
      )
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        MouseActionMode.entries.forEach { mode ->
          FilterChip(
            selected = node.mouseActionMode == mode,
            onClick = { onUpdate(node.copy(mouseActionMode = mode)) },
            label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) }
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Rapid-tap while button held",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Switch(
          checked = node.repeatWhileHeld,
          onCheckedChange = { onUpdate(node.copy(repeatWhileHeld = it)) }
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    // Precise X / Y coordinate nudging
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      CoordinateNudger(
        axis = "X",
        value = node.xFraction,
        onStep = { delta -> onUpdate(node.copy(xFraction = (node.xFraction + delta).coerceIn(0.03f, 0.97f))) },
        modifier = Modifier.weight(1f)
      )
      CoordinateNudger(
        axis = "Y",
        value = node.yFraction,
        onStep = { delta -> onUpdate(node.copy(yFraction = (node.yFraction + delta).coerceIn(0.03f, 0.97f))) },
        modifier = Modifier.weight(1f)
      )
    }

    // Custom Swipe End-Point Controls
    if (node.type == ControlType.CUSTOM_ACTION || node.mouseActionMode == MouseActionMode.CUSTOM) {
      Spacer(Modifier.height(10.dp))
      Text(
        text = "SWIPE TARGET ENDPOINT",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary
      )
      LabeledSlider(
        label = "End X",
        valueText = "${(node.targetXFraction * 100).toInt()}%",
        value = node.targetXFraction,
        range = 0.04f..0.96f,
        onValueChange = { onUpdate(node.copy(targetXFraction = it)) }
      )
      LabeledSlider(
        label = "End Y",
        valueText = "${(node.targetYFraction * 100).toInt()}%",
        value = node.targetYFraction,
        range = 0.04f..0.96f,
        onValueChange = { onUpdate(node.copy(targetYFraction = it)) }
      )
      LabeledSlider(
        label = "Swipe Duration",
        valueText = "${node.durationMs}ms",
        value = node.durationMs.toFloat(),
        range = 60f..800f,
        onValueChange = { onUpdate(node.copy(durationMs = it.toLong())) }
      )
    }

    // Size & Opacity
    LabeledSlider(
      label = "Size",
      valueText = "${node.sizeDp.toInt()}dp",
      value = node.sizeDp,
      range = 34f..96f,
      onValueChange = { onUpdate(node.copy(sizeDp = it)) }
    )
    LabeledSlider(
      label = "Opacity",
      valueText = "${(node.opacity * 100).toInt()}%",
      value = node.opacity,
      range = 0.30f..1.0f,
      onValueChange = { onUpdate(node.copy(opacity = it)) }
    )
    if (node.type == ControlType.JOYSTICK) {
      LabeledSlider(
        label = "Stick Radius",
        valueText = "${(node.joystickRadiusFraction * 100).toInt()}%",
        value = node.joystickRadiusFraction,
        range = 0.06f..0.20f,
        onValueChange = { onUpdate(node.copy(joystickRadiusFraction = it)) }
      )
    }

    // Appearance: Shape & Accent
    Spacer(Modifier.height(6.dp))
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      NodeShape.entries.forEach { shape ->
        FilterChip(
          selected = node.shape == shape,
          onClick = { onUpdate(node.copy(shape = shape)) },
          label = { Text(shape.displayName, style = MaterialTheme.typography.labelSmall) }
        )
      }
    }
    Spacer(Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("Accent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      NodeAccent.entries.forEach { accent ->
        val c = accent.toColor()
        val selected = node.accent == accent
        Surface(
          onClick = { onUpdate(node.copy(accent = accent)) },
          shape = CircleShape,
          color = c,
          border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground) else null
        ) {
          Box(modifier = Modifier.size(30.dp))
        }
      }
    }

    // Duplicate & Delete Actions
    Spacer(Modifier.height(12.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      OutlinedButton(
        onClick = onDuplicate,
        modifier = Modifier
          .weight(1f)
          .testTag("node_duplicate_btn")
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Duplicate", style = MaterialTheme.typography.labelLarge)
      }
      OutlinedButton(
        onClick = onDelete,
        modifier = Modifier
          .weight(1f)
          .testTag("node_delete_btn"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
      ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Delete", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun CoordinateNudger(
  axis: String,
  value: Float,
  onStep: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
      .padding(horizontal = 4.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    IconButton(onClick = { onStep(-0.005f) }) {
      Icon(Icons.Default.Remove, contentDescription = "Decrease $axis", modifier = Modifier.size(16.dp))
    }
    Text(
      text = "$axis ${(value * 100).formatOne()}%",
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground
    )
    IconButton(onClick = { onStep(0.005f) }) {
      Icon(Icons.Default.Add, contentDescription = "Increase $axis", modifier = Modifier.size(16.dp))
    }
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary
      )
    )
  }
}

private fun Float.formatOne(): String = "%.1f".format(this)
