package com.example.data.model

import android.view.KeyEvent
import android.view.MotionEvent
import com.squareup.moshi.JsonClass

enum class ControlType(val displayName: String, val shortLabel: String) {
  SINGLE_TAP("Single Tap", "TAP"),
  HOLD("Hold Button", "HOLD"),
  JOYSTICK("Virtual Joystick", "STICK"),
  MOUSE_LOOK("Mouse-Look Region", "LOOK"),
  LEFT_CLICK("Left Click", "LMB"),
  RIGHT_CLICK("Right Click", "RMB"),
  SCROLL_WHEEL("Scroll Wheel", "SCROLL"),
  MULTI_KEY("Multi-Key Combo", "COMBO"),
  CUSTOM_ACTION("Custom Swipe", "SWIPE")
}

enum class BindingType {
  KEY,
  MOUSE_BUTTON,
  SCROLL_UP,
  SCROLL_DOWN,
  MOUSE_MOVE,
  NONE
}

enum class MouseActionMode(val displayName: String) {
  FIRE("Fire / Shoot"),
  SCOPE("Open Scope"),
  AIM("Aim Down Sight"),
  TAP("Single Tap"),
  HOLD("Hold Touch"),
  CUSTOM("Custom Action")
}

enum class NodeShape(val displayName: String) {
  CIRCLE("Circle"),
  RING("Ring"),
  HEX("Hex"),
  PILL("Pill")
}

enum class NodeAccent(val displayName: String) {
  AMBER("Amber"),
  CYAN("Cyan"),
  EMERALD("Emerald"),
  CRIMSON("Crimson")
}

enum class AspectPreset(val label: String, val ratio: Float?) {
  RATIO_16_9("16:9", 16f / 9f),
  RATIO_19_5_9("19.5:9", 19.5f / 9f),
  RATIO_20_9("20:9", 20f / 9f),
  NATIVE("Device", null)
}

enum class AccelCurve(val label: String) {
  LINEAR("Linear"),
  EXPONENTIAL("Precision"),
  AGGRESSIVE("Snap")
}

@JsonClass(generateAdapter = true)
data class InputBinding(
  val type: BindingType = BindingType.NONE,
  val code: Int = 0,
  val label: String = "UNBOUND"
) {
  companion object {
    const val MOUSE_LEFT = MotionEvent.BUTTON_PRIMARY
    const val MOUSE_RIGHT = MotionEvent.BUTTON_SECONDARY
    const val MOUSE_MIDDLE = MotionEvent.BUTTON_TERTIARY
    const val MOUSE_BACK = MotionEvent.BUTTON_BACK
    const val MOUSE_FORWARD = MotionEvent.BUTTON_FORWARD

    fun key(keyCode: Int): InputBinding = InputBinding(
      type = BindingType.KEY,
      code = keyCode,
      label = formatKeyLabel(keyCode)
    )

    fun mouseButton(button: Int): InputBinding = InputBinding(
      type = BindingType.MOUSE_BUTTON,
      code = button,
      label = when (button) {
        MOUSE_LEFT -> "LMB"
        MOUSE_RIGHT -> "RMB"
        MOUSE_MIDDLE -> "MMB"
        MOUSE_BACK -> "M4"
        MOUSE_FORWARD -> "M5"
        else -> "M$button"
      }
    )

    fun scrollUp(): InputBinding = InputBinding(BindingType.SCROLL_UP, 1, "SCR↑")
    fun scrollDown(): InputBinding = InputBinding(BindingType.SCROLL_DOWN, -1, "SCR↓")
    fun mouseMove(): InputBinding = InputBinding(BindingType.MOUSE_MOVE, 0, "MOUSE")
    fun none(): InputBinding = InputBinding(BindingType.NONE, 0, "UNBOUND")

    fun formatKeyLabel(keyCode: Int): String = when (keyCode) {
      KeyEvent.KEYCODE_SPACE -> "SPACE"
      KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
      KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTRL"
      KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> "ALT"
      KeyEvent.KEYCODE_TAB -> "TAB"
      KeyEvent.KEYCODE_ESCAPE -> "ESC"
      KeyEvent.KEYCODE_ENTER -> "ENTER"
      KeyEvent.KEYCODE_DEL -> "BKSP"
      KeyEvent.KEYCODE_GRAVE -> "`"
      KeyEvent.KEYCODE_DPAD_UP -> "↑"
      KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
      KeyEvent.KEYCODE_DPAD_LEFT -> "←"
      KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
      KeyEvent.KEYCODE_F1 -> "F1"
      KeyEvent.KEYCODE_F2 -> "F2"
      KeyEvent.KEYCODE_F3 -> "F3"
      KeyEvent.KEYCODE_F4 -> "F4"
      else -> KeyEvent.keyCodeToString(keyCode)
        .removePrefix("KEYCODE_")
        .take(6)
    }
  }
}

@JsonClass(generateAdapter = true)
data class MouseLookConfig(
  val enabled: Boolean = true,
  val xSensitivity: Float = 1.35f,
  val ySensitivity: Float = 1.05f,
  val accelerationEnabled: Boolean = true,
  val accelerationFactor: Float = 1.2f,
  val accelCurve: AccelCurve = AccelCurve.LINEAR,
  val smoothing: Float = 0.25f,
  val deadzonePx: Float = 1.5f,
  val invertY: Boolean = false,
  val scrollSensitivity: Float = 1.0f,
  val releaseKeyCode: Int = KeyEvent.KEYCODE_ESCAPE,
  val cursorToggleBinding: InputBinding = InputBinding.key(KeyEvent.KEYCODE_F2),
  val regionLeft: Float = 0.42f,
  val regionTop: Float = 0.12f,
  val regionRight: Float = 0.96f,
  val regionBottom: Float = 0.88f
)

@JsonClass(generateAdapter = true)
data class ControlNode(
  val id: String,
  val profileId: String,
  val type: ControlType,
  val label: String,
  val actionName: String,
  val xFraction: Float,
  val yFraction: Float,
  val targetXFraction: Float = xFraction,
  val targetYFraction: Float = (yFraction - 0.12f).coerceAtLeast(0.05f),
  val sizeDp: Float = 52f,
  val opacity: Float = 0.85f,
  val shape: NodeShape = NodeShape.CIRCLE,
  val accent: NodeAccent = NodeAccent.AMBER,
  val primaryBinding: InputBinding = InputBinding.none(),
  val secondaryBindings: List<InputBinding> = emptyList(),
  val durationMs: Long = 55L,
  val repeatWhileHeld: Boolean = false,
  val joystickRadiusFraction: Float = 0.11f,
  val mouseActionMode: MouseActionMode = MouseActionMode.TAP
)

@JsonClass(generateAdapter = true)
data class GameApp(
  val packageName: String,
  val name: String,
  val isBuiltIn: Boolean = false,
  val addedAt: Long = System.currentTimeMillis()
)

data class InstalledAppInfo(
  val packageName: String,
  val label: String
)

@JsonClass(generateAdapter = true)
data class MappingProfile(
  val id: String,
  val name: String,
  val subtitle: String = "Free Fire Layout",
  val gamePackage: String = "com.dts.freefireth",
  val gameName: String = "Free Fire",
  val isDefault: Boolean = false,
  val isActive: Boolean = false,
  val aspectPreset: AspectPreset = AspectPreset.RATIO_20_9,
  val backgroundUri: String? = null,
  val mouseConfig: MouseLookConfig = MouseLookConfig(),
  val nodes: List<ControlNode> = emptyList(),
  val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class ProfileExportBundle(
  val schemaVersion: Int = 1,
  val appName: String = "KeyStrike Mapper",
  val exportedAt: Long = System.currentTimeMillis(),
  val profile: MappingProfile
)

data class OverlaySettings(
  val overlayOpacity: Float = 0.82f,
  val showKeyLabels: Boolean = true,
  val autoCollapse: Boolean = false,
  val captureModeEnabled: Boolean = false,
  val scopedGameOnly: Boolean = true,
  val disclosureAccepted: Boolean = false,
  val activeProfileId: String? = null,
  val selectedGamePackage: String = "com.dts.freefireth"
)

data class HardwareDeviceInfo(
  val deviceId: Int,
  val name: String,
  val hasKeyboard: Boolean,
  val hasMouse: Boolean,
  val hasGamepad: Boolean,
  val descriptor: String
)

object PresetBindings {
  val quickKeys: List<InputBinding> = listOf(
    InputBinding.mouseButton(InputBinding.MOUSE_LEFT),
    InputBinding.mouseButton(InputBinding.MOUSE_RIGHT),
    InputBinding.mouseButton(InputBinding.MOUSE_MIDDLE),
    InputBinding.scrollUp(),
    InputBinding.scrollDown(),
    InputBinding.key(KeyEvent.KEYCODE_W),
    InputBinding.key(KeyEvent.KEYCODE_A),
    InputBinding.key(KeyEvent.KEYCODE_S),
    InputBinding.key(KeyEvent.KEYCODE_D),
    InputBinding.key(KeyEvent.KEYCODE_SPACE),
    InputBinding.key(KeyEvent.KEYCODE_SHIFT_LEFT),
    InputBinding.key(KeyEvent.KEYCODE_CTRL_LEFT),
    InputBinding.key(KeyEvent.KEYCODE_C),
    InputBinding.key(KeyEvent.KEYCODE_Z),
    InputBinding.key(KeyEvent.KEYCODE_R),
    InputBinding.key(KeyEvent.KEYCODE_F),
    InputBinding.key(KeyEvent.KEYCODE_G),
    InputBinding.key(KeyEvent.KEYCODE_E),
    InputBinding.key(KeyEvent.KEYCODE_Q),
    InputBinding.key(KeyEvent.KEYCODE_V),
    InputBinding.key(KeyEvent.KEYCODE_X),
    InputBinding.key(KeyEvent.KEYCODE_B),
    InputBinding.key(KeyEvent.KEYCODE_M),
    InputBinding.key(KeyEvent.KEYCODE_1),
    InputBinding.key(KeyEvent.KEYCODE_2),
    InputBinding.key(KeyEvent.KEYCODE_3),
    InputBinding.key(KeyEvent.KEYCODE_4),
    InputBinding.key(KeyEvent.KEYCODE_TAB),
    InputBinding.key(KeyEvent.KEYCODE_ESCAPE),
    InputBinding.key(KeyEvent.KEYCODE_F1),
    InputBinding.key(KeyEvent.KEYCODE_F2),
    InputBinding.key(KeyEvent.KEYCODE_F3),
    InputBinding.key(KeyEvent.KEYCODE_F4)
  )

  val cursorToggleOptions: List<InputBinding> = listOf(
    InputBinding.key(KeyEvent.KEYCODE_F2),
    InputBinding.key(KeyEvent.KEYCODE_GRAVE),
    InputBinding.key(KeyEvent.KEYCODE_F1),
    InputBinding.key(KeyEvent.KEYCODE_F3),
    InputBinding.key(KeyEvent.KEYCODE_ESCAPE),
    InputBinding.key(KeyEvent.KEYCODE_CTRL_RIGHT),
    InputBinding.key(KeyEvent.KEYCODE_ALT_RIGHT),
    InputBinding.mouseButton(InputBinding.MOUSE_MIDDLE),
    InputBinding.mouseButton(InputBinding.MOUSE_BACK),
    InputBinding.mouseButton(InputBinding.MOUSE_FORWARD)
  )

  val releaseKeyOptions: List<Pair<Int, String>> = listOf(
    KeyEvent.KEYCODE_ESCAPE to "ESC",
    KeyEvent.KEYCODE_F1 to "F1",
    KeyEvent.KEYCODE_F2 to "F2",
    KeyEvent.KEYCODE_GRAVE to "` (~)",
    KeyEvent.KEYCODE_CTRL_RIGHT to "R-CTRL",
    KeyEvent.KEYCODE_ALT_RIGHT to "R-ALT"
  )
}
