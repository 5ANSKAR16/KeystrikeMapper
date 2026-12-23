package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MappingDao {
  @Query("SELECT * FROM games ORDER BY isBuiltIn DESC, addedAt ASC")
  fun observeGames(): Flow<List<GameEntity>>

  @Query("SELECT COUNT(*) FROM games")
  suspend fun countGames(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertGame(game: GameEntity)

  @Query("DELETE FROM games WHERE packageName = :packageName")
  suspend fun deleteGameByPackage(packageName: String)

  @Transaction
  @Query("SELECT * FROM mapping_profiles ORDER BY isActive DESC, isDefault DESC, updatedAt DESC")
  fun observeProfilesWithNodes(): Flow<List<ProfileWithNodes>>

  @Query("SELECT COUNT(*) FROM mapping_profiles")
  suspend fun countProfiles(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProfile(profile: MappingProfileEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNodes(nodes: List<ControlNodeEntity>)

  @Query("DELETE FROM control_nodes WHERE profileId = :profileId")
  suspend fun deleteNodesForProfile(profileId: String)

  @Query("DELETE FROM control_nodes WHERE id = :nodeId")
  suspend fun deleteNodeById(nodeId: String)

  @Query("DELETE FROM mapping_profiles WHERE id = :profileId")
  suspend fun deleteProfileById(profileId: String)

  @Query("DELETE FROM mapping_profiles WHERE gamePackage = :packageName")
  suspend fun deleteProfilesForGame(packageName: String)

  @Query("UPDATE mapping_profiles SET isActive = CASE WHEN id = :profileId THEN 1 ELSE 0 END")
  suspend fun setActiveProfile(profileId: String)

  @Transaction
  suspend fun saveProfileWithNodes(profile: MappingProfileEntity, nodes: List<ControlNodeEntity>) {
    upsertProfile(profile)
    deleteNodesForProfile(profile.id)
    if (nodes.isNotEmpty()) {
      upsertNodes(nodes)
    }
  }
}
