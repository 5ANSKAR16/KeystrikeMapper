package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.OverlaySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.overlayDataStore: DataStore<Preferences> by preferencesDataStore(name = "keystrike_prefs")

class OverlayPreferences(private val context: Context) {
  private object Keys {
    val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
    val SHOW_KEY_LABELS = booleanPreferencesKey("show_key_labels")
    val AUTO_COLLAPSE = booleanPreferencesKey("auto_collapse")
    val CAPTURE_MODE = booleanPreferencesKey("capture_mode")
    val SCOPED_GAME_ONLY = booleanPreferencesKey("scoped_game_only")
    val DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosure_accepted")
    val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
    val SELECTED_GAME_PKG = stringPreferencesKey("selected_game_pkg")
  }

  val settingsFlow: Flow<OverlaySettings> = context.overlayDataStore.data.map { prefs ->
    OverlaySettings(
      overlayOpacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.82f,
      showKeyLabels = prefs[Keys.SHOW_KEY_LABELS] ?: true,
      autoCollapse = prefs[Keys.AUTO_COLLAPSE] ?: false,
      captureModeEnabled = prefs[Keys.CAPTURE_MODE] ?: false,
      scopedGameOnly = prefs[Keys.SCOPED_GAME_ONLY] ?: true,
      disclosureAccepted = prefs[Keys.DISCLOSURE_ACCEPTED] ?: false,
      activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID],
      selectedGamePackage = prefs[Keys.SELECTED_GAME_PKG] ?: DefaultProfiles.FREE_FIRE_PKG
    )
  }

  suspend fun updateOpacity(value: Float) {
    context.overlayDataStore.edit { it[Keys.OVERLAY_OPACITY] = value.coerceIn(0.25f, 1.0f) }
  }

  suspend fun updateShowKeyLabels(enabled: Boolean) {
    context.overlayDataStore.edit { it[Keys.SHOW_KEY_LABELS] = enabled }
  }

  suspend fun updateAutoCollapse(enabled: Boolean) {
    context.overlayDataStore.edit { it[Keys.AUTO_COLLAPSE] = enabled }
  }

  suspend fun updateCaptureMode(enabled: Boolean) {
    context.overlayDataStore.edit { it[Keys.CAPTURE_MODE] = enabled }
  }

  suspend fun updateScopedGameOnly(enabled: Boolean) {
    context.overlayDataStore.edit { it[Keys.SCOPED_GAME_ONLY] = enabled }
  }

  suspend fun setDisclosureAccepted(accepted: Boolean) {
    context.overlayDataStore.edit { it[Keys.DISCLOSURE_ACCEPTED] = accepted }
  }

  suspend fun setActiveProfileId(id: String) {
    context.overlayDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = id }
  }

  suspend fun setSelectedGamePackage(packageName: String) {
    context.overlayDataStore.edit { it[Keys.SELECTED_GAME_PKG] = packageName }
  }
}
