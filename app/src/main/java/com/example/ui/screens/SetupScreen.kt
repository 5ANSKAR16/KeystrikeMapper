package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.SystemIntegrationHelper
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.viewmodel.MainUiState

@Composable
fun SetupScreen(
  state: MainUiState,
  onRefresh: () -> Unit,
  onToggleOverlay: () -> Unit,
  onTogglePause: () -> Unit,
  onStopSession: () -> Unit,
  onScopedGameOnlyChange: (Boolean) -> Unit,
  onOpacityChange: (Float) -> Unit,
  onShowLabelsChange: (Boolean) -> Unit,
  onAutoCollapseChange: (Boolean) -> Unit,
  onAcceptDisclosure: () -> Unit,
  onLaunchGame: () -> Unit
) {
  val context = LocalContext.current
  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) {
    onToggleOverlay()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Master Overlay & Input Engine Control Card
    item {
      TacticalCard(
        borderColor = if (state.isOverlayRunning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Floating HUD Overlay",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = when {
                state.isOverlayRunning && state.isPaused -> "Overlay active · Mapping paused"
                state.isOverlayRunning && state.isPointerCaptured -> "Overlay active · Pointer captured"
                state.isOverlayRunning -> "Overlay active · Ready for input"
                else -> "Start overlay to display floating HUD pill over Free Fire"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          StatusPill(
            label = if (state.isOverlayRunning) "ON" else "OFF",
            active = state.isOverlayRunning,
            activeColor = MaterialTheme.colorScheme.tertiary
          )
        }

        if (!state.lastTriggeredAction.isNullOrBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Last engine event: ${state.lastTriggeredAction}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
          )
        }

        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = {
              if (!state.isOverlayRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                onToggleOverlay()
              }
            },
            modifier = Modifier
              .weight(1f)
              .testTag("toggle_overlay_service_btn"),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (state.isOverlayRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
            )
          ) {
            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (state.isOverlayRunning) "Stop Overlay" else "Start Overlay",
              style = MaterialTheme.typography.labelLarge
            )
          }
          if (state.isOverlayRunning) {
            FilledTonalButton(
              onClick = onTogglePause,
              modifier = Modifier.testTag("toggle_engine_pause_btn")
            ) {
              Icon(
                if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(4.dp))
              Text(if (state.isPaused) "Resume" else "Pause", style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }

    // Scoped Game-Only Activation Card
    item {
      TacticalCard(
        borderColor = if (state.overlaySettings.scopedGameOnly) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outline
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Game-Only Activation",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = "Overlay and keymapping only show & work when you launch the game from this app. Leaving or closing the game stops working immediately.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Spacer(Modifier.width(8.dp))
          Switch(
            checked = state.overlaySettings.scopedGameOnly,
            onCheckedChange = onScopedGameOnlyChange,
            modifier = Modifier.testTag("scoped_game_only_switch")
          )
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          StatusPill(
            label = when {
              state.armedGamePackage != null && state.isGameInForeground -> "ACTIVE: ${state.armedGameName ?: "GAME"}"
              state.armedGamePackage != null -> "WAITING: ${state.armedGameName ?: "GAME"}"
              else -> "SESSION IDLE"
            },
            active = state.armedGamePackage != null,
            activeColor = if (state.isGameInForeground) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
          )
          if (state.armedGamePackage != null) {
            OutlinedButton(
              onClick = onStopSession,
              modifier = Modifier.testTag("stop_game_session_btn")
            ) {
              Text("Stop Session", style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }

    // Step-by-Step Permission Activation Checklist
    item {
      SectionHeader(
        title = "Authorized Input Setup",
        subtitle = "Required Android permissions for non-root mapping",
        trailing = {
          IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_status_btn")) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh permission status")
          }
        }
      )
    }

    item {
      TacticalCard(
        borderColor = if (state.isAccessibilityEnabled) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outline
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            if (state.isAccessibilityEnabled) Icons.Default.CheckCircle else Icons.Default.AccessibilityNew,
            contentDescription = null,
            tint = if (state.isAccessibilityEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("1. KeyStrike Input Service", style = MaterialTheme.typography.titleMedium)
            Text(
              "Enables Android Accessibility gesture dispatch and physical keyboard filtering.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          OutlinedButton(
            onClick = { SystemIntegrationHelper.openAccessibilitySettings(context) },
            modifier = Modifier.testTag("open_accessibility_settings_btn")
          ) {
            Text(if (state.isAccessibilityEnabled) "Enabled" else "Enable", style = MaterialTheme.typography.labelLarge)
          }
        }
        if (!state.isAccessibilityEnabled) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Tip: If Android 13+ grays out the switch, open App Info → ⋮ (top right) → Allow restricted settings, then enable KeyStrike Input Engine.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )
        }
      }
    }

    item {
      TacticalCard(
        borderColor = if (state.hasOverlayPermission) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outline
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            if (state.hasOverlayPermission) Icons.Default.CheckCircle else Icons.Default.Layers,
            contentDescription = null,
            tint = if (state.hasOverlayPermission) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("2. Display Over Other Apps", style = MaterialTheme.typography.titleMedium)
            Text(
              "Displays the floating HUD pill, keycap guides, and opt-in pointer capture bridge.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          OutlinedButton(
            onClick = { SystemIntegrationHelper.openOverlaySettings(context) },
            modifier = Modifier.testTag("open_overlay_settings_btn")
          ) {
            Text(if (state.hasOverlayPermission) "Granted" else "Grant", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    item {
      TacticalCard(
        borderColor = if (state.installedFreeFirePackage != null) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outline
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp)
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("3. Launch Free Fire", style = MaterialTheme.typography.titleMedium)
            Text(
              state.installedFreeFirePackage?.let { "Detected package: $it" }
                ?: "Install Garena Free Fire or Free Fire MAX to launch directly.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          FilledTonalButton(
            onClick = onLaunchGame,
            enabled = state.installedFreeFirePackage != null,
            modifier = Modifier.testTag("launch_freefire_btn")
          ) {
            Text("Launch", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Connected USB / Bluetooth Hardware List
    item {
      SectionHeader(
        title = "Connected Peripherals",
        subtitle = "Detected live via Android InputManager"
      )
    }

    if (state.hardwareDevices.isEmpty()) {
      item {
        TacticalCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Default.Keyboard,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
              "No external keyboard or mouse detected right now. Connect via USB OTG hub or Bluetooth to see live hardware telemetry.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(state.hardwareDevices, key = { it.deviceId }) { dev ->
        TacticalCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              if (dev.hasMouse) Icons.Default.Mouse else Icons.Default.Keyboard,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(dev.name, style = MaterialTheme.typography.titleSmall)
              Text(
                buildString {
                  if (dev.hasKeyboard) append("Keyboard ")
                  if (dev.hasMouse) append("Mouse ")
                  if (dev.hasGamepad) append("Gamepad ")
                  append("· ID ${dev.deviceId}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            StatusPill(label = "READY", active = true, activeColor = MaterialTheme.colorScheme.tertiary)
          }
        }
      }
    }

    // Overlay Display Preferences
    item {
      TacticalCard {
        Text("OVERLAY APPEARANCE", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("Overlay Opacity", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text("${(state.overlaySettings.overlayOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
          value = state.overlaySettings.overlayOpacity,
          onValueChange = onOpacityChange,
          valueRange = 0.25f..1.0f
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Show Keycap Guide Labels on Screen", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = state.overlaySettings.showKeyLabels,
            onCheckedChange = onShowLabelsChange
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Auto-collapse Pill After Action", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = state.overlaySettings.autoCollapse,
            onCheckedChange = onAutoCollapseChange
          )
        }
      }
    }

    // Mandatory Compatibility & Anti-Cheat Disclosure
    item {
      TacticalCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Default.WarningAmber,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
          )
          Spacer(Modifier.width(8.dp))
          Text(
            "COMPATIBILITY & POLICY NOTICE",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error
          )
        }
        Spacer(Modifier.height(8.dp))
        Text(
          "• Authorized Android Mechanism Only: KeyStrike Mapper uses AccessibilityService gesture dispatch and an opt-in overlay window. It does not require root, Shizuku, modified APKs, or hidden system hooks.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
          "• Mouse Capture Limit: Android blocks non-root apps from reading raw global mouse deltas while another app owns window focus. Activating pointer capture raises a transparent overlay layer that may intercept direct touch until you press the release key (default ESC / F1).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
          "• Anti-Cheat Awareness: Garena Free Fire's Terms of Service restrict third-party automation and unauthorized input tools. Always check current game rules and use at your own discretion.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!state.overlaySettings.disclosureAccepted) {
          Spacer(Modifier.height(10.dp))
          FilledTonalButton(
            onClick = onAcceptDisclosure,
            modifier = Modifier.testTag("accept_disclosure_btn")
          ) {
            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("I Understand", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
