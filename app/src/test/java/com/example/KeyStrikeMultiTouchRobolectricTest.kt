package com.example

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.data.local.DefaultProfiles
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MappingProfile
import com.example.data.model.MouseActionMode
import com.example.data.model.MouseLookConfig
import com.example.data.model.OverlaySettings
import com.example.engine.EngineRuntimeBridge
import com.example.engine.KeyStrikeAccessibilityService
import com.example.engine.KeyStrikeInputEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KeyStrikeMultiTouchRobolectricTest {

  private data class DispatchedGesture(
    val gesture: GestureDescription,
    val callback: AccessibilityService.GestureResultCallback,
    val handler: Handler
  )

  private lateinit var service: KeyStrikeAccessibilityService
  private lateinit var engine: KeyStrikeInputEngine
  private val dispatched = mutableListOf<DispatchedGesture>()
  private lateinit var testProfile: MappingProfile

  @Before
  fun setUp() {
    dispatched.clear()
    service = Robolectric.setupService(KeyStrikeAccessibilityService::class.java)
    engine = KeyStrikeInputEngine(service)
    engine.displaySizeOverride = 1920f to 1080f
    engine.gestureDispatcher = { gesture, callback, handler ->
      dispatched.add(DispatchedGesture(gesture, callback, handler))
      true
    }

    testProfile = MappingProfile(
      id = "test_ff",
      name = "Test FF",
      gamePackage = DefaultProfiles.FREE_FIRE_PKG,
      gameName = "Free Fire",
      mouseConfig = MouseLookConfig(
        enabled = true,
        xSensitivity = 1.5f,
        ySensitivity = 1.2f,
        accelerationEnabled = false,
        smoothing = 0f,
        deadzonePx = 1f,
        cursorToggleBinding = InputBinding.key(KeyEvent.KEYCODE_F2),
        regionLeft = 0.45f,
        regionTop = 0.15f,
        regionRight = 0.95f,
        regionBottom = 0.85f
      ),
      nodes = listOf(
        ControlNode(
          id = "joy",
          profileId = "test_ff",
          type = ControlType.JOYSTICK,
          label = "Move",
          actionName = "Move",
          xFraction = 0.16f,
          yFraction = 0.72f
        ),
        ControlNode(
          id = "fire",
          profileId = "test_ff",
          type = ControlType.LEFT_CLICK,
          label = "Fire",
          actionName = "Fire",
          xFraction = 0.82f,
          yFraction = 0.68f,
          mouseActionMode = MouseActionMode.FIRE
        ),
        ControlNode(
          id = "jump",
          profileId = "test_ff",
          type = ControlType.SINGLE_TAP,
          label = "Jump",
          actionName = "Jump",
          xFraction = 0.90f,
          yFraction = 0.55f,
          durationMs = 55L,
          primaryBinding = InputBinding.key(KeyEvent.KEYCODE_SPACE)
        ),
        ControlNode(
          id = "sprint",
          profileId = "test_ff",
          type = ControlType.HOLD,
          label = "Sprint",
          actionName = "Sprint",
          xFraction = 0.25f,
          yFraction = 0.40f,
          primaryBinding = InputBinding.key(KeyEvent.KEYCODE_SHIFT_LEFT)
        )
      )
    )

    EngineRuntimeBridge.updateOverlaySettings(OverlaySettings(scopedGameOnly = true))
    EngineRuntimeBridge.updateProfiles(listOf(testProfile), testProfile)
    EngineRuntimeBridge.setOverlayRunning(true)
    EngineRuntimeBridge.armGameSession(DefaultProfiles.FREE_FIRE_PKG, "Free Fire")
  }

  @After
  fun tearDown() {
    engine.cancelAll()
    EngineRuntimeBridge.disarmSession(stopOverlay = false)
    EngineRuntimeBridge.setOverlayRunning(false)
    EngineRuntimeBridge.setPaused(false)
  }

  private fun idleMain() {
    shadowOf(Looper.getMainLooper()).idle()
  }

  private fun completeLatest() {
    val last = dispatched.last()
    last.callback.onCompleted(last.gesture)
    idleMain()
  }

  private fun keyDown(code: Int): KeyEvent = KeyEvent(KeyEvent.ACTION_DOWN, code)
  private fun keyUp(code: Int): KeyEvent = KeyEvent(KeyEvent.ACTION_UP, code)

  @Test
  fun f2TogglesCursorHiddenAndSwallowsBothDownAndUp() {
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)

    // First F2 press hides cursor and swallows both ACTION_DOWN and ACTION_UP
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2)))
    assertTrue(EngineRuntimeBridge.isCursorHidden.value)
    assertTrue(EngineRuntimeBridge.isPointerCaptured.value)
    assertTrue(engine.handleKeyEvent(keyUp(KeyEvent.KEYCODE_F2)))
    assertTrue(EngineRuntimeBridge.isCursorHidden.value)

    // Second F2 press restores cursor and swallows both ACTION_DOWN and ACTION_UP
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2)))
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
    assertFalse(EngineRuntimeBridge.isPointerCaptured.value)
    assertTrue(engine.handleKeyEvent(keyUp(KeyEvent.KEYCODE_F2)))
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
  }

  @Test
  fun mouseMovementIgnoredWhileCursorVisible_andMovesCameraAfterF2() {
    // Cursor visible: mouse move must NOT trigger camera look gesture
    engine.handleMouseDelta(25f, -10f)
    idleMain()
    assertEquals(0, dispatched.size)

    // Press F2 to hide cursor
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2)))
    assertTrue(EngineRuntimeBridge.isCursorHidden.value)

    // Now mouse movement MUST dispatch a continuing camera-look stroke
    engine.handleMouseDelta(25f, -10f)
    idleMain()
    assertEquals(1, dispatched.size)
    val stroke = dispatched[0].gesture.getStroke(0)
    assertTrue("Camera look stroke should continue while aiming", stroke.willContinue())
  }

  @Test
  fun f2CameraLookWorksSimultaneouslyWithWasdLmbFireAndJump() {
    // Hide cursor with F2
    engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2))
    engine.handleKeyEvent(keyUp(KeyEvent.KEYCODE_F2))

    // Simultaneously hold W (joystick), hold LMB (fire), tap Space (jump), and move mouse (look)
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_W)))
    assertTrue(engine.handleMouseButton(MotionEvent.BUTTON_PRIMARY, true))
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_SPACE)))
    engine.handleMouseDelta(30f, -12f)

    idleMain()
    assertEquals(1, dispatched.size)
    // All 4 controls must be batched into ONE synchronized GestureDescription!
    assertEquals(4, dispatched[0].gesture.strokeCount)
    for (i in 0 until 4) {
      assertTrue(dispatched[0].gesture.getStroke(i).willContinue())
    }

    // Complete frame 1 and send another mouse delta -> all 4 stay alive (continued cleanly)
    completeLatest()
    assertTrue(dispatched.size >= 2)
    assertEquals(4, dispatched.last().gesture.strokeCount)

    // Pressing F2 again shows cursor and releases ONLY the camera-look stroke
    // while WASD and LMB remain active!
    engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2))
    assertFalse(EngineRuntimeBridge.isCursorHidden.value)
    completeLatest()
    val liftLookGesture = dispatched.last().gesture
    val continuingCount = (0 until liftLookGesture.strokeCount)
      .count { liftLookGesture.getStroke(it).willContinue() }
    val liftingCount = (0 until liftLookGesture.strokeCount)
      .count { !liftLookGesture.getStroke(it).willContinue() }
    assertTrue("Expected camera look to lift cleanly", liftingCount >= 1)
    assertTrue("Expected WASD and LMB to stay active", continuingCount >= 2)
  }

  @Test
  fun rightShiftTriggersLeftShiftHoldBinding() {
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_SHIFT_RIGHT)))
    idleMain()
    assertEquals(1, dispatched.size)
    assertTrue(dispatched[0].gesture.getStroke(0).willContinue())

    assertTrue(engine.handleKeyEvent(keyUp(KeyEvent.KEYCODE_SHIFT_RIGHT)))
    completeLatest()
    assertEquals(2, dispatched.size)
    assertFalse(dispatched[1].gesture.getStroke(0).willContinue())
  }

  @Test
  fun onCancelledRecoversActiveHoldsWithoutGettingStuck() {
    assertTrue(engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_W)))
    idleMain()
    assertEquals(1, dispatched.size)

    // Simulate OS cancelling the in-flight gesture
    dispatched.last().callback.onCancelled(dispatched.last().gesture)
    idleMain()

    // Engine must automatically re-dispatch the held joystick stroke
    assertEquals(2, dispatched.size)
    assertEquals(1, dispatched[1].gesture.strokeCount)
    assertTrue(dispatched[1].gesture.getStroke(0).willContinue())
  }

  @Test
  fun hugeMouseFlickHitsEdgeAndReanchorsCleanly() {
    engine.handleKeyEvent(keyDown(KeyEvent.KEYCODE_F2))
    // First small move starts look stroke away from center
    engine.handleMouseDelta(40f, 0f)
    idleMain()
    assertEquals(1, dispatched.size)
    assertTrue(dispatched[0].gesture.getStroke(0).willContinue())

    // Huge flick pushes past the right edge of the aim box -> lifts cleanly to re-anchor
    engine.handleMouseDelta(1200f, 0f)
    completeLatest()
    assertEquals(2, dispatched.size)
    assertFalse("Edge flick should lift stroke for clean re-anchor", dispatched[1].gesture.getStroke(0).willContinue())

    // Next frame automatically re-anchors from center with remaining delta
    completeLatest()
    assertTrue("Expected re-anchored continuation gesture", dispatched.size >= 3)
  }
}
