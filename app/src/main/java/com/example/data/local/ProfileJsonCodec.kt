package com.example.data.local

import com.example.data.model.MappingProfile
import com.example.data.model.ProfileExportBundle
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.UUID

object ProfileJsonCodec {
  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val bundleAdapter = moshi.adapter(ProfileExportBundle::class.java).indent("  ")
  private val profileAdapter = moshi.adapter(MappingProfile::class.java).indent("  ")

  fun exportToJson(profile: MappingProfile): String {
    val bundle = ProfileExportBundle(
      schemaVersion = 1,
      appName = "KeyStrike Mapper",
      exportedAt = System.currentTimeMillis(),
      profile = profile
    )
    return bundleAdapter.toJson(bundle)
  }

  fun importFromJson(rawJson: String): Result<MappingProfile> = runCatching {
    val trimmed = rawJson.trim()
    require(trimmed.isNotEmpty()) { "JSON file is empty." }

    val parsed = runCatching { bundleAdapter.fromJson(trimmed)?.profile }.getOrNull()
      ?: profileAdapter.fromJson(trimmed)
      ?: error("Unrecognized profile JSON format.")

    val newProfileId = "profile_${UUID.randomUUID().toString().take(8)}"
    val sanitizedMouse = parsed.mouseConfig.copy(
      xSensitivity = parsed.mouseConfig.xSensitivity.coerceIn(0.2f, 5.0f),
      ySensitivity = parsed.mouseConfig.ySensitivity.coerceIn(0.2f, 5.0f),
      accelerationFactor = parsed.mouseConfig.accelerationFactor.coerceIn(1.0f, 3.0f),
      smoothing = parsed.mouseConfig.smoothing.coerceIn(0f, 0.9f),
      deadzonePx = parsed.mouseConfig.deadzonePx.coerceIn(0f, 12f),
      scrollSensitivity = parsed.mouseConfig.scrollSensitivity.coerceIn(0.2f, 3.0f),
      regionLeft = parsed.mouseConfig.regionLeft.coerceIn(0.05f, 0.85f),
      regionRight = parsed.mouseConfig.regionRight.coerceIn(0.15f, 0.98f),
      regionTop = parsed.mouseConfig.regionTop.coerceIn(0.02f, 0.80f),
      regionBottom = parsed.mouseConfig.regionBottom.coerceIn(0.20f, 0.98f)
    )
    val sanitizedNodes = parsed.nodes.mapIndexed { idx, node ->
      node.copy(
        id = "${newProfileId}_n$idx",
        profileId = newProfileId,
        xFraction = node.xFraction.coerceIn(0.03f, 0.97f),
        yFraction = node.yFraction.coerceIn(0.03f, 0.97f),
        targetXFraction = node.targetXFraction.coerceIn(0.03f, 0.97f),
        targetYFraction = node.targetYFraction.coerceIn(0.03f, 0.97f),
        sizeDp = node.sizeDp.coerceIn(32f, 120f),
        opacity = node.opacity.coerceIn(0.25f, 1.0f),
        durationMs = node.durationMs.coerceIn(15L, 2000L)
      )
    }

    parsed.copy(
      id = newProfileId,
      name = parsed.name.ifBlank { "Imported Layout" }.take(32),
      isDefault = false,
      isActive = false,
      mouseConfig = sanitizedMouse,
      nodes = sanitizedNodes,
      updatedAt = System.currentTimeMillis()
    )
  }
}
