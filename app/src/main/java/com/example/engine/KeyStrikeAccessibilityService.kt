package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class KeyStrikeAccessibilityService : AccessibilityService() {
  lateinit var inputEngine: KeyStrikeInputEngine
    private set

  override fun onServiceConnected() {
    super.onServiceConnected()
    inputEngine = KeyStrikeInputEngine(this)
    EngineRuntimeBridge.attachAccessibilityService(this)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
      event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      val pkg = event.packageName?.toString()
        ?: runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        ?: return
      EngineRuntimeBridge.onWindowPackageChanged(pkg, packageName)
    }
  }

  override fun onKeyEvent(event: KeyEvent?): Boolean {
    if (event == null || !::inputEngine.isInitialized) return false
    // Ensure foreground package is synced before gating key input
    val activePkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
    if (!activePkg.isNullOrBlank()) {
      EngineRuntimeBridge.syncActiveWindowPackage(activePkg, packageName)
    }
    return inputEngine.handleKeyEvent(event)
  }

  override fun onInterrupt() {
    cancelAllActiveGestures()
  }

  override fun onDestroy() {
    cancelAllActiveGestures()
    EngineRuntimeBridge.detachAccessibilityService()
    super.onDestroy()
  }

  fun cancelAllActiveGestures() {
    if (::inputEngine.isInitialized) {
      inputEngine.cancelAll()
    }
  }
}
