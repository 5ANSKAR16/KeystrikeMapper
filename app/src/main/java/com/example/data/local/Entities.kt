package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.AspectPreset
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MappingProfile
import com.example.data.model.MouseActionMode
import com.example.data.model.MouseLookConfig
import com.example.data.model.NodeAccent
import com.example.data.model.NodeShape
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "games")
data class GameEntity(
  @PrimaryKey val packageName: String,
  val name: String,
  val isBuiltIn: Boolean,
  val addedAt: Long
)

@Entity(tableName = "mapping_profiles")
data class MappingProfileEntity(
  @PrimaryKey val id: String,
  val name: String,
  val subtitle: String,
  val gamePackage: String,
  val gameName: String,
  val isDefault: Boolean,
  val isActive: Boolean,
  val aspectPreset: String,
  val backgroundUri: String?,
  val mouseConfigJson: String,
  val updatedAt: Long
)

@Entity(
  tableName = "control_nodes",
  foreignKeys = [
    ForeignKey(
      entity = MappingProfileEntity::class,
      parentColumns = ["id"],
      childColumns = ["profileId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("profileId")]
)
data class ControlNodeEntity(
  @PrimaryKey val id: String,
  val profileId: String,
  val type: String,
  val label: String,
  val actionName: String,
  val xFraction: Float,
  val yFraction: Float,
  val targetXFraction: Float,
  val targetYFraction: Float,
  val sizeDp: Float,
  val opacity: Float,
  val shape: String,
  val accent: String,
  val primaryBindingJson: String,
  val secondaryBindingsJson: String,
  val durationMs: Long,
  val repeatWhileHeld: Boolean,
  val joystickRadiusFraction: Float,
  val mouseActionMode: String
)

data class ProfileWithNodes(
  @Embedded val profile: MappingProfileEntity,
  @Relation(
    parentColumn = "id",
    entityColumn = "profileId"
  )
  val nodes: List<ControlNodeEntity>
)

object MappingMappers {
  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val mouseConfigAdapter = moshi.adapter(MouseLookConfig::class.java)
  private val bindingAdapter = moshi.adapter(InputBinding::class.java)
  private val bindingListType = Types.newParameterizedType(List::class.java, InputBinding::class.java)
  private val bindingListAdapter = moshi.adapter<List<InputBinding>>(bindingListType)

  fun com.example.data.model.GameApp.toEntity(): GameEntity = GameEntity(
    packageName = packageName,
    name = name,
    isBuiltIn = isBuiltIn,
    addedAt = addedAt
  )

  fun GameEntity.toDomain(): com.example.data.model.GameApp = com.example.data.model.GameApp(
    packageName = packageName,
    name = name,
    isBuiltIn = isBuiltIn,
    addedAt = addedAt
  )

  fun MappingProfile.toEntity(): MappingProfileEntity = MappingProfileEntity(
    id = id,
    name = name,
    subtitle = subtitle,
    gamePackage = gamePackage,
    gameName = gameName,
    isDefault = isDefault,
    isActive = isActive,
    aspectPreset = aspectPreset.name,
    backgroundUri = backgroundUri,
    mouseConfigJson = mouseConfigAdapter.toJson(mouseConfig),
    updatedAt = updatedAt
  )

  fun ControlNode.toEntity(): ControlNodeEntity = ControlNodeEntity(
    id = id,
    profileId = profileId,
    type = type.name,
    label = label,
    actionName = actionName,
    xFraction = xFraction.coerceIn(0.02f, 0.98f),
    yFraction = yFraction.coerceIn(0.02f, 0.98f),
    targetXFraction = targetXFraction.coerceIn(0.02f, 0.98f),
    targetYFraction = targetYFraction.coerceIn(0.02f, 0.98f),
    sizeDp = sizeDp.coerceIn(32f, 120f),
    opacity = opacity.coerceIn(0.2f, 1.0f),
    shape = shape.name,
    accent = accent.name,
    primaryBindingJson = bindingAdapter.toJson(primaryBinding),
    secondaryBindingsJson = bindingListAdapter.toJson(secondaryBindings),
    durationMs = durationMs.coerceIn(15L, 2000L),
    repeatWhileHeld = repeatWhileHeld,
    joystickRadiusFraction = joystickRadiusFraction.coerceIn(0.05f, 0.22f),
    mouseActionMode = mouseActionMode.name
  )

  fun ProfileWithNodes.toDomain(): MappingProfile {
    val parsedMouse = runCatching {
      mouseConfigAdapter.fromJson(profile.mouseConfigJson)
    }.getOrNull() ?: MouseLookConfig()
    val parsedAspect = runCatching {
      AspectPreset.valueOf(profile.aspectPreset)
    }.getOrDefault(AspectPreset.RATIO_20_9)

    return MappingProfile(
      id = profile.id,
      name = profile.name,
      subtitle = profile.subtitle,
      gamePackage = profile.gamePackage,
      gameName = profile.gameName,
      isDefault = profile.isDefault,
      isActive = profile.isActive,
      aspectPreset = parsedAspect,
      backgroundUri = profile.backgroundUri,
      mouseConfig = parsedMouse,
      nodes = nodes.map { it.toDomain() },
      updatedAt = profile.updatedAt
    )
  }

  private fun ControlNodeEntity.toDomain(): ControlNode {
    val parsedPrimary = runCatching {
      bindingAdapter.fromJson(primaryBindingJson)
    }.getOrNull() ?: InputBinding.none()
    val parsedSecondary = runCatching {
      bindingListAdapter.fromJson(secondaryBindingsJson)
    }.getOrNull().orEmpty()

    return ControlNode(
      id = id,
      profileId = profileId,
      type = runCatching { ControlType.valueOf(type) }.getOrDefault(ControlType.SINGLE_TAP),
      label = label,
      actionName = actionName,
      xFraction = xFraction.coerceIn(0.02f, 0.98f),
      yFraction = yFraction.coerceIn(0.02f, 0.98f),
      targetXFraction = targetXFraction.coerceIn(0.02f, 0.98f),
      targetYFraction = targetYFraction.coerceIn(0.02f, 0.98f),
      sizeDp = sizeDp.coerceIn(32f, 120f),
      opacity = opacity.coerceIn(0.2f, 1.0f),
      shape = runCatching { NodeShape.valueOf(shape) }.getOrDefault(NodeShape.CIRCLE),
      accent = runCatching { NodeAccent.valueOf(accent) }.getOrDefault(NodeAccent.AMBER),
      primaryBinding = parsedPrimary,
      secondaryBindings = parsedSecondary,
      durationMs = durationMs.coerceIn(15L, 2000L),
      repeatWhileHeld = repeatWhileHeld,
      joystickRadiusFraction = joystickRadiusFraction.coerceIn(0.05f, 0.22f),
      mouseActionMode = runCatching { MouseActionMode.valueOf(mouseActionMode) }.getOrDefault(MouseActionMode.TAP)
    )
  }
}
