package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.DefaultProfiles
import com.example.data.local.MappingMappers.toDomain
import com.example.data.local.MappingMappers.toEntity
import com.example.data.local.OverlayPreferences
import com.example.data.local.ProfileJsonCodec
import com.example.data.model.ControlNode
import com.example.data.model.GameApp
import com.example.data.model.MappingProfile
import com.example.data.model.MouseLookConfig
import com.example.data.model.OverlaySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MappingRepository(context: Context) {
  private val dao = AppDatabase.getInstance(context).mappingDao()
  private val prefs = OverlayPreferences(context)

  val gamesFlow: Flow<List<GameApp>> = dao.observeGames().map { rows ->
    rows.map { it.toDomain() }
  }

  val profilesFlow: Flow<List<MappingProfile>> = dao.observeProfilesWithNodes().map { rows ->
    rows.map { it.toDomain() }
  }

  val overlaySettingsFlow: Flow<OverlaySettings> = prefs.settingsFlow

  suspend fun ensureSeeded() {
    if (dao.countGames() == 0) {
      DefaultProfiles.createSeedGames().forEach { dao.upsertGame(it.toEntity()) }
    }
    if (dao.countProfiles() == 0) {
      DefaultProfiles.createSeedProfiles().forEach { profile ->
        dao.saveProfileWithNodes(
          profile = profile.toEntity(),
          nodes = profile.nodes.map { it.toEntity() }
        )
      }
      prefs.setActiveProfileId(DefaultProfiles.DEFAULT_ID)
      prefs.setSelectedGamePackage(DefaultProfiles.FREE_FIRE_PKG)
    }
  }

  suspend fun addGame(packageName: String, name: String): GameApp {
    val cleanPkg = packageName.trim()
    val cleanName = name.trim().ifEmpty { cleanPkg.substringAfterLast('.') }
    val game = GameApp(packageName = cleanPkg, name = cleanName, isBuiltIn = false)
    dao.upsertGame(game.toEntity())
    // Auto-create a starter layout for this new game
    val starter = DefaultProfiles.buildDefaultProfile(
      profileId = "profile_${UUID.randomUUID().toString().take(8)}",
      name = "$cleanName Default"
    ).copy(
      subtitle = "Starter layout for $cleanName",
      gamePackage = cleanPkg,
      gameName = cleanName,
      isDefault = false,
      isActive = false
    )
    saveProfile(starter)
    return game
  }

  suspend fun deleteGame(packageName: String) {
    dao.deleteProfilesForGame(packageName)
    dao.deleteGameByPackage(packageName)
  }

  suspend fun selectGame(packageName: String) {
    prefs.setSelectedGamePackage(packageName)
  }

  suspend fun saveProfile(profile: MappingProfile) {
    val updated = profile.copy(updatedAt = System.currentTimeMillis())
    dao.saveProfileWithNodes(
      profile = updated.toEntity(),
      nodes = updated.nodes.map { it.toEntity() }
    )
  }

  suspend fun setActiveProfile(profileId: String) {
    dao.setActiveProfile(profileId)
    prefs.setActiveProfileId(profileId)
  }

  suspend fun createProfile(name: String, gamePackage: String, gameName: String): MappingProfile {
    val profile = DefaultProfiles.createNewBlankProfile(
      name = name.trim().ifEmpty { "Custom Layout" },
      gamePackage = gamePackage,
      gameName = gameName
    )
    saveProfile(profile)
    return profile
  }

  suspend fun duplicateProfile(source: MappingProfile): MappingProfile {
    val newId = "profile_${UUID.randomUUID().toString().take(8)}"
    val cloned = source.copy(
      id = newId,
      name = "${source.name.take(22)} Copy",
      isDefault = false,
      isActive = false,
      nodes = source.nodes.mapIndexed { idx, node ->
        node.copy(id = "${newId}_n$idx", profileId = newId)
      },
      updatedAt = System.currentTimeMillis()
    )
    saveProfile(cloned)
    return cloned
  }

  suspend fun renameProfile(profile: MappingProfile, newName: String) {
    val clean = newName.trim().take(32)
    if (clean.isNotEmpty()) {
      dao.upsertProfile(profile.copy(name = clean, updatedAt = System.currentTimeMillis()).toEntity())
    }
  }

  suspend fun deleteProfile(profileId: String) {
    dao.deleteProfileById(profileId)
  }

  suspend fun resetProfileToDefault(profile: MappingProfile): MappingProfile {
    val fresh = DefaultProfiles.buildDefaultProfile(profile.id, profile.name).copy(
      subtitle = "Default layout for ${profile.gameName}",
      gamePackage = profile.gamePackage,
      gameName = profile.gameName,
      isDefault = profile.isDefault,
      isActive = profile.isActive,
      updatedAt = System.currentTimeMillis()
    )
    saveProfile(fresh)
    return fresh
  }

  suspend fun updateMouseConfig(profile: MappingProfile, config: MouseLookConfig) {
    dao.upsertProfile(profile.copy(mouseConfig = config, updatedAt = System.currentTimeMillis()).toEntity())
  }

  suspend fun upsertNode(node: ControlNode) {
    dao.upsertNodes(listOf(node.toEntity()))
  }

  suspend fun deleteNode(nodeId: String) {
    dao.deleteNodeById(nodeId)
  }

  fun exportProfileJson(profile: MappingProfile): String = ProfileJsonCodec.exportToJson(profile)

  suspend fun importProfileJson(rawJson: String, targetGame: GameApp?): Result<MappingProfile> {
    val result = ProfileJsonCodec.importFromJson(rawJson).map { imported ->
      if (targetGame != null) {
        imported.copy(gamePackage = targetGame.packageName, gameName = targetGame.name)
      } else imported
    }
    result.onSuccess { saveProfile(it) }
    return result
  }

  suspend fun updateOverlayOpacity(value: Float) = prefs.updateOpacity(value)
  suspend fun updateShowKeyLabels(enabled: Boolean) = prefs.updateShowKeyLabels(enabled)
  suspend fun updateAutoCollapse(enabled: Boolean) = prefs.updateAutoCollapse(enabled)
  suspend fun updateCaptureMode(enabled: Boolean) = prefs.updateCaptureMode(enabled)
  suspend fun updateScopedGameOnly(enabled: Boolean) = prefs.updateScopedGameOnly(enabled)
  suspend fun acceptDisclosure() = prefs.setDisclosureAccepted(true)
}
