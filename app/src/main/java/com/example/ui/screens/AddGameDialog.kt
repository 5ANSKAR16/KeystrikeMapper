package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InstalledAppInfo

@Composable
fun AddGameDialog(
  installedApps: List<InstalledAppInfo>,
  existingPackages: Set<String>,
  onAddGame: (packageName: String, name: String) -> Unit,
  onDismiss: () -> Unit
) {
  var manualMode by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var manualName by remember { mutableStateOf("") }
  var manualPackage by remember { mutableStateOf("") }

  val filtered = remember(installedApps, searchQuery, existingPackages) {
    installedApps.filter { app ->
      app.packageName !in existingPackages && (
        searchQuery.isBlank() ||
          app.label.contains(searchQuery, ignoreCase = true) ||
          app.packageName.contains(searchQuery, ignoreCase = true)
        )
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          Icons.Default.SportsEsports,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Add Game", style = MaterialTheme.typography.headlineSmall)
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = !manualMode,
            onClick = { manualMode = false },
            label = { Text("Installed Apps") },
            modifier = Modifier.testTag("add_game_tab_installed")
          )
          FilterChip(
            selected = manualMode,
            onClick = { manualMode = true },
            label = { Text("Manual") },
            modifier = Modifier.testTag("add_game_tab_manual")
          )
        }
        Spacer(Modifier.height(10.dp))

        if (!manualMode) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search installed games...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("add_game_search_input")
          )
          Spacer(Modifier.height(8.dp))
          if (filtered.isEmpty()) {
            Text(
              text = if (installedApps.isEmpty()) {
                "No launchable apps detected here. Switch to Manual tab to enter a game name and package ID."
              } else {
                "No matching apps found."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 12.dp)
            )
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              items(filtered, key = { it.packageName }) { app ->
                Surface(
                  onClick = {
                    onAddGame(app.packageName, app.label)
                    onDismiss()
                  },
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_game_item_${app.packageName}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    Icon(
                      Icons.Default.Add,
                      contentDescription = "Add ${app.label}",
                      tint = MaterialTheme.colorScheme.primary
                    )
                  }
                }
              }
            }
          }
        } else {
          OutlinedTextField(
            value = manualName,
            onValueChange = { manualName = it.take(28) },
            label = { Text("Game Name") },
            placeholder = { Text("e.g., PUBG Mobile") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("add_game_manual_name")
          )
          Spacer(Modifier.height(8.dp))
          OutlinedTextField(
            value = manualPackage,
            onValueChange = { manualPackage = it.trim().take(80) },
            label = { Text("Package Name") },
            placeholder = { Text("e.g., com.tencent.ig") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("add_game_manual_pkg")
          )
        }
      }
    },
    confirmButton = {
      if (manualMode) {
        Button(
          onClick = {
            if (manualPackage.contains('.')) {
              onAddGame(manualPackage, manualName.ifBlank { manualPackage.substringAfterLast('.') })
              onDismiss()
            }
          },
          enabled = manualPackage.contains('.') && manualPackage.length >= 5,
          modifier = Modifier.testTag("confirm_add_game_manual_btn")
        ) {
          Text("Add Game")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}
