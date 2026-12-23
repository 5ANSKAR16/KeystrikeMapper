package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AccelCurve
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MouseActionMode
import com.example.data.model.MouseLookConfig
import com.example.data.model.PresetBindings
import com.example.ui.components.KeycapBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HudCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import com.example.ui.viewmodel.MainUiState

@Composable
fun MouseScreen(
  state: MainUiState,
  onUpdateMouseConfig: ((MouseLookConfig) -> MouseLookConfig) -> Unit,
  onUpdateMouseButtonMode: (ControlType, MouseActionMode, Boolean?) -> Unit,
  onStartCursorKeyCapture: () -> Unit,
  onCancelCursorKeyCapture: () -> Unit,
  onBindCursorToggleKey: (InputBinding) -> Unit,
  onToggleCapture: () -> Unit,
  onJumpToEditor: () -> Unit
) {
  val profile = state.activeProfile
  if (profile == null) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Loading mouse settings...", style = MaterialTheme.typography.bodyMedium)
    }
    return
  }

  val cfg = profile.mouseConfig
  val lmbNode = profile.nodes.firstOrNull { it.type == ControlType.LEFT_CLICK }
  val rmbNode = profile.nodes.firstOrNull { it.type == ControlType.RIGHT_CLICK }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Master Mouse-Look Control Header
    item {
      TacticalCard(
        borderColor = if (cfg.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              Icons.Default.Mouse,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = "Camera Mouse-Look",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
              )
              Text(
                text = "Saved separately for ${profile.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          Switch(
            checked = cfg.enabled,
            onCheckedChange = { enabled -> onUpdateMouseConfig { it.copy(enabled = enabled) } },
            modifier = Modifier.testTag("mouse_look_master_switch")
          )
        }

        Spacer(Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = onToggleCapture,
            modifier = Modifier
              .weight(1f)
              .testTag("mouse_capture_toggle_btn"),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (state.isCursorHidden) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
              contentColor = if (state.isCursorHidden) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
            )
          ) {
            Icon(
              if (state.isCursorHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
              if (state.isCursorHidden) "Show Cursor" else "Hide Cursor",
              style = MaterialTheme.typography.labelLarge
            )
          }
          IconButton(
            onClick = { onUpdateMouseConfig { MouseLookConfig() } },
            modifier = Modifier.testTag("mouse_reset_btn")
          ) {
            Icon(Icons.Default.RestartAlt, contentDescription = "Reset mouse tuning")
          }
        }
      }
    }

    // Dedicated Cursor Hide / Show Toggle Hotkey Card
    item {
      TacticalCard(
        borderColor = if (state.isCapturingCursorKey) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "CURSOR HIDE / SHOW BUTTON",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = "Press ${cfg.cursorToggleBinding.label} to hide cursor & move camera with mouse while keeping all keys, clicks, and touch active. Press again to show cursor.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Spacer(Modifier.width(8.dp))
          StatusPill(
            label = if (state.isCursorHidden) "HIDDEN" else "VISIBLE",
            active = state.isCursorHidden,
            activeColor = MaterialTheme.colorScheme.secondary,
            inactiveColor = MaterialTheme.colorScheme.tertiary
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          KeycapBadge(
            text = cfg.cursorToggleBinding.label,
            accent = MaterialTheme.colorScheme.secondary
          )
          Button(
            onClick = if (state.isCapturingCursorKey) onCancelCursorKeyCapture else onStartCursorKeyCapture,
            modifier = Modifier
              .weight(1f)
              .testTag("capture_cursor_toggle_key_btn"),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (state.isCapturingCursorKey) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
              contentColor = if (state.isCapturingCursorKey) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
            )
          ) {
            Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (state.isCapturingCursorKey) "Press Key / Mouse..." else "Set Custom Button",
              style = MaterialTheme.typography.labelLarge
            )
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          PresetBindings.cursorToggleOptions.forEach { binding ->
            val selected = cfg.cursorToggleBinding.type == binding.type && cfg.cursorToggleBinding.code == binding.code
            FilterChip(
              selected = selected,
              onClick = { onBindCursorToggleKey(binding) },
              label = { Text(binding.label, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.secondary
              )
            )
          }
        }
      }
    }

    // Independent Left & Right Mouse Button Configuration
    item {
      SectionHeader(
        title = "Mouse Buttons",
        subtitle = "Independently map Left Click & Right Click actions"
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Left Mouse Button Card
        TacticalCard(
          borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
          modifier = Modifier.weight(1f)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            KeycapBadge(text = "LMB", accent = MaterialTheme.colorScheme.primary)
            Icon(
              Icons.Default.GpsFixed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text = lmbNode?.mouseActionMode?.displayName ?: "Not Placed",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = lmbNode?.let { "X:${(it.xFraction * 100).toInt()}% Y:${(it.yFraction * 100).toInt()}%" }
              ?: "Add in Editor",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(Modifier.height(8.dp))
          val modes = listOf(MouseActionMode.FIRE, MouseActionMode.TAP, MouseActionMode.HOLD, MouseActionMode.CUSTOM)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            modes.forEach { mode ->
              FilterChip(
                selected = lmbNode?.mouseActionMode == mode,
                onClick = { onUpdateMouseButtonMode(ControlType.LEFT_CLICK, mode, mode == MouseActionMode.FIRE) },
                label = { Text(mode.name, style = MaterialTheme.typography.labelSmall) }
              )
            }
          }
        }

        // Right Mouse Button Card
        TacticalCard(
          borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
          modifier = Modifier.weight(1f)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            KeycapBadge(text = "RMB", accent = MaterialTheme.colorScheme.secondary)
            Icon(
              Icons.Default.FilterCenterFocus,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp)
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text = rmbNode?.mouseActionMode?.displayName ?: "Not Placed",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = rmbNode?.let { "X:${(it.xFraction * 100).toInt()}% Y:${(it.yFraction * 100).toInt()}%" }
              ?: "Add in Editor",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(Modifier.height(8.dp))
          val modes = listOf(MouseActionMode.SCOPE, MouseActionMode.AIM, MouseActionMode.HOLD, MouseActionMode.CUSTOM)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            modes.forEach { mode ->
              FilterChip(
                selected = rmbNode?.mouseActionMode == mode,
                onClick = { onUpdateMouseButtonMode(ControlType.RIGHT_CLICK, mode, false) },
                label = { Text(mode.name, style = MaterialTheme.typography.labelSmall) }
              )
            }
          }
        }
      }
    }

    // Separate X / Y Sensitivity & Acceleration
    item {
      TacticalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Default.Speed,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "SENSITIVITY & ACCELERATION",
            style = MaterialTheme.typography.labelLarge
          )
        }
        Spacer(Modifier.height(10.dp))

        SensitivitySlider(
          label = "Horizontal (X) Sensitivity",
          valueText = "${"%.2f".format(cfg.xSensitivity)}×",
          value = cfg.xSensitivity,
          range = 0.25f..4.0f,
          accent = MaterialTheme.colorScheme.primary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(xSensitivity = v) } }
        )

        SensitivitySlider(
          label = "Vertical (Y) Sensitivity",
          valueText = "${"%.2f".format(cfg.ySensitivity)}×",
          value = cfg.ySensitivity,
          range = 0.25f..4.0f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(ySensitivity = v) } }
        )

        SensitivitySlider(
          label = "Pointer Smoothing",
          valueText = "${(cfg.smoothing * 100).toInt()}%",
          value = cfg.smoothing,
          range = 0f..0.85f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(smoothing = v) } }
        )

        SensitivitySlider(
          label = "Deadzone Threshold",
          valueText = "${"%.1f".format(cfg.deadzonePx)}px",
          value = cfg.deadzonePx,
          range = 0f..10f,
          accent = MaterialTheme.colorScheme.onSurfaceVariant,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(deadzonePx = v) } }
        )

        SensitivitySlider(
          label = "Scroll Wheel Sensitivity",
          valueText = "${"%.2f".format(cfg.scrollSensitivity)}×",
          value = cfg.scrollSensitivity,
          range = 0.3f..3.0f,
          accent = MaterialTheme.colorScheme.primary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(scrollSensitivity = v) } }
        )

        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Mouse Acceleration", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = cfg.accelerationEnabled,
            onCheckedChange = { enabled -> onUpdateMouseConfig { it.copy(accelerationEnabled = enabled) } }
          )
        }
        if (cfg.accelerationEnabled) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            AccelCurve.entries.forEach { curve ->
              FilterChip(
                selected = cfg.accelCurve == curve,
                onClick = { onUpdateMouseConfig { it.copy(accelCurve = curve) } },
                label = { Text(curve.label, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.primary
                )
              )
            }
          }
          SensitivitySlider(
            label = "Acceleration Factor",
            valueText = "${"%.2f".format(cfg.accelerationFactor)}×",
            value = cfg.accelerationFactor,
            range = 1.0f..2.5f,
            accent = MaterialTheme.colorScheme.primary,
            onValueChange = { v -> onUpdateMouseConfig { it.copy(accelerationFactor = v) } }
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Invert Vertical (Y) Look", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = cfg.invertY,
            onCheckedChange = { inv -> onUpdateMouseConfig { it.copy(invertY = inv) } }
          )
        }
      }
    }

    // Pointer Capture / Release Hotkey
    item {
      TacticalCard {
        Text(
          text = "CAPTURE & RELEASE HOTKEY",
          style = MaterialTheme.typography.labelLarge
        )
        Text(
          text = "Press this key while playing to switch between camera aim lock and free cursor mode.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          PresetBindings.releaseKeyOptions.forEach { (keyCode, label) ->
            FilterChip(
              selected = cfg.releaseKeyCode == keyCode,
              onClick = { onUpdateMouseConfig { it.copy(releaseKeyCode = keyCode) } },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.secondary
              )
            )
          }
        }
      }
    }

    // Adjustable Mouse-Look Region Preview
    item {
      TacticalCard {
        SectionHeader(
          title = "Mouse-Look Region",
          subtitle = "Normalized touch drag area for camera movement"
        )
        Spacer(Modifier.height(10.dp))
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawLine(Color.White.copy(alpha = 0.08f), Offset(w / 2f, 0f), Offset(w / 2f, h))
            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, h / 2f), Offset(w, h / 2f))

            val l = cfg.regionLeft * w
            val t = cfg.regionTop * h
            val r = cfg.regionRight * w
            val b = cfg.regionBottom * h
            drawRect(
              color = HudCyan.copy(alpha = 0.16f),
              topLeft = Offset(l, t),
              size = Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f))
            )
            drawRect(
              color = HudCyan,
              topLeft = Offset(l, t),
              size = Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)),
              style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            )
            drawCircle(
              color = TacticalAmber,
              radius = 8f,
              center = Offset((l + r) / 2f, (t + b) / 2f)
            )
          }
        }
        Spacer(Modifier.height(8.dp))
        SensitivitySlider(
          label = "Left Edge",
          valueText = "${(cfg.regionLeft * 100).toInt()}%",
          value = cfg.regionLeft,
          range = 0.05f..0.75f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(regionLeft = v.coerceAtMost(it.regionRight - 0.12f)) } }
        )
        SensitivitySlider(
          label = "Right Edge",
          valueText = "${(cfg.regionRight * 100).toInt()}%",
          value = cfg.regionRight,
          range = 0.25f..0.98f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(regionRight = v.coerceAtLeast(it.regionLeft + 0.12f)) } }
        )
        SensitivitySlider(
          label = "Top Edge",
          valueText = "${(cfg.regionTop * 100).toInt()}%",
          value = cfg.regionTop,
          range = 0.04f..0.65f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(regionTop = v.coerceAtMost(it.regionBottom - 0.16f)) } }
        )
        SensitivitySlider(
          label = "Bottom Edge",
          valueText = "${(cfg.regionBottom * 100).toInt()}%",
          value = cfg.regionBottom,
          range = 0.30f..0.96f,
          accent = MaterialTheme.colorScheme.secondary,
          onValueChange = { v -> onUpdateMouseConfig { it.copy(regionBottom = v.coerceAtLeast(it.regionTop + 0.16f)) } }
        )
      }
    }

    item { Spacer(Modifier.height(14.dp)) }
  }
}

@Composable
private fun SensitivitySlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  accent: Color,
  onValueChange: (Float) -> Unit
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(
        thumbColor = accent,
        activeTrackColor = accent
      )
    )
  }
}
