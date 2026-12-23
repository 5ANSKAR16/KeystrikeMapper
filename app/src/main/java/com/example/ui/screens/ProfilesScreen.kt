package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameApp
import com.example.data.model.MappingProfile
import com.example.ui.components.KeycapBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.viewmodel.MainUiState

@Composable
fun ProfilesScreen(
  state: MainUiState,
  onSelectGame: (String) -> Unit,
  onAddGame: (String, String) -> Unit,
  onDeleteGame: (GameApp) -> Unit,
  onRefreshInstalledApps: () -> Unit,
  onLaunchGame: (GameApp) -> Unit,
  onStopSession: () -> Unit,
  onActivateProfile: (String, Boolean) -> Unit,
  onCreateProfile: (String) -> Unit,
  onDuplicateProfile: (MappingProfile) -> Unit,
  onRenameProfile: (MappingProfile, String) -> Unit,
  onDeleteProfile: (MappingProfile) -> Unit,
  onImportJson: () -> Unit,
  onExportJson: (MappingProfile) -> Unit,
  onResetProfile: () -> Unit,
  onOpenEditor: () -> Unit,
  onOpenSetup: () -> Unit,
  onToggleOverlay: () -> Unit
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var showAddGameDialog by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<MappingProfile?>(null) }
  var deleteTarget by remember { mutableStateOf<MappingProfile?>(null) }
  val selectedGame = state.selectedGame
  val visibleProfiles = state.profilesForSelectedGame

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Hero Banner with real generated hardware artwork
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(176.dp)
          .clip(RoundedCornerShape(18.dp))
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_hero_banner_1798019855616),
          contentDescription = "Tactical gaming keyboard and mouse setup",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  Color(0xF00B0E14),
                  Color(0xC00B0E14),
                  Color(0x550B0E14)
                )
              )
            )
        )
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            StatusPill(
              label = when {
                state.armedGamePackage != null && state.isGameInForeground -> "ACTIVE IN GAME"
                state.armedGamePackage != null -> "ARMED"
                state.isAccessibilityEnabled && state.hasOverlayPermission -> "ENGINE READY"
                else -> "SETUP NEEDED"
              },
              active = state.armedGamePackage != null || (state.isAccessibilityEnabled && state.hasOverlayPermission),
              activeColor = if (state.armedGamePackage != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
              inactiveColor = MaterialTheme.colorScheme.primary
            )
            Text(
              text = (selectedGame?.name ?: "FREE FIRE").uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary
            )
          }

          Column {
            Text(
              text = "KEYSTRIKE MAPPER v2.2",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = state.activeProfile?.let { "Active: ${it.name} · ${it.nodes.size} mapped controls" }
                ?: "Select a game profile to start mapping",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onOpenEditor,
              modifier = Modifier.testTag("hero_open_editor_btn"),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
              )
            ) {
              Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Open Editor", style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalButton(
              onClick = {
                if (state.armedGamePackage != null) {
                  onStopSession()
                } else if (selectedGame != null) {
                  onLaunchGame(selectedGame)
                } else {
                  onToggleOverlay()
                }
              },
              modifier = Modifier.testTag("hero_secondary_action_btn"),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
              Icon(
                if (state.armedGamePackage != null) Icons.Default.Close else Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(6.dp))
              Text(
                if (state.armedGamePackage != null) "Stop Session" else "Launch & Map",
                style = MaterialTheme.typography.labelLarge
              )
            }
          }
        }
      }
    }

    // My Games Selector Deck + Add Game
    item {
      SectionHeader(
        title = "My Games",
        subtitle = "Only active when launched from KeyStrike",
        trailing = {
          FilledTonalButton(
            onClick = {
              onRefreshInstalledApps()
              showAddGameDialog = true
            },
            modifier = Modifier.testTag("add_game_btn"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Game", style = MaterialTheme.typography.labelLarge)
          }
        }
      )
    }

    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        state.games.forEach { game ->
          val isSelected = game.packageName == selectedGame?.packageName
          val isArmed = game.packageName == state.armedGamePackage
          Surface(
            onClick = { onSelectGame(game.packageName) },
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isArmed) MaterialTheme.colorScheme.tertiary else if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.testTag("game_chip_${game.packageName}")
          ) {
            Row(
              modifier = Modifier.padding(start = 12.dp, end = if (game.isBuiltIn) 12.dp else 4.dp, top = 8.dp, bottom = 8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                Icons.Default.SportsEsports,
                contentDescription = null,
                tint = if (isArmed) MaterialTheme.colorScheme.tertiary else if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Column {
                Text(
                  text = game.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1
                )
                Text(
                  text = if (isArmed) "ARMED" else "${state.profiles.count { it.gamePackage == game.packageName }} layouts",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isArmed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              if (!game.isBuiltIn) {
                IconButton(
                  onClick = { onDeleteGame(game) },
                  modifier = Modifier.testTag("delete_game_${game.packageName}")
                ) {
                  Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove ${game.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }
          }
        }
      }
    }

    // Live Hardware & Service Status Strip
    item {
      TacticalCard(
        onClick = onOpenSetup,
        borderColor = MaterialTheme.colorScheme.outline
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "PERIPHERALS & SERVICE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = if (state.hardwareDevices.isEmpty()) "No USB/BT detected" else "${state.hardwareDevices.size} connected",
            style = MaterialTheme.typography.labelSmall,
            color = if (state.hardwareDevices.isNotEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StatusPill(
            label = if (state.hasKeyboard) "KBD LIVE" else "NO KBD",
            active = state.hasKeyboard,
            activeColor = MaterialTheme.colorScheme.secondary,
            icon = Icons.Default.Keyboard,
            modifier = Modifier.weight(1f)
          )
          StatusPill(
            label = if (state.hasMouse) "MOUSE LIVE" else "NO MOUSE",
            active = state.hasMouse,
            activeColor = MaterialTheme.colorScheme.secondary,
            icon = Icons.Default.Mouse,
            modifier = Modifier.weight(1f)
          )
          StatusPill(
            label = if (state.isAccessibilityEnabled) "SVC ON" else "SVC OFF",
            active = state.isAccessibilityEnabled,
            activeColor = MaterialTheme.colorScheme.tertiary,
            inactiveColor = MaterialTheme.colorScheme.error,
            icon = Icons.Default.Shield,
            modifier = Modifier.weight(1f)
          )
        }
      }
    }

    // Profile Actions Header
    item {
      SectionHeader(
        title = "${selectedGame?.name ?: "Game"} Profiles",
        subtitle = "Saved locally on device with JSON sharing",
        trailing = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
              onClick = onImportJson,
              modifier = Modifier.testTag("import_json_btn")
            ) {
              Icon(
                Icons.Default.Download,
                contentDescription = "Import profile JSON",
                tint = MaterialTheme.colorScheme.secondary
              )
            }
            FilledTonalButton(
              onClick = { showCreateDialog = true },
              modifier = Modifier.testTag("create_profile_btn"),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("New", style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      )
    }

    // Profile Cards
    items(visibleProfiles, key = { it.id }) { profile ->
      val isActive = profile.id == state.activeProfile?.id
      ProfileCard(
        profile = profile,
        isActive = isActive,
        canDelete = state.profiles.size > 1,
        onSelect = { onActivateProfile(profile.id, false) },
        onEdit = { onActivateProfile(profile.id, true) },
        onDuplicate = { onDuplicateProfile(profile) },
        onRename = { renameTarget = profile },
        onExport = { onExportJson(profile) },
        onReset = {
          onActivateProfile(profile.id, false)
          onResetProfile()
        },
        onDelete = { deleteTarget = profile }
      )
    }

    item {
      Spacer(Modifier.height(16.dp))
    }
  }

  if (showAddGameDialog) {
    AddGameDialog(
      installedApps = state.installedApps,
      existingPackages = state.games.map { it.packageName }.toSet(),
      onAddGame = onAddGame,
      onDismiss = { showAddGameDialog = false }
    )
  }

  if (showCreateDialog) {
    var draftName by remember { mutableStateOf("Custom Layout ${state.profiles.size + 1}") }
    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Create Control Profile", style = MaterialTheme.typography.headlineSmall) },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { draftName = it.take(32) },
          label = { Text("Profile Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_profile_name_input")
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onCreateProfile(draftName)
            showCreateDialog = false
          },
          modifier = Modifier.testTag("confirm_create_profile_btn")
        ) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
      }
    )
  }

  renameTarget?.let { target ->
    var draftName by remember(target.id) { mutableStateOf(target.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Rename Layout", style = MaterialTheme.typography.headlineSmall) },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { draftName = it.take(32) },
          label = { Text("New Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameProfile(target, draftName)
            renameTarget = null
          }
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      }
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Delete Layout?", style = MaterialTheme.typography.headlineSmall) },
      text = {
        Text(
          "Remove \"${target.name}\" and all ${target.nodes.size} mapped controls? Export JSON first if you want a backup.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteProfile(target)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Delete") }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun ProfileCard(
  profile: MappingProfile,
  isActive: Boolean,
  canDelete: Boolean,
  onSelect: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onRename: () -> Unit,
  onExport: () -> Unit,
  onReset: () -> Unit,
  onDelete: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val borderColor by animateColorAsState(
    targetValue = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
    label = "profile_border"
  )

  TacticalCard(
    onClick = onSelect,
    borderColor = borderColor,
    containerColor = if (isActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("profile_card_${profile.id}")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (isActive) {
            Icon(
              Icons.Default.CheckCircle,
              contentDescription = "Active profile",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
          }
          Text(
            text = profile.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(Modifier.height(2.dp))
        Text(
          text = profile.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.testTag("profile_menu_${profile.id}")
        ) {
          Icon(Icons.Default.MoreVert, contentDescription = "Profile options")
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
          DropdownMenuItem(
            text = { Text("Edit Layout") },
            leadingIcon = { Icon(Icons.Default.Edit, null) },
            onClick = { menuExpanded = false; onEdit() }
          )
          DropdownMenuItem(
            text = { Text("Duplicate") },
            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
            onClick = { menuExpanded = false; onDuplicate() }
          )
          DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Default.Edit, null) },
            onClick = { menuExpanded = false; onRename() }
          )
          DropdownMenuItem(
            text = { Text("Export JSON") },
            leadingIcon = { Icon(Icons.Default.Upload, null) },
            onClick = { menuExpanded = false; onExport() }
          )
          DropdownMenuItem(
            text = { Text("Reset Defaults") },
            leadingIcon = { Icon(Icons.Default.RestartAlt, null) },
            onClick = { menuExpanded = false; onReset() }
          )
          if (canDelete) {
            DropdownMenuItem(
              text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
              leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
              onClick = { menuExpanded = false; onDelete() }
            )
          }
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      KeycapBadge(
        text = "${profile.nodes.size} KEYS",
        accent = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
      )
      KeycapBadge(
        text = "X ${"%.2f".format(profile.mouseConfig.xSensitivity)}",
        accent = MaterialTheme.colorScheme.secondary
      )
      KeycapBadge(
        text = profile.aspectPreset.label,
        accent = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.weight(1f))
      OutlinedButton(
        onClick = onEdit,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        border = androidx.compose.foundation.BorderStroke(
          1.dp,
          if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Map", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}
