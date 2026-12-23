package com.example

import android.view.KeyEvent
import com.example.data.local.DefaultProfiles
import com.example.data.local.ProfileJsonCodec
import com.example.data.model.BindingType
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MappingProfile
import com.example.data.model.MouseLookConfig
import com.example.data.model.OverlaySettings
import com.example.engine.EngineRuntimeBridge
import com.example.engine.KeyStrikeInputEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InputEngineLogicTest {

  private val ownPkg = "com.aistudio.keystrike.mapper"

  @Before
  fun setUp() {
    EngineRuntimeBridge.updateOverlaySettings(OverlaySettings(scopedGameOnly = true))
    EngineRuntimeBridge.disarmSession(stopOverlay = false)
    EngineRuntimeBridge.setOverlayRunning(false)
    EngineRuntimeBridge.setPaused(false)
  }

  @After
  fun tearDown() {
    EngineRuntimeBridge.disarmSession(stopOverlay = false)
    EngineRuntimeBridge.setOverlayRunning(false)
    EngineRuntimeBridge.setPaused(false)
  }

  @Test
  fun normalizeKeyCode_mapsRightModifiersToLeft() {
    assertEquals(
      KeyEvent.KEYCODE_SHIFT_LEFT,
      KeyStrikeInputEngine.normalizeKeyCode(KeyEvent.KEYCODE_SHIFT_RIGHT)
    )
    assertEquals(
      KeyEvent.KEYCODE_CTRL_LEFT,
      KeyStrikeInputEngine.normalizeKeyCode(KeyEvent.KEYCODE_CTRL_RIGHT)
    )
    assertEquals(
      KeyEvent.KEYCODE_ALT_LEFT,
      KeyStrikeInputEngine.normalizeKeyCode(KeyEvent.KEYCODE_ALT_RIGHT)
    )
    assertEquals(
      KeyEvent.KEYCODE_W,
      KeyStrikeInputEngine.normalizeKeyCode(KeyEvent.KEYCODE_W)
    )
  }

  @Test
  fun matchesKey_supportsModifierAliasesAndRejectsNonKeyBindings() {
    val shiftLeftBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_SHIFT_LEFT, "SHIFT")
    val ctrlRightBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_CTRL_RIGHT, "CTRL")
    val altLeftBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_ALT_LEFT, "ALT")
    val keyWBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_W, "W")
    val mouseBinding = InputBinding(BindingType.MOUSE_BUTTON, 1, "LMB")
    val scrollBinding = InputBinding(BindingType.SCROLL_UP, 1, "SCR↑")
    val noneBinding = InputBinding.none()

    assertTrue(KeyStrikeInputEngine.matchesKey(shiftLeftBinding, KeyEvent.KEYCODE_SHIFT_LEFT))
    assertTrue(KeyStrikeInputEngine.matchesKey(shiftLeftBinding, KeyEvent.KEYCODE_SHIFT_RIGHT))
    assertTrue(KeyStrikeInputEngine.matchesKey(ctrlRightBinding, KeyEvent.KEYCODE_CTRL_LEFT))
    assertTrue(KeyStrikeInputEngine.matchesKey(altLeftBinding, KeyEvent.KEYCODE_ALT_RIGHT))
    assertTrue(KeyStrikeInputEngine.matchesKey(keyWBinding, KeyEvent.KEYCODE_W))
    assertFalse(KeyStrikeInputEngine.matchesKey(keyWBinding, KeyEvent.KEYCODE_S))
    assertFalse(KeyStrikeInputEngine.matchesKey(mouseBinding, KeyEvent.KEYCODE_W))
    assertFalse(KeyStrikeInputEngine.matchesKey(scrollBinding, KeyEvent.KEYCODE_SPACE))
    assertFalse(KeyStrikeInputEngine.matchesKey(noneBinding, 0))
  }

  @Test
  fun clampCoord_keepsPointsStrictlyInsideScreenBounds() {
    assertEquals(1f, KeyStrikeInputEngine.clampCoord(0f, 1080f), 0.001f)
    assertEquals(1f, KeyStrikeInputEngine.clampCoord(-0.25f, 1080f), 0.001f)
    assertEquals(1079f, KeyStrikeInputEngine.clampCoord(1f, 1080f), 0.001f)
    assertEquals(1079f, KeyStrikeInputEngine.clampCoord(1.5f, 1080f), 0.001f)
    assertEquals(540f, KeyStrikeInputEngine.clampCoord(0.5f, 1080f), 0.001f)
    // Tiny/invalid screen dimensions still return strictly valid coordinate of 1f
    assertEquals(1f, KeyStrikeInputEngine.clampCoord(0.5f, 0f), 0.001f)
    assertEquals(1f, KeyStrikeInputEngine.clampCoord(0.5f, 1f), 0.001f)
  }

  @Test
  fun scopedSession_armSetsActiveImmediatelyAndGraceWindowIgnoresTransientApps() {
    val startMs = 10_000L
    EngineRuntimeBridge.armGameSession("com.example.shooter", "Shooter", nowMs = startMs)

    assertTrue(EngineRuntimeBridge.isGameInForeground.value)
    assertTrue(EngineRuntimeBridge.isEngineAllowedToRun())
    assertTrue(EngineRuntimeBridge.shouldShowOverlay())

    // Transient system packages and intermediate launcher within grace window do not disarm
    EngineRuntimeBridge.onWindowPackageChanged("com.android.systemui", ownPkg, startMs + 500L)
    EngineRuntimeBridge.onWindowPackageChanged("com.google.android.gms", ownPkg, startMs + 1_000L)
    EngineRuntimeBridge.onWindowPackageChanged("com.android.launcher", ownPkg, startMs + 2_000L)
    assertTrue(EngineRuntimeBridge.isEngineAllowedToRun())
    assertEquals("com.example.shooter", EngineRuntimeBridge.armedGamePackage.value)

    // After grace window expires without ever entering game, foreign package disarms
    EngineRuntimeBridge.onWindowPackageChanged("com.android.launcher", ownPkg, startMs + 5_500L)
    assertFalse(EngineRuntimeBridge.isEngineAllowedToRun())
    assertNull(EngineRuntimeBridge.armedGamePackage.value)
  }

  @Test
  fun scopedSession_freeFireAliasMatchesAndOwnPackageDoesNotDisarmWhenCursorHidden() {
    val startMs = 20_000L
    EngineRuntimeBridge.armGameSession(DefaultProfiles.FREE_FIRE_PKG, "Free Fire", nowMs = startMs)
    assertTrue(EngineRuntimeBridge.matchesArmedGame(DefaultProfiles.FREE_FIRE_MAX_PKG))

    // Enter Free Fire MAX variant
    EngineRuntimeBridge.onWindowPackageChanged(DefaultProfiles.FREE_FIRE_MAX_PKG, ownPkg, startMs + 300L)
    assertTrue(EngineRuntimeBridge.isEngineAllowedToRun())

    // Reverse alias check
    EngineRuntimeBridge.armGameSession(DefaultProfiles.FREE_FIRE_MAX_PKG, "Free Fire MAX", nowMs = startMs)
    assertTrue(EngineRuntimeBridge.matchesArmedGame(DefaultProfiles.FREE_FIRE_PKG))
    EngineRuntimeBridge.onWindowPackageChanged(DefaultProfiles.FREE_FIRE_PKG, ownPkg, startMs + 300L)

    // When cursor is hidden, our captureView holds window focus and emits ownPkg — must NOT disarm
    EngineRuntimeBridge.setCursorHidden(true)
    EngineRuntimeBridge.onWindowPackageChanged(ownPkg, ownPkg, startMs + 2_000L)
    EngineRuntimeBridge.syncActiveWindowPackage(ownPkg, ownPkg, startMs + 3_000L)
    assertTrue(EngineRuntimeBridge.isEngineAllowedToRun())
    assertEquals(DefaultProfiles.FREE_FIRE_MAX_PKG, EngineRuntimeBridge.armedGamePackage.value)

    // Switching to another real app after entering game DOES disarm immediately
    EngineRuntimeBridge.onWindowPackageChanged("com.android.settings", ownPkg, startMs + 3_500L)
    assertFalse(EngineRuntimeBridge.isEngineAllowedToRun())
    assertNull(EngineRuntimeBridge.armedGamePackage.value)
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
  }

  @Test
  fun cursorHiddenAndPause_staySynchronized() {
    EngineRuntimeBridge.armGameSession("com.example.game", "Game", nowMs = 1_000L)
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
    assertFalse(EngineRuntimeBridge.isPointerCaptured.value)

    val hidden = EngineRuntimeBridge.toggleCursorHidden()
    assertTrue(hidden)
    assertTrue(EngineRuntimeBridge.isCursorHidden.value)
    assertTrue(EngineRuntimeBridge.isPointerCaptured.value)

    // Pausing clears both cursor hide and pointer capture
    EngineRuntimeBridge.setPaused(true)
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
    assertFalse(EngineRuntimeBridge.isPointerCaptured.value)
    assertFalse(EngineRuntimeBridge.isEngineAllowedToRun())

    EngineRuntimeBridge.setPaused(false)
    assertTrue(EngineRuntimeBridge.isEngineAllowedToRun())
    assertTrue(EngineRuntimeBridge.toggleCursorHidden())
    assertFalse(EngineRuntimeBridge.toggleCursorHidden())
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
    assertFalse(EngineRuntimeBridge.isPointerCaptured.value)
  }

  @Test
  fun profileJsonCodec_roundTripsFieldsAndClampsOutOfRangeValues() {
    val toggleBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_F2, "F2")
    val original = MappingProfile(
      id = "p_orig",
      name = "Rank Push",
      gamePackage = "com.custom.fps",
      gameName = "Custom FPS",
      mouseConfig = MouseLookConfig(
        xSensitivity = 9.9f, // out of range -> clamped to 5.0f
        ySensitivity = 0.01f, // out of range -> clamped to 0.2f
        cursorToggleBinding = toggleBinding,
        regionLeft = 0.0f // clamped to 0.05f
      ),
      nodes = listOf(
        ControlNode(
          id = "n1",
          profileId = "p_orig",
          type = ControlType.SINGLE_TAP,
          label = "Jump",
          actionName = "Jump",
          xFraction = 1.4f, // clamped to 0.97f
          yFraction = -0.2f, // clamped to 0.03f
          durationMs = 5000L, // clamped to 2000L
          primaryBinding = InputBinding(BindingType.KEY, KeyEvent.KEYCODE_SPACE, "SPACE")
        )
      )
    )

    val json = ProfileJsonCodec.exportToJson(original)
    val importedResult = ProfileJsonCodec.importFromJson(json)
    assertTrue(importedResult.isSuccess)
    val imported = importedResult.getOrThrow()

    assertEquals("Rank Push", imported.name)
    assertEquals("com.custom.fps", imported.gamePackage)
    assertEquals("Custom FPS", imported.gameName)
    assertEquals(toggleBinding, imported.mouseConfig.cursorToggleBinding)
    assertEquals(5.0f, imported.mouseConfig.xSensitivity, 0.001f)
    assertEquals(0.2f, imported.mouseConfig.ySensitivity, 0.001f)
    assertEquals(0.05f, imported.mouseConfig.regionLeft, 0.001f)
    assertEquals(1, imported.nodes.size)
    assertEquals(0.97f, imported.nodes[0].xFraction, 0.001f)
    assertEquals(0.03f, imported.nodes[0].yFraction, 0.001f)
    assertEquals(2000L, imported.nodes[0].durationMs)

    assertTrue(ProfileJsonCodec.importFromJson("   ").isFailure)
    assertTrue(ProfileJsonCodec.importFromJson("{not-json}").isFailure)
  }

  @Test
  fun computeLookStep_movesWithinBoundsAndFlagsEdgeReanchor() {
    val mid = KeyStrikeInputEngine.computeLookStep(
      currentX = 700f,
      currentY = 500f,
      deltaX = 45f,
      deltaY = -20f,
      minX = 400f,
      maxX = 1000f,
      minY = 200f,
      maxY = 800f,
      edgeMargin = 18f
    )
    assertEquals(745f, mid.nextX, 0.001f)
    assertEquals(480f, mid.nextY, 0.001f)
    assertFalse(mid.needsReanchor)

    val hitRight = KeyStrikeInputEngine.computeLookStep(
      currentX = 950f,
      currentY = 500f,
      deltaX = 80f,
      deltaY = 0f,
      minX = 400f,
      maxX = 1000f,
      minY = 200f,
      maxY = 800f,
      edgeMargin = 18f
    )
    assertEquals(982f, hitRight.nextX, 0.001f)
    assertEquals(500f, hitRight.nextY, 0.001f)
    assertTrue(hitRight.needsReanchor)

    val hitTop = KeyStrikeInputEngine.computeLookStep(
      currentX = 700f,
      currentY = 225f,
      deltaX = 0f,
      deltaY = -40f,
      minX = 400f,
      maxX = 1000f,
      minY = 200f,
      maxY = 800f,
      edgeMargin = 18f
    )
    assertEquals(218f, hitTop.nextY, 0.001f)
    assertTrue(hitTop.needsReanchor)

    // Tiny region collapses cleanly to midpoint without crashing
    val tiny = KeyStrikeInputEngine.computeLookStep(
      currentX = 500f,
      currentY = 500f,
      deltaX = 10f,
      deltaY = 10f,
      minX = 495f,
      maxX = 505f,
      minY = 495f,
      maxY = 505f,
      edgeMargin = 18f
    )
    assertEquals(500f, tiny.nextX, 0.001f)
    assertEquals(500f, tiny.nextY, 0.001f)
    assertTrue(tiny.needsReanchor)
  }
}
