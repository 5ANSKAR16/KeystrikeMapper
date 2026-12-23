package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import com.example.data.model.AccelCurve
import com.example.data.model.BindingType
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.MouseActionMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

/**
 * Multi-touch Gesture Composer for KeyStrike Mapper.
 *
 * Android's AccessibilityService.dispatchGesture() cancels any previous gesture whenever a new
 * one is dispatched. To allow WASD joystick movement, mouse camera look (when F2 hides cursor),
 * held fire/scope buttons, and simultaneous taps/combos to work together without interrupting
 * one another, all active virtual fingers are tracked as slots and dispatched together in one
 * synchronized GestureDescription frame every FRAME_MS.
 */
class KeyStrikeInputEngine(private val service: AccessibilityService) {
  private val handler = Handler(Looper.getMainLooper())
  private val displayManager = service.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
  private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

  internal var gestureDispatcher: ((GestureDescription, AccessibilityService.GestureResultCallback, Handler) -> Boolean)? = null
  internal var displaySizeOverride: Pair<Float, Float>? = null

  private val heldKeyCodes = mutableSetOf<Int>()
  private val activeRepeatRunnables = mutableMapOf<String, Runnable>()
  private val pendingDelayedRunnables = mutableListOf<Runnable>()

  private data class TouchSlot(
    val id: String,
    var x: Float,
    var y: Float,
    var targetX: Float = x,
    var targetY: Float = y,
    var stroke: GestureDescription.StrokeDescription? = null,
    var releaseRequested: Boolean = false,
    var releaseAtMs: Long = Long.MAX_VALUE,
    var isTap: Boolean = false,
    var tapStarted: Boolean = false
  )

  private val slots = linkedMapOf<String, TouchSlot>()
  private var isGestureInFlight = false
  private var pumpScheduled = false
  private var inFlightWatchdog: Runnable? = null

  // Accumulated mouse-look state (flushed smoothly once per frame)
  private var pendingLookDx = 0f
  private var pendingLookDy = 0f
  private var lastLookInputMs = 0L
  private var smoothDx = 0f
  private var smoothDy = 0f

  // Active joystick state
  private var activeJoystickNode: ControlNode? = null

  companion object {
    private const val FRAME_MS = 28L
    private const val LOOK_IDLE_LIFT_MS = 220L
    private const val WATCHDOG_EXTRA_MS = 140L
    private const val JOYSTICK_SLOT_ID = "__joystick__"
    private const val LOOK_SLOT_ID = "__mouse_look__"
    private const val MAX_STROKES = 10

    fun normalizeKeyCode(keyCode: Int): Int = when (keyCode) {
      KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.KEYCODE_SHIFT_LEFT
      KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.KEYCODE_CTRL_LEFT
      KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.KEYCODE_ALT_LEFT
      else -> keyCode
    }

    fun matchesKey(binding: InputBinding, keyCode: Int): Boolean {
      if (binding.type != BindingType.KEY) return false
      return binding.code == keyCode || normalizeKeyCode(binding.code) == normalizeKeyCode(keyCode)
    }

    fun clampCoord(fraction: Float, maxSize: Float): Float {
      val safeMax = maxSize.coerceAtLeast(2f)
      return (fraction * safeMax).coerceIn(1f, safeMax - 1f)
    }

    data class LookStepResult(
      val nextX: Float,
      val nextY: Float,
      val needsReanchor: Boolean
    )

    fun computeLookStep(
      currentX: Float,
      currentY: Float,
      deltaX: Float,
      deltaY: Float,
      minX: Float,
      maxX: Float,
      minY: Float,
      maxY: Float,
      edgeMargin: Float = 18f
    ): LookStepResult {
      val safeMinX = (minX + edgeMargin).coerceAtMost((minX + maxX) / 2f)
      val safeMaxX = (maxX - edgeMargin).coerceAtLeast((minX + maxX) / 2f)
      val safeMinY = (minY + edgeMargin).coerceAtMost((minY + maxY) / 2f)
      val safeMaxY = (maxY - edgeMargin).coerceAtLeast((minY + maxY) / 2f)
      val rawNextX = currentX + deltaX
      val rawNextY = currentY + deltaY
      val hitEdge = rawNextX <= safeMinX || rawNextX >= safeMaxX ||
        rawNextY <= safeMinY || rawNextY >= safeMaxY
      return LookStepResult(
        nextX = rawNextX.coerceIn(safeMinX, safeMaxX),
        nextY = rawNextY.coerceIn(safeMinY, safeMaxY),
        needsReanchor = hitEdge
      )
    }
  }

  fun handleKeyEvent(event: KeyEvent): Boolean {
    val profile = EngineRuntimeBridge.activeProfile.value ?: return false
    val keyCode = event.keyCode
    val allowed = EngineRuntimeBridge.isEngineAllowedToRun()

    // Dedicated Cursor Hide/Show hotkey (default F2)
    // Swallow both ACTION_DOWN and ACTION_UP so the hotkey never leaks into the game.
    val cursorBind = profile.mouseConfig.cursorToggleBinding
    if (matchesKey(cursorBind, keyCode) && allowed && EngineRuntimeBridge.isOverlayRunning.value) {
      if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
        val nowHidden = EngineRuntimeBridge.toggleCursorHidden()
        if (!nowHidden) {
          releaseMouseLook()
        }
      }
      return true
    }

    // Secondary release / capture hotkey (default ESC)
    val matchesRelease = keyCode == profile.mouseConfig.releaseKeyCode ||
      normalizeKeyCode(keyCode) == normalizeKeyCode(profile.mouseConfig.releaseKeyCode)
    if (matchesRelease && allowed && EngineRuntimeBridge.isOverlayRunning.value) {
      if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
        val nowCaptured = EngineRuntimeBridge.togglePointerCapture()
        if (!nowCaptured) {
          releaseMouseLook()
        }
        EngineRuntimeBridge.recordAction(if (nowCaptured) "CURSOR HIDDEN" else "CURSOR SHOWN")
      }
      return true
    }

    if (!allowed) return false

    // Check joystick directional bindings first
    val joystickNode = profile.nodes.firstOrNull { it.type == ControlType.JOYSTICK }
    if (joystickNode != null && isJoystickKey(joystickNode, keyCode)) {
      if (event.action == KeyEvent.ACTION_DOWN) {
        if (heldKeyCodes.add(keyCode)) {
          updateJoystick(joystickNode)
          EngineRuntimeBridge.recordAction("JOY ${InputBinding.formatKeyLabel(keyCode)}")
        }
      } else if (event.action == KeyEvent.ACTION_UP) {
        heldKeyCodes.remove(keyCode)
        updateJoystick(joystickNode)
      }
      return true
    }

    // Match direct node bindings (with L/R modifier alias normalization)
    val matched = profile.nodes.filter { node -> matchesKey(node.primaryBinding, keyCode) }
    if (matched.isEmpty()) return false

    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
      heldKeyCodes.add(keyCode)
      matched.forEach { triggerNodeDown(it) }
      return true
    } else if (event.action == KeyEvent.ACTION_UP) {
      heldKeyCodes.remove(keyCode)
      matched.forEach { triggerNodeUp(it) }
      return true
    }
    return true
  }

  fun handleMouseButton(button: Int, pressed: Boolean): Boolean {
    val allowed = EngineRuntimeBridge.isEngineAllowedToRun()
    val profile = EngineRuntimeBridge.activeProfile.value ?: return false

    // Dedicated Cursor Hide/Show mouse button hotkey
    val cursorBind = profile.mouseConfig.cursorToggleBinding
    if (cursorBind.type == BindingType.MOUSE_BUTTON && cursorBind.code == button &&
      allowed && EngineRuntimeBridge.isOverlayRunning.value
    ) {
      if (pressed) {
        val nowHidden = EngineRuntimeBridge.toggleCursorHidden()
        if (!nowHidden) {
          releaseMouseLook()
        }
      }
      return true
    }

    if (!allowed) return false

    val matched = profile.nodes.filter { node ->
      (node.primaryBinding.type == BindingType.MOUSE_BUTTON && node.primaryBinding.code == button) ||
        (button == MotionEvent.BUTTON_PRIMARY && node.type == ControlType.LEFT_CLICK &&
          node.primaryBinding.type == BindingType.NONE) ||
        (button == MotionEvent.BUTTON_SECONDARY && node.type == ControlType.RIGHT_CLICK &&
          node.primaryBinding.type == BindingType.NONE)
    }
    if (matched.isEmpty()) return false

    if (pressed) {
      matched.forEach { triggerNodeDown(it) }
    } else {
      matched.forEach { triggerNodeUp(it) }
    }
    return true
  }

  fun handleScroll(scrollY: Float): Boolean {
    if (!EngineRuntimeBridge.isEngineAllowedToRun() || scrollY == 0f) return false
    val profile = EngineRuntimeBridge.activeProfile.value ?: return false
    val up = scrollY > 0f
    val targetType = if (up) BindingType.SCROLL_UP else BindingType.SCROLL_DOWN

    val matched = profile.nodes.filter { node ->
      node.primaryBinding.type == targetType ||
        node.secondaryBindings.any { it.type == targetType }
    }
    if (matched.isEmpty()) return false

    matched.forEach { node ->
      enqueueTap(node.id + "_scr", node.xFraction, node.yFraction, node.durationMs)
      EngineRuntimeBridge.recordAction(if (up) "SCR↑ ${node.label}" else "SCR↓ ${node.label}")
    }
    return true
  }

  fun handleMouseDelta(rawDx: Float, rawDy: Float) {
    if (!EngineRuntimeBridge.isEngineAllowedToRun()) return
    if (!EngineRuntimeBridge.isCursorHidden.value) return
    val profile = EngineRuntimeBridge.activeProfile.value ?: return
    val cfg = profile.mouseConfig
    if (!cfg.enabled) return

    val magnitude = hypot(rawDx, rawDy)
    if (magnitude < cfg.deadzonePx) return

    val accelMultiplier = if (cfg.accelerationEnabled) {
      when (cfg.accelCurve) {
        AccelCurve.LINEAR -> 1f + (magnitude / 45f) * (cfg.accelerationFactor - 1f)
        AccelCurve.EXPONENTIAL -> (magnitude / 20f).coerceAtLeast(0.5f)
          .pow((cfg.accelerationFactor - 1f).coerceAtLeast(0.05f))
        AccelCurve.AGGRESSIVE -> 1f + (magnitude / 24f) * (cfg.accelerationFactor - 0.85f)
      }.coerceIn(0.6f, 3.6f)
    } else 1f

    val yRaw = if (cfg.invertY) -rawDy else rawDy
    pendingLookDx += rawDx * cfg.xSensitivity * accelMultiplier
    pendingLookDy += yRaw * cfg.ySensitivity * accelMultiplier
    lastLookInputMs = SystemClock.uptimeMillis()

    if (abs(rawDx) > 2f || abs(rawDy) > 2f) {
      val dir = if (abs(rawDx) > abs(rawDy)) {
        if (rawDx.sign > 0) "AIM →" else "AIM ←"
      } else {
        if (yRaw.sign > 0) "AIM ↓" else "AIM ↑"
      }
      EngineRuntimeBridge.recordAction(dir)
    }

    schedulePump()
  }

  fun releaseMouseLook() {
    pendingLookDx = 0f
    pendingLookDy = 0f
    smoothDx = 0f
    smoothDy = 0f
    slots[LOOK_SLOT_ID]?.let {
      it.releaseRequested = true
      schedulePump()
    }
  }

  fun cancelAll() {
    heldKeyCodes.clear()
    activeRepeatRunnables.values.forEach { handler.removeCallbacks(it) }
    activeRepeatRunnables.clear()
    pendingDelayedRunnables.forEach { handler.removeCallbacks(it) }
    pendingDelayedRunnables.clear()
    inFlightWatchdog?.let { handler.removeCallbacks(it) }
    inFlightWatchdog = null
    slots.clear()
    pendingLookDx = 0f
    pendingLookDy = 0f
    smoothDx = 0f
    smoothDy = 0f
    activeJoystickNode = null
    isGestureInFlight = false
    pumpScheduled = false
  }

  private fun triggerNodeDown(node: ControlNode) {
    EngineRuntimeBridge.recordAction("${node.primaryBinding.label} · ${node.label}")
    when (node.type) {
      ControlType.SINGLE_TAP, ControlType.SCROLL_WHEEL -> {
        enqueueTap(node.id, node.xFraction, node.yFraction, node.durationMs)
      }
      ControlType.HOLD -> {
        if (node.repeatWhileHeld) startRapidTap(node) else startHoldSlot(node)
      }
      ControlType.LEFT_CLICK, ControlType.RIGHT_CLICK -> {
        when (node.mouseActionMode) {
          MouseActionMode.FIRE, MouseActionMode.HOLD -> {
            if (node.repeatWhileHeld) startRapidTap(node) else startHoldSlot(node)
          }
          MouseActionMode.CUSTOM -> {
            enqueueSwipe(
              node.id,
              node.xFraction, node.yFraction,
              node.targetXFraction, node.targetYFraction,
              node.durationMs.coerceAtLeast(120L)
            )
          }
          MouseActionMode.SCOPE, MouseActionMode.AIM, MouseActionMode.TAP -> {
            enqueueTap(node.id, node.xFraction, node.yFraction, node.durationMs)
          }
        }
      }
      ControlType.CUSTOM_ACTION -> {
        enqueueSwipe(
          node.id,
          node.xFraction, node.yFraction,
          node.targetXFraction, node.targetYFraction,
          node.durationMs.coerceAtLeast(120L)
        )
      }
      ControlType.MULTI_KEY -> {
        enqueueTap(node.id, node.xFraction, node.yFraction, node.durationMs)
        val profile = EngineRuntimeBridge.activeProfile.value ?: return
        node.secondaryBindings.forEachIndexed { idx, binding ->
          val targetNode = profile.nodes.firstOrNull {
            it.primaryBinding.type == binding.type && it.primaryBinding.code == binding.code
          }
          if (targetNode != null) {
            val r = Runnable {
              enqueueTap("${targetNode.id}_combo_$idx", targetNode.xFraction, targetNode.yFraction, targetNode.durationMs)
            }
            pendingDelayedRunnables.add(r)
            handler.postDelayed(r, (idx + 1) * 75L)
          }
        }
      }
      ControlType.JOYSTICK, ControlType.MOUSE_LOOK -> Unit
    }
  }

  private fun triggerNodeUp(node: ControlNode) {
    activeRepeatRunnables.remove(node.id)?.let { handler.removeCallbacks(it) }
    slots[node.id]?.let { slot ->
      if (!slot.isTap) {
        slot.releaseRequested = true
        schedulePump()
      }
    }
  }

  private fun startHoldSlot(node: ControlNode) {
    val (w, h) = getDisplaySize()
    val x = clampCoord(node.xFraction, w)
    val y = clampCoord(node.yFraction, h)
    val existing = slots[node.id]
    if (existing != null) {
      existing.targetX = x
      existing.targetY = y
      existing.releaseRequested = false
      existing.releaseAtMs = Long.MAX_VALUE
    } else {
      slots[node.id] = TouchSlot(id = node.id, x = x, y = y, targetX = x, targetY = y)
    }
    schedulePump()
  }

  private fun enqueueTap(slotId: String, xFraction: Float, yFraction: Float, durationMs: Long) {
    val (w, h) = getDisplaySize()
    val x = clampCoord(xFraction, w)
    val y = clampCoord(yFraction, h)
    val uniqueId = if (slots.containsKey(slotId)) "${slotId}_${SystemClock.uptimeMillis()}" else slotId
    slots[uniqueId] = TouchSlot(
      id = uniqueId,
      x = x,
      y = y,
      targetX = x,
      targetY = y,
      releaseAtMs = SystemClock.uptimeMillis() + durationMs.coerceIn(25L, 260L),
      isTap = true
    )
    schedulePump()
  }

  private fun enqueueSwipe(
    slotId: String,
    startXFrac: Float,
    startYFrac: Float,
    endXFrac: Float,
    endYFrac: Float,
    durationMs: Long
  ) {
    val (w, h) = getDisplaySize()
    val sx = clampCoord(startXFrac, w)
    val sy = clampCoord(startYFrac, h)
    val ex = clampCoord(endXFrac, w)
    val ey = clampCoord(endYFrac, h)
    slots[slotId] = TouchSlot(
      id = slotId,
      x = sx,
      y = sy,
      targetX = ex,
      targetY = ey,
      releaseAtMs = SystemClock.uptimeMillis() + durationMs.coerceIn(60L, 600L),
      isTap = true
    )
    schedulePump()
  }

  private fun startRapidTap(node: ControlNode) {
    activeRepeatRunnables.remove(node.id)?.let { handler.removeCallbacks(it) }
    val runnable = object : Runnable {
      override fun run() {
        enqueueTap("${node.id}_rapid", node.xFraction, node.yFraction, node.durationMs.coerceIn(28L, 60L))
        handler.postDelayed(this, 85L)
      }
    }
    activeRepeatRunnables[node.id] = runnable
    handler.post(runnable)
  }

  private fun isJoystickKey(node: ControlNode, keyCode: Int): Boolean {
    val bindings = if (node.secondaryBindings.size >= 4) node.secondaryBindings else listOf(
      InputBinding.key(KeyEvent.KEYCODE_W),
      InputBinding.key(KeyEvent.KEYCODE_A),
      InputBinding.key(KeyEvent.KEYCODE_S),
      InputBinding.key(KeyEvent.KEYCODE_D)
    )
    return bindings.any { matchesKey(it, keyCode) }
  }

  private fun updateJoystick(node: ControlNode) {
    val bindings = if (node.secondaryBindings.size >= 4) node.secondaryBindings else listOf(
      InputBinding.key(KeyEvent.KEYCODE_W),
      InputBinding.key(KeyEvent.KEYCODE_A),
      InputBinding.key(KeyEvent.KEYCODE_S),
      InputBinding.key(KeyEvent.KEYCODE_D)
    )
    val up = heldKeyCodes.any { matchesKey(bindings[0], it) }
    val left = heldKeyCodes.any { matchesKey(bindings[1], it) }
    val down = heldKeyCodes.any { matchesKey(bindings[2], it) }
    val right = heldKeyCodes.any { matchesKey(bindings[3], it) }

    var dx = 0f
    var dy = 0f
    if (left) dx -= 1f
    if (right) dx += 1f
    if (up) dy -= 1f
    if (down) dy += 1f

    val (w, h) = getDisplaySize()
    val cx = clampCoord(node.xFraction, w)
    val cy = clampCoord(node.yFraction, h)
    val radius = node.joystickRadiusFraction * minOf(w, h)

    if (dx == 0f && dy == 0f) {
      activeJoystickNode = null
      slots[JOYSTICK_SLOT_ID]?.let {
        it.targetX = cx
        it.targetY = cy
        it.releaseRequested = true
        schedulePump()
      }
      return
    }

    val len = hypot(dx, dy).coerceAtLeast(1f)
    val tx = (cx + (dx / len) * radius).coerceIn(1f, w - 1f)
    val ty = (cy + (dy / len) * radius).coerceIn(1f, h - 1f)
    activeJoystickNode = node

    val existing = slots[JOYSTICK_SLOT_ID]
    if (existing != null) {
      existing.targetX = tx
      existing.targetY = ty
      existing.releaseRequested = false
      existing.releaseAtMs = Long.MAX_VALUE
    } else {
      slots[JOYSTICK_SLOT_ID] = TouchSlot(
        id = JOYSTICK_SLOT_ID,
        x = cx,
        y = cy,
        targetX = tx,
        targetY = ty
      )
    }
    schedulePump()
  }

  private fun applyPendingMouseLook(now: Long) {
    val profile = EngineRuntimeBridge.activeProfile.value
    val cfg = profile?.mouseConfig
    val lookAllowed = EngineRuntimeBridge.isEngineAllowedToRun() &&
      EngineRuntimeBridge.isCursorHidden.value &&
      cfg != null && cfg.enabled

    if (!lookAllowed) {
      pendingLookDx = 0f
      pendingLookDy = 0f
      smoothDx = 0f
      smoothDy = 0f
      slots[LOOK_SLOT_ID]?.releaseRequested = true
      return
    }

    val hasDelta = abs(pendingLookDx) > 0.01f || abs(pendingLookDy) > 0.01f
    val existing = slots[LOOK_SLOT_ID]

    if (!hasDelta) {
      if (existing != null && (now - lastLookInputMs) > LOOK_IDLE_LIFT_MS) {
        existing.releaseRequested = true
        smoothDx = 0f
        smoothDy = 0f
      }
      return
    }

    val (w, h) = getDisplaySize()
    val minX = clampCoord(cfg.regionLeft.coerceIn(0.05f, 0.90f), w)
    val maxX = clampCoord(cfg.regionRight.coerceIn(0.10f, 0.98f), w)
    val minY = clampCoord(cfg.regionTop.coerceIn(0.05f, 0.90f), h)
    val maxY = clampCoord(cfg.regionBottom.coerceIn(0.10f, 0.98f), h)
    val anchorX = (minX + maxX) / 2f
    val anchorY = (minY + maxY) / 2f

    val alpha = (1f - cfg.smoothing.coerceIn(0f, 0.88f))
    val dxIn = pendingLookDx
    val dyIn = pendingLookDy
    pendingLookDx = 0f
    pendingLookDy = 0f

    smoothDx = smoothDx + alpha * (dxIn - smoothDx)
    smoothDy = smoothDy + alpha * (dyIn - smoothDy)

    if (existing == null) {
      val step = computeLookStep(anchorX, anchorY, smoothDx, smoothDy, minX, maxX, minY, maxY)
      slots[LOOK_SLOT_ID] = TouchSlot(
        id = LOOK_SLOT_ID,
        x = anchorX,
        y = anchorY,
        targetX = step.nextX,
        targetY = step.nextY
      )
    } else if (existing.releaseRequested) {
      // Let this slot finish lifting first; keep delta queued for the next frame.
      pendingLookDx += dxIn
      pendingLookDy += dyIn
    } else {
      val step = computeLookStep(existing.x, existing.y, smoothDx, smoothDy, minX, maxX, minY, maxY)
      if (step.needsReanchor) {
        val wasAtAnchor = abs(existing.x - anchorX) < 1f && abs(existing.y - anchorY) < 1f
        if (!wasAtAnchor) {
          pendingLookDx += dxIn
          pendingLookDy += dyIn
        }
        existing.releaseRequested = true
      } else {
        existing.targetX = step.nextX
        existing.targetY = step.nextY
        existing.releaseRequested = false
      }
    }
  }

  private fun schedulePump() {
    if (isGestureInFlight || pumpScheduled) return
    pumpScheduled = true
    handler.post(pumpRunnable)
  }

  private val pumpRunnable = Runnable {
    pumpScheduled = false
    pumpGestureFrame()
  }

  private fun pumpGestureFrame() {
    if (isGestureInFlight) return
    val now = SystemClock.uptimeMillis()
    applyPendingMouseLook(now)

    if (slots.isEmpty()) return

    val maxStrokes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      GestureDescription.getMaxStrokeCount().coerceIn(1, MAX_STROKES)
    } else 1

    val activeEntries = slots.values.take(maxStrokes)
    val builder = GestureDescription.Builder()
    val updatedStrokes = mutableListOf<Pair<TouchSlot, GestureDescription.StrokeDescription>>()
    val liftingIds = mutableSetOf<String>()

    var addedCount = 0
    for (slot in activeEntries) {
      val shouldLift = slot.releaseRequested || (slot.isTap && slot.tapStarted && now >= slot.releaseAtMs)
      val willContinue = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        !shouldLift
      } else {
        false
      }

      val path = Path().apply {
        moveTo(slot.x, slot.y)
        if (slot.targetX != slot.x || slot.targetY != slot.y) {
          lineTo(slot.targetX, slot.targetY)
        }
      }

      val stroke: GestureDescription.StrokeDescription? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && slot.stroke != null) {
          runCatching {
            slot.stroke!!.continueStroke(path, 0L, FRAME_MS, willContinue)
          }.getOrElse {
            slot.stroke = null
            GestureDescription.StrokeDescription(path, 0L, FRAME_MS, willContinue)
          }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          GestureDescription.StrokeDescription(path, 0L, FRAME_MS, willContinue)
        } else {
          GestureDescription.StrokeDescription(path, 0L, FRAME_MS)
        }

      if (stroke != null) {
        builder.addStroke(stroke)
        updatedStrokes.add(slot to stroke)
        if (slot.isTap) slot.tapStarted = true
        if (!willContinue) {
          liftingIds.add(slot.id)
        }
        addedCount++
      }
    }

    if (addedCount == 0) {
      slots.clear()
      return
    }

    val gesture = builder.build()
    isGestureInFlight = true

    // Watchdog in case an OEM drops the gesture completion callback
    inFlightWatchdog?.let { handler.removeCallbacks(it) }
    val watchdog = Runnable {
      if (isGestureInFlight) {
        isGestureInFlight = false
        slots.values.forEach { it.stroke = null }
        liftingIds.forEach { slots.remove(it) }
        if (slots.isNotEmpty() || abs(pendingLookDx) > 0.01f || abs(pendingLookDy) > 0.01f) {
          schedulePump()
        }
      }
    }
    inFlightWatchdog = watchdog
    handler.postDelayed(watchdog, FRAME_MS + WATCHDOG_EXTRA_MS)

    val callback = object : AccessibilityService.GestureResultCallback() {
      override fun onCompleted(gestureDescription: GestureDescription?) {
        inFlightWatchdog?.let { handler.removeCallbacks(it) }
        inFlightWatchdog = null
        isGestureInFlight = false
        updatedStrokes.forEach { (slot, stroke) ->
          slot.x = slot.targetX
          slot.y = slot.targetY
          slot.stroke = stroke
        }
        liftingIds.forEach { slots.remove(it) }
        if (slots.isNotEmpty() || abs(pendingLookDx) > 0.01f || abs(pendingLookDy) > 0.01f) {
          schedulePump()
        }
      }

      override fun onCancelled(gestureDescription: GestureDescription?) {
        inFlightWatchdog?.let { handler.removeCallbacks(it) }
        inFlightWatchdog = null
        isGestureInFlight = false
        // Clear stale stroke handles so still-held buttons/joystick/look re-touch cleanly
        slots.values.forEach { it.stroke = null }
        liftingIds.forEach { slots.remove(it) }
        if (slots.isNotEmpty() || abs(pendingLookDx) > 0.01f || abs(pendingLookDy) > 0.01f) {
          schedulePump()
        }
      }
    }

    val ok = runCatching {
      val custom = gestureDispatcher
      if (custom != null) custom(gesture, callback, handler)
      else service.dispatchGesture(gesture, callback, handler)
    }.getOrDefault(false)
    if (!ok) {
      inFlightWatchdog?.let { handler.removeCallbacks(it) }
      inFlightWatchdog = null
      isGestureInFlight = false
      slots.values.forEach { it.stroke = null }
      liftingIds.forEach { slots.remove(it) }
      EngineRuntimeBridge.recordAction("GESTURE BLOCKED")
    }
  }

  private fun getDisplaySize(): Pair<Float, Float> {
    displaySizeOverride?.let { return it }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = windowManager.currentWindowMetrics.bounds
      return bounds.width().toFloat().coerceAtLeast(2f) to
        bounds.height().toFloat().coerceAtLeast(2f)
    }
    val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
    val metrics = DisplayMetrics()
    @Suppress("DEPRECATION")
    display?.getRealMetrics(metrics)
    return metrics.widthPixels.toFloat().coerceAtLeast(2f) to
      metrics.heightPixels.toFloat().coerceAtLeast(2f)
  }
}
