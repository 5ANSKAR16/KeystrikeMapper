package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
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

class KeyStrikeInputEngine(private val service: AccessibilityService) {
  private val handler = Handler(Looper.getMainLooper())
  private val displayManager = service.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
  private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

  private val heldKeyCodes = mutableSetOf<Int>()
  private val activeHoldStrokes = mutableMapOf<String, GestureDescription.StrokeDescription>()
  private val activeHoldKeepAlive = mutableMapOf<String, Runnable>()
  private val activeRepeatRunnables = mutableMapOf<String, Runnable>()

  // Virtual joystick vector state
  private var joystickStroke: GestureDescription.StrokeDescription? = null
  private var joystickKeepAlive: Runnable? = null
  private var joystickCurrentX = 0f
  private var joystickCurrentY = 0f
  private var activeJoystickNode: ControlNode? = null

  // Mouse-look camera state
  private var lookStroke: GestureDescription.StrokeDescription? = null
  private var lookAnchorX = 0f
  private var lookAnchorY = 0f
  private var lookCursorX = 0f
  private var lookCursorY = 0f
  private var smoothDx = 0f
  private var smoothDy = 0f
  private var lastLookEventMs = 0L

  companion object {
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
  }

  fun handleKeyEvent(event: KeyEvent): Boolean {
    val profile = EngineRuntimeBridge.activeProfile.value ?: return false
    val keyCode = event.keyCode
    val allowed = EngineRuntimeBridge.isEngineAllowedToRun()

    // Dedicated Cursor Hide/Show hotkey
    val cursorBind = profile.mouseConfig.cursorToggleBinding
    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
      matchesKey(cursorBind, keyCode) &&
      allowed && EngineRuntimeBridge.isOverlayRunning.value
    ) {
      EngineRuntimeBridge.toggleCursorHidden()
      return true
    }

    // Release / capture hotkey
    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
      (keyCode == profile.mouseConfig.releaseKeyCode ||
        normalizeKeyCode(keyCode) == normalizeKeyCode(profile.mouseConfig.releaseKeyCode)) &&
      allowed && EngineRuntimeBridge.isOverlayRunning.value
    ) {
      val nowCaptured = EngineRuntimeBridge.togglePointerCapture()
      EngineRuntimeBridge.recordAction(if (nowCaptured) "CURSOR HIDDEN" else "CURSOR SHOWN")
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
    if (pressed && cursorBind.type == BindingType.MOUSE_BUTTON && cursorBind.code == button &&
      allowed && EngineRuntimeBridge.isOverlayRunning.value
    ) {
      EngineRuntimeBridge.toggleCursorHidden()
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
      dispatchTap(node.xFraction, node.yFraction, node.durationMs)
      EngineRuntimeBridge.recordAction(if (up) "SCR↑ ${node.label}" else "SCR↓ ${node.label}")
    }
    return true
  }

  fun handleMouseDelta(rawDx: Float, rawDy: Float) {
    if (!EngineRuntimeBridge.isEngineAllowedToRun()) return
    val profile = EngineRuntimeBridge.activeProfile.value ?: return
    val cfg = profile.mouseConfig
    if (!cfg.enabled) return

    val magnitude = hypot(rawDx, rawDy)
    if (magnitude < cfg.deadzonePx) return

    val (w, h) = getDisplaySize()
    val now = android.os.SystemClock.uptimeMillis()

    val accelMultiplier = if (cfg.accelerationEnabled) {
      when (cfg.accelCurve) {
        AccelCurve.LINEAR -> 1f + (magnitude / 45f) * (cfg.accelerationFactor - 1f)
        AccelCurve.EXPONENTIAL -> (magnitude / 20f).coerceAtLeast(0.5f)
          .pow((cfg.accelerationFactor - 1f).coerceAtLeast(0.05f))
        AccelCurve.AGGRESSIVE -> 1f + (magnitude / 24f) * (cfg.accelerationFactor - 0.85f)
      }.coerceIn(0.6f, 3.6f)
    } else 1f

    val alpha = (1f - cfg.smoothing.coerceIn(0f, 0.88f))
    smoothDx = smoothDx + alpha * (rawDx * cfg.xSensitivity * accelMultiplier - smoothDx)
    val yRaw = if (cfg.invertY) -rawDy else rawDy
    smoothDy = smoothDy + alpha * (yRaw * cfg.ySensitivity * accelMultiplier - smoothDy)

    val minX = clampCoord(cfg.regionLeft.coerceIn(0.05f, 0.90f), w)
    val maxX = clampCoord(cfg.regionRight.coerceIn(0.10f, 0.98f), w)
    val minY = clampCoord(cfg.regionTop.coerceIn(0.05f, 0.90f), h)
    val maxY = clampCoord(cfg.regionBottom.coerceIn(0.10f, 0.98f), h)
    lookAnchorX = (minX + maxX) / 2f
    lookAnchorY = (minY + maxY) / 2f

    val edgeMargin = 18f
    val needReset = lookStroke == null ||
      (now - lastLookEventMs > 240L) ||
      lookCursorX + smoothDx <= minX + edgeMargin ||
      lookCursorX + smoothDx >= maxX - edgeMargin ||
      lookCursorY + smoothDy <= minY + edgeMargin ||
      lookCursorY + smoothDy >= maxY - edgeMargin

    if (needReset) {
      val endX = (lookAnchorX + smoothDx).coerceIn(minX + edgeMargin, maxX - edgeMargin)
      val endY = (lookAnchorY + smoothDy).coerceIn(minY + edgeMargin, maxY - edgeMargin)
      val path = Path().apply {
        moveTo(lookAnchorX, lookAnchorY)
        lineTo(endX, endY)
      }
      lookCursorX = endX
      lookCursorY = endY
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L, true)
        lookStroke = stroke
        dispatchStroke(stroke, onReset = { lookStroke = null })
      } else {
        dispatchStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val prev = lookStroke ?: return
      val nextX = (lookCursorX + smoothDx).coerceIn(minX + edgeMargin, maxX - edgeMargin)
      val nextY = (lookCursorY + smoothDy).coerceIn(minY + edgeMargin, maxY - edgeMargin)
      val path = Path().apply {
        moveTo(lookCursorX, lookCursorY)
        lineTo(nextX, nextY)
      }
      lookCursorX = nextX
      lookCursorY = nextY
      runCatching {
        val cont = prev.continueStroke(path, 0L, 35L, true)
        lookStroke = cont
        dispatchStroke(cont, onReset = { lookStroke = null })
      }.onFailure {
        lookStroke = null
      }
    }

    lastLookEventMs = now
    if (abs(rawDx) > 2f || abs(rawDy) > 2f) {
      val dir = if (abs(rawDx) > abs(rawDy)) {
        if (rawDx.sign > 0) "AIM →" else "AIM ←"
      } else {
        if (yRaw.sign > 0) "AIM ↓" else "AIM ↑"
      }
      EngineRuntimeBridge.recordAction(dir)
    }
  }

  fun cancelAll() {
    heldKeyCodes.clear()
    activeRepeatRunnables.values.forEach { handler.removeCallbacks(it) }
    activeRepeatRunnables.clear()
    activeHoldKeepAlive.values.forEach { handler.removeCallbacks(it) }
    activeHoldKeepAlive.clear()
    activeHoldStrokes.clear()
    joystickKeepAlive?.let { handler.removeCallbacks(it) }
    joystickKeepAlive = null
    joystickStroke = null
    activeJoystickNode = null
    lookStroke = null
  }

  private fun triggerNodeDown(node: ControlNode) {
    EngineRuntimeBridge.recordAction("${node.primaryBinding.label} · ${node.label}")
    when (node.type) {
      ControlType.SINGLE_TAP, ControlType.SCROLL_WHEEL -> {
        dispatchTap(node.xFraction, node.yFraction, node.durationMs)
      }
      ControlType.HOLD -> {
        startHoldGesture(node)
      }
      ControlType.LEFT_CLICK, ControlType.RIGHT_CLICK -> {
        when (node.mouseActionMode) {
          MouseActionMode.FIRE, MouseActionMode.HOLD -> {
            if (node.repeatWhileHeld) startRapidTap(node) else startHoldGesture(node)
          }
          MouseActionMode.CUSTOM -> {
            dispatchSwipe(
              node.xFraction, node.yFraction,
              node.targetXFraction, node.targetYFraction,
              node.durationMs.coerceAtLeast(120L)
            )
          }
          MouseActionMode.SCOPE, MouseActionMode.AIM, MouseActionMode.TAP -> {
            dispatchTap(node.xFraction, node.yFraction, node.durationMs)
          }
        }
      }
      ControlType.CUSTOM_ACTION -> {
        dispatchSwipe(
          node.xFraction, node.yFraction,
          node.targetXFraction, node.targetYFraction,
          node.durationMs.coerceAtLeast(120L)
        )
      }
      ControlType.MULTI_KEY -> {
        dispatchTap(node.xFraction, node.yFraction, node.durationMs)
        val profile = EngineRuntimeBridge.activeProfile.value ?: return
        node.secondaryBindings.forEachIndexed { idx, binding ->
          val targetNode = profile.nodes.firstOrNull {
            it.primaryBinding.type == binding.type && it.primaryBinding.code == binding.code
          }
          if (targetNode != null) {
            handler.postDelayed({
              dispatchTap(targetNode.xFraction, targetNode.yFraction, targetNode.durationMs)
            }, (idx + 1) * 75L)
          }
        }
      }
      ControlType.JOYSTICK, ControlType.MOUSE_LOOK -> Unit
    }
  }

  private fun triggerNodeUp(node: ControlNode) {
    activeRepeatRunnables.remove(node.id)?.let { handler.removeCallbacks(it) }
    activeHoldKeepAlive.remove(node.id)?.let { handler.removeCallbacks(it) }
    val held = activeHoldStrokes.remove(node.id)
    if (held != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val (w, h) = getDisplaySize()
      val endPath = Path().apply {
        moveTo(clampCoord(node.xFraction, w), clampCoord(node.yFraction, h))
      }
      runCatching {
        dispatchStroke(held.continueStroke(endPath, 0L, 12L, false))
      }
    }
  }

  private fun startHoldGesture(node: ControlNode) {
    activeHoldKeepAlive.remove(node.id)?.let { handler.removeCallbacks(it) }
    val (w, h) = getDisplaySize()
    val x = clampCoord(node.xFraction, w)
    val y = clampCoord(node.yFraction, h)
    val path = Path().apply { moveTo(x, y) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val stroke = GestureDescription.StrokeDescription(path, 0L, 95L, true)
      activeHoldStrokes[node.id] = stroke
      dispatchStroke(stroke, onReset = { activeHoldStrokes.remove(node.id) })

      // Keep the touch alive continuously while the physical key/button stays pressed
      val keepAlive = object : Runnable {
        override fun run() {
          val prev = activeHoldStrokes[node.id] ?: return
          val keepPath = Path().apply { moveTo(x, y) }
          runCatching {
            val cont = prev.continueStroke(keepPath, 0L, 95L, true)
            activeHoldStrokes[node.id] = cont
            dispatchStroke(cont, onReset = { activeHoldStrokes.remove(node.id) })
            handler.postDelayed(this, 75L)
          }.onFailure {
            activeHoldStrokes.remove(node.id)
          }
        }
      }
      activeHoldKeepAlive[node.id] = keepAlive
      handler.postDelayed(keepAlive, 75L)
    } else {
      dispatchStroke(GestureDescription.StrokeDescription(path, 0L, 200L))
    }
  }

  private fun startRapidTap(node: ControlNode) {
    activeRepeatRunnables.remove(node.id)?.let { handler.removeCallbacks(it) }
    val runnable = object : Runnable {
      override fun run() {
        dispatchTap(node.xFraction, node.yFraction, node.durationMs.coerceIn(30L, 70L))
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
      joystickKeepAlive?.let { handler.removeCallbacks(it) }
      joystickKeepAlive = null
      val prev = joystickStroke
      joystickStroke = null
      activeJoystickNode = null
      if (prev != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val releasePath = Path().apply {
          moveTo(joystickCurrentX, joystickCurrentY)
          lineTo(cx, cy)
        }
        runCatching {
          dispatchStroke(prev.continueStroke(releasePath, 0L, 25L, false))
        }
      }
      return
    }

    val len = hypot(dx, dy).coerceAtLeast(1f)
    val tx = (cx + (dx / len) * radius).coerceIn(1f, w - 1f)
    val ty = (cy + (dy / len) * radius).coerceIn(1f, h - 1f)

    if (joystickStroke == null || activeJoystickNode?.id != node.id) {
      val path = Path().apply {
        moveTo(cx, cy)
        lineTo(tx, ty)
      }
      joystickCurrentX = tx
      joystickCurrentY = ty
      activeJoystickNode = node
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val stroke = GestureDescription.StrokeDescription(path, 0L, 85L, true)
        joystickStroke = stroke
        dispatchStroke(stroke, onReset = { joystickStroke = null })
        scheduleJoystickKeepAlive()
      } else {
        dispatchStroke(GestureDescription.StrokeDescription(path, 0L, 140L))
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val prev = joystickStroke ?: return
      val path = Path().apply {
        moveTo(joystickCurrentX, joystickCurrentY)
        lineTo(tx, ty)
      }
      joystickCurrentX = tx
      joystickCurrentY = ty
      runCatching {
        val cont = prev.continueStroke(path, 0L, 85L, true)
        joystickStroke = cont
        dispatchStroke(cont, onReset = { joystickStroke = null })
      }.onFailure {
        joystickStroke = null
      }
    }
  }

  private fun scheduleJoystickKeepAlive() {
    joystickKeepAlive?.let { handler.removeCallbacks(it) }
    val keep = object : Runnable {
      override fun run() {
        val prev = joystickStroke ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val path = Path().apply { moveTo(joystickCurrentX, joystickCurrentY) }
          runCatching {
            val cont = prev.continueStroke(path, 0L, 85L, true)
            joystickStroke = cont
            dispatchStroke(cont, onReset = { joystickStroke = null })
            handler.postDelayed(this, 68L)
          }.onFailure {
            joystickStroke = null
          }
        }
      }
    }
    joystickKeepAlive = keep
    handler.postDelayed(keep, 68L)
  }

  private fun dispatchTap(xFraction: Float, yFraction: Float, durationMs: Long) {
    val (w, h) = getDisplaySize()
    val path = Path().apply {
      moveTo(clampCoord(xFraction, w), clampCoord(yFraction, h))
    }
    dispatchStroke(GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(20L, 300L)))
  }

  private fun dispatchSwipe(
    startXFrac: Float,
    startYFrac: Float,
    endXFrac: Float,
    endYFrac: Float,
    durationMs: Long
  ) {
    val (w, h) = getDisplaySize()
    val path = Path().apply {
      moveTo(clampCoord(startXFrac, w), clampCoord(startYFrac, h))
      lineTo(clampCoord(endXFrac, w), clampCoord(endYFrac, h))
    }
    dispatchStroke(GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(50L, 1200L)))
  }

  private fun dispatchStroke(
    stroke: GestureDescription.StrokeDescription,
    onReset: (() -> Unit)? = null
  ) {
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    val callback = if (onReset != null) {
      object : AccessibilityService.GestureResultCallback() {
        override fun onCancelled(gestureDescription: GestureDescription?) {
          onReset()
        }
      }
    } else null
    val ok = runCatching { service.dispatchGesture(gesture, callback, handler) }.getOrDefault(false)
    if (!ok) {
      onReset?.invoke()
      EngineRuntimeBridge.recordAction("GESTURE BLOCKED")
    }
  }

  private fun getDisplaySize(): Pair<Float, Float> {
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
