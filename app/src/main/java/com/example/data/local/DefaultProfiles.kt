package com.example.data.local

import android.view.KeyEvent
import com.example.data.model.AccelCurve
import com.example.data.model.AspectPreset
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MappingProfile
import com.example.data.model.MouseActionMode
import com.example.data.model.MouseLookConfig
import com.example.data.model.NodeAccent
import com.example.data.model.NodeShape
import java.util.UUID

object DefaultProfiles {
  const val DEFAULT_ID = "profile_ff_default"
  const val CUSTOM_1_ID = "profile_ff_rusher"
  const val CUSTOM_2_ID = "profile_ff_sniper"
  const val CUSTOM_3_ID = "profile_ff_tablet"
  const val FREE_FIRE_PKG = "com.dts.freefireth"
  const val FREE_FIRE_MAX_PKG = "com.dts.freefiremax"

  fun createSeedGames(): List<com.example.data.model.GameApp> = listOf(
    com.example.data.model.GameApp(
      packageName = FREE_FIRE_PKG,
      name = "Free Fire",
      isBuiltIn = true
    )
  )

  fun createSeedProfiles(): List<MappingProfile> = listOf(
    buildDefaultProfile(),
    buildRusherProfile(),
    buildSniperProfile(),
    buildTabletProfile()
  )

  fun buildDefaultProfile(profileId: String = DEFAULT_ID, name: String = "Default Layout"): MappingProfile {
    return MappingProfile(
      id = profileId,
      name = name,
      subtitle = "Classic Free Fire PC-Style Mapping",
      isDefault = profileId == DEFAULT_ID,
      isActive = profileId == DEFAULT_ID,
      aspectPreset = AspectPreset.RATIO_20_9,
      mouseConfig = MouseLookConfig(
        enabled = true,
        xSensitivity = 1.35f,
        ySensitivity = 1.05f,
        accelerationEnabled = true,
        accelerationFactor = 1.18f,
        accelCurve = AccelCurve.LINEAR,
        smoothing = 0.22f,
        deadzonePx = 1.5f,
        invertY = false,
        releaseKeyCode = KeyEvent.KEYCODE_ESCAPE,
        regionLeft = 0.44f,
        regionTop = 0.14f,
        regionRight = 0.96f,
        regionBottom = 0.86f
      ),
      nodes = buildStandardNodes(profileId)
    )
  }

  private fun buildRusherProfile(): MappingProfile {
    val base = buildStandardNodes(CUSTOM_1_ID).map { node ->
      when (node.actionName) {
        "Fire" -> node.copy(sizeDp = 64f, xFraction = 0.82f, yFraction = 0.68f)
        "Grenade / Gloo" -> node.copy(label = "GLOO", sizeDp = 58f, xFraction = 0.24f, yFraction = 0.69f)
        "Crouch" -> node.copy(xFraction = 0.84f, yFraction = 0.84f)
        else -> node
      }
    }
    return MappingProfile(
      id = CUSTOM_1_ID,
      name = "Custom Layout 1",
      subtitle = "Close-Range Rush · Fast Flick",
      isDefault = false,
      isActive = false,
      aspectPreset = AspectPreset.RATIO_20_9,
      mouseConfig = MouseLookConfig(
        enabled = true,
        xSensitivity = 1.85f,
        ySensitivity = 1.40f,
        accelerationEnabled = true,
        accelerationFactor = 1.35f,
        accelCurve = AccelCurve.AGGRESSIVE,
        smoothing = 0.12f,
        deadzonePx = 1.0f,
        invertY = false,
        releaseKeyCode = KeyEvent.KEYCODE_ESCAPE,
        regionLeft = 0.46f,
        regionTop = 0.12f,
        regionRight = 0.97f,
        regionBottom = 0.86f
      ),
      nodes = base
    )
  }

  private fun buildSniperProfile(): MappingProfile {
    val base = buildStandardNodes(CUSTOM_2_ID).map { node ->
      when (node.actionName) {
        "Scope / Aim" -> node.copy(sizeDp = 60f, accent = NodeAccent.CYAN)
        "Fire" -> node.copy(mouseActionMode = MouseActionMode.FIRE)
        else -> node
      }
    } + ControlNode(
      id = "${CUSTOM_2_ID}_quickswap",
      profileId = CUSTOM_2_ID,
      type = ControlType.MULTI_KEY,
      label = "Q-SWP",
      actionName = "Quick Sniper Swap",
      xFraction = 0.78f,
      yFraction = 0.24f,
      sizeDp = 48f,
      opacity = 0.82f,
      shape = NodeShape.HEX,
      accent = NodeAccent.CYAN,
      primaryBinding = InputBinding.key(KeyEvent.KEYCODE_Q),
      secondaryBindings = listOf(
        InputBinding.key(KeyEvent.KEYCODE_1),
        InputBinding.key(KeyEvent.KEYCODE_2)
      )
    )
    return MappingProfile(
      id = CUSTOM_2_ID,
      name = "Custom Layout 2",
      subtitle = "Sniper Precision · Low Sens",
      isDefault = false,
      isActive = false,
      aspectPreset = AspectPreset.RATIO_19_5_9,
      mouseConfig = MouseLookConfig(
        enabled = true,
        xSensitivity = 0.92f,
        ySensitivity = 0.78f,
        accelerationEnabled = false,
        accelerationFactor = 1.0f,
        accelCurve = AccelCurve.EXPONENTIAL,
        smoothing = 0.35f,
        deadzonePx = 2.0f,
        invertY = false,
        releaseKeyCode = KeyEvent.KEYCODE_F1,
        regionLeft = 0.40f,
        regionTop = 0.14f,
        regionRight = 0.94f,
        regionBottom = 0.86f
      ),
      nodes = base
    )
  }

  private fun buildTabletProfile(): MappingProfile {
    val base = buildStandardNodes(CUSTOM_3_ID).map { node ->
      node.copy(sizeDp = (node.sizeDp + 6f).coerceAtMost(72f))
    }
    return MappingProfile(
      id = CUSTOM_3_ID,
      name = "Custom Layout 3",
      subtitle = "Tablet Wide 16:9 HUD",
      isDefault = false,
      isActive = false,
      aspectPreset = AspectPreset.RATIO_16_9,
      mouseConfig = MouseLookConfig(
        enabled = true,
        xSensitivity = 1.50f,
        ySensitivity = 1.20f,
        accelerationEnabled = true,
        accelerationFactor = 1.15f,
        accelCurve = AccelCurve.LINEAR,
        smoothing = 0.20f,
        deadzonePx = 1.5f,
        invertY = false,
        releaseKeyCode = KeyEvent.KEYCODE_ESCAPE,
        regionLeft = 0.38f,
        regionTop = 0.10f,
        regionRight = 0.95f,
        regionBottom = 0.90f
      ),
      nodes = base
    )
  }

  fun buildStandardNodes(profileId: String): List<ControlNode> {
    fun id(suffix: String) = "${profileId}_$suffix"
    return listOf(
      ControlNode(
        id = id("joystick"),
        profileId = profileId,
        type = ControlType.JOYSTICK,
        label = "WASD",
        actionName = "Movement Joystick",
        xFraction = 0.16f,
        yFraction = 0.72f,
        sizeDp = 76f,
        opacity = 0.86f,
        shape = NodeShape.RING,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_W),
        secondaryBindings = listOf(
          InputBinding.key(KeyEvent.KEYCODE_W),
          InputBinding.key(KeyEvent.KEYCODE_A),
          InputBinding.key(KeyEvent.KEYCODE_S),
          InputBinding.key(KeyEvent.KEYCODE_D)
        ),
        joystickRadiusFraction = 0.10f
      ),
      ControlNode(
        id = id("mouselook"),
        profileId = profileId,
        type = ControlType.MOUSE_LOOK,
        label = "AIM",
        actionName = "Camera Mouse-Look",
        xFraction = 0.67f,
        yFraction = 0.45f,
        sizeDp = 56f,
        opacity = 0.80f,
        shape = NodeShape.HEX,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.mouseMove()
      ),
      ControlNode(
        id = id("lmb_fire"),
        profileId = profileId,
        type = ControlType.LEFT_CLICK,
        label = "FIRE",
        actionName = "Fire",
        xFraction = 0.84f,
        yFraction = 0.70f,
        sizeDp = 60f,
        opacity = 0.92f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.mouseButton(InputBinding.MOUSE_LEFT),
        repeatWhileHeld = true,
        mouseActionMode = MouseActionMode.FIRE
      ),
      ControlNode(
        id = id("rmb_scope"),
        profileId = profileId,
        type = ControlType.RIGHT_CLICK,
        label = "SCOPE",
        actionName = "Scope / Aim",
        xFraction = 0.92f,
        yFraction = 0.47f,
        sizeDp = 54f,
        opacity = 0.90f,
        shape = NodeShape.HEX,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.mouseButton(InputBinding.MOUSE_RIGHT),
        repeatWhileHeld = false,
        mouseActionMode = MouseActionMode.SCOPE
      ),
      ControlNode(
        id = id("jump"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "JUMP",
        actionName = "Jump",
        xFraction = 0.92f,
        yFraction = 0.64f,
        sizeDp = 46f,
        opacity = 0.84f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_SPACE)
      ),
      ControlNode(
        id = id("sprint"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "SPRT",
        actionName = "Sprint",
        xFraction = 0.14f,
        yFraction = 0.48f,
        sizeDp = 44f,
        opacity = 0.82f,
        shape = NodeShape.PILL,
        accent = NodeAccent.EMERALD,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_SHIFT_LEFT)
      ),
      ControlNode(
        id = id("crouch"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "CRCH",
        actionName = "Crouch",
        xFraction = 0.87f,
        yFraction = 0.84f,
        sizeDp = 46f,
        opacity = 0.84f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_C)
      ),
      ControlNode(
        id = id("prone"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "PRNE",
        actionName = "Prone",
        xFraction = 0.77f,
        yFraction = 0.84f,
        sizeDp = 44f,
        opacity = 0.82f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_Z)
      ),
      ControlNode(
        id = id("reload"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "RLD",
        actionName = "Reload",
        xFraction = 0.86f,
        yFraction = 0.22f,
        sizeDp = 46f,
        opacity = 0.86f,
        shape = NodeShape.HEX,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_R)
      ),
      ControlNode(
        id = id("interact"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "USE",
        actionName = "Interact / Pick Up",
        xFraction = 0.65f,
        yFraction = 0.62f,
        sizeDp = 44f,
        opacity = 0.84f,
        shape = NodeShape.PILL,
        accent = NodeAccent.EMERALD,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_F)
      ),
      ControlNode(
        id = id("grenade"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "GRND",
        actionName = "Grenade / Gloo",
        xFraction = 0.28f,
        yFraction = 0.77f,
        sizeDp = 46f,
        opacity = 0.85f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.CRIMSON,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_G)
      ),
      ControlNode(
        id = id("weapon1"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "W1",
        actionName = "Primary Weapon",
        xFraction = 0.74f,
        yFraction = 0.14f,
        sizeDp = 42f,
        opacity = 0.82f,
        shape = NodeShape.PILL,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_1)
      ),
      ControlNode(
        id = id("weapon2"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "W2",
        actionName = "Secondary Weapon",
        xFraction = 0.82f,
        yFraction = 0.14f,
        sizeDp = 42f,
        opacity = 0.82f,
        shape = NodeShape.PILL,
        accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_2)
      ),
      ControlNode(
        id = id("weapon3"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "ML",
        actionName = "Melee Weapon",
        xFraction = 0.90f,
        yFraction = 0.14f,
        sizeDp = 40f,
        opacity = 0.80f,
        shape = NodeShape.PILL,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_3)
      ),
      ControlNode(
        id = id("utility"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "UTIL",
        actionName = "Utility / Medkit",
        xFraction = 0.08f,
        yFraction = 0.62f,
        sizeDp = 44f,
        opacity = 0.82f,
        shape = NodeShape.CIRCLE,
        accent = NodeAccent.EMERALD,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_4)
      ),
      ControlNode(
        id = id("inventory"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "BAG",
        actionName = "Inventory",
        xFraction = 0.08f,
        yFraction = 0.78f,
        sizeDp = 44f,
        opacity = 0.82f,
        shape = NodeShape.HEX,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_TAB)
      ),
      ControlNode(
        id = id("menu"),
        profileId = profileId,
        type = ControlType.SINGLE_TAP,
        label = "MENU",
        actionName = "Menu / Release Cursor",
        xFraction = 0.94f,
        yFraction = 0.08f,
        sizeDp = 38f,
        opacity = 0.78f,
        shape = NodeShape.PILL,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_ESCAPE)
      ),
      ControlNode(
        id = id("scroll_weapon"),
        profileId = profileId,
        type = ControlType.SCROLL_WHEEL,
        label = "SWAP",
        actionName = "Scroll Weapon Cycle",
        xFraction = 0.65f,
        yFraction = 0.14f,
        sizeDp = 42f,
        opacity = 0.78f,
        shape = NodeShape.RING,
        accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.scrollUp(),
        secondaryBindings = listOf(InputBinding.scrollDown())
      )
    )
  }

  fun createNewBlankProfile(
    name: String,
    gamePackage: String = FREE_FIRE_PKG,
    gameName: String = "Free Fire"
  ): MappingProfile {
    val newId = "profile_${UUID.randomUUID().toString().take(8)}"
    return MappingProfile(
      id = newId,
      name = name,
      subtitle = "Custom $gameName Profile",
      gamePackage = gamePackage,
      gameName = gameName,
      isDefault = false,
      isActive = false,
      aspectPreset = AspectPreset.RATIO_20_9,
      mouseConfig = MouseLookConfig(),
      nodes = buildStandardNodes(newId).take(4)
    )
  }
}
