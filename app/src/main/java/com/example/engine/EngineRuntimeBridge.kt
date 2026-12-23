package com.example.engine

import com.example.data.local.DefaultProfiles
import com.example.data.model.MappingProfile
import com.example.data.model.OverlaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object EngineRuntimeBridge {
  private const val LAUNCH_GRACE_MS = 5000L

  private val _activeProfile = MutableStateFlow<MappingProfile?>(null)
  val activeProfile: StateFlow<MappingProfile?> = _activeProfile.asStateFlow()

  private val _allProfiles = MutableStateFlow<List<MappingProfile>>(emptyList())
  val allProfiles: StateFlow<List<MappingProfile>> = _allProfiles.asStateFlow()

  private val _overlaySettings = MutableStateFlow(OverlaySettings())
  val overlaySettings: StateFlow<OverlaySettings> = _overlaySettings.asStateFlow()

  private val _isAccessibilityConnected = MutableStateFlow(false)
  val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

  private val _isOverlayRunning = MutableStateFlow(false)
  val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

  private val _isPaused = MutableStateFlow(false)
  val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

  private val _isPointerCaptured = MutableStateFlow(false)
  val isPointerCaptured: StateFlow<Boolean> = _isPointerCaptured.asStateFlow()

  private val _isCursorHidden = MutableStateFlow(false)
  val isCursorHidden: StateFlow<Boolean> = _isCursorHidden.asStateFlow()

  // Scoped game session tracking
  private val _armedGamePackage = MutableStateFlow<String?>(null)
  val armedGamePackage: StateFlow<String?> = _armedGamePackage.asStateFlow()

  private val _armedGameName = MutableStateFlow<String?>(null)
  val armedGameName: StateFlow<String?> = _armedGameName.asStateFlow()

  private val _isGameInForeground = MutableStateFlow(false)
  val isGameInForeground: StateFlow<Boolean> = _isGameInForeground.asStateFlow()

  private val _gameEnteredOnce = MutableStateFlow(false)
  private var armedAtMs: Long = 0L

  private val _stopOverlaySignal = MutableStateFlow(0L)
  val stopOverlaySignal: StateFlow<Long> = _stopOverlaySignal.asStateFlow()

  private val _lastTriggeredAction = MutableStateFlow<String?>(null)
  val lastTriggeredAction: StateFlow<String?> = _lastTriggeredAction.asStateFlow()

  private val _onProfileSwitchedFromOverlay = MutableStateFlow<String?>(null)
  val onProfileSwitchedFromOverlay: StateFlow<String?> = _onProfileSwitchedFromOverlay.asStateFlow()

  private var serviceRef: WeakReference<KeyStrikeAccessibilityService>? = null

  private val transientSystemPackages = setOf(
    "com.android.systemui",
    "com.google.android.gms",
    "com.google.android.play.games",
    "com.google.android.inputmethod.latin",
    "com.samsung.android.honeyboard",
    "android"
  )

  fun attachAccessibilityService(service: KeyStrikeAccessibilityService) {
    serviceRef = WeakReference(service)
    _isAccessibilityConnected.value = true
  }

  fun detachAccessibilityService() {
    serviceRef = null
    _isAccessibilityConnected.value = false
    _isPointerCaptured.value = false
    _isCursorHidden.value = false
  }

  fun currentService(): KeyStrikeAccessibilityService? = serviceRef?.get()

  fun updateProfiles(profiles: List<MappingProfile>, active: MappingProfile?) {
    _allProfiles.value = profiles
    _activeProfile.value = active
  }

  fun updateOverlaySettings(settings: OverlaySettings) {
    _overlaySettings.value = settings
  }

  fun armGameSession(packageName: String, gameName: String, nowMs: Long = System.currentTimeMillis()) {
    _armedGamePackage.value = packageName
    _armedGameName.value = gameName
    armedAtMs = nowMs
    // Start active immediately with a launch grace period so missed window events never swallow keys
    _isGameInForeground.value = true
    _gameEnteredOnce.value = false
    _isPaused.value = false
    _isCursorHidden.value = false
    _isPointerCaptured.value = false
    recordAction("ARMED: $gameName")
  }

  fun disarmSession(stopOverlay: Boolean = true) {
    currentService()?.cancelAllActiveGestures()
    _armedGamePackage.value = null
    _armedGameName.value = null
    _isGameInForeground.value = false
    _gameEnteredOnce.value = false
    armedAtMs = 0L
    _isPointerCaptured.value = false
    _isCursorHidden.value = false
    if (stopOverlay) {
      _stopOverlaySignal.value = System.currentTimeMillis()
    }
    recordAction("SESSION STOPPED")
  }

  fun matchesArmedGame(pkg: String): Boolean {
    val armed = _armedGamePackage.value ?: return false
    if (pkg == armed) return true
    if (armed == DefaultProfiles.FREE_FIRE_PKG && pkg == DefaultProfiles.FREE_FIRE_MAX_PKG) return true
    if (armed == DefaultProfiles.FREE_FIRE_MAX_PKG && pkg == DefaultProfiles.FREE_FIRE_PKG) return true
    return false
  }

  fun onWindowPackageChanged(
    packageName: String,
    ownPackageName: String,
    nowMs: Long = System.currentTimeMillis()
  ) {
    val armed = _armedGamePackage.value ?: return
    if (!_overlaySettings.value.scopedGameOnly) return
    if (packageName.isBlank() || packageName in transientSystemPackages) return

    if (matchesArmedGame(packageName)) {
      _isGameInForeground.value = true
      _gameEnteredOnce.value = true
      recordAction("ACTIVE: ${_armedGameName.value ?: armed}")
      return
    }

    // While inside the initial launch grace window, ignore intermediate transition packages
    if (!_gameEnteredOnce.value && (nowMs - armedAtMs) < LAUNCH_GRACE_MS) {
      return
    }

    // Ignore our own overlay service package when cursor capture has focus or before game enters once
    if (packageName == ownPackageName && (_isCursorHidden.value || !_gameEnteredOnce.value)) {
      return
    }

    // User actually left or closed the game -> stop overlay & mapping immediately
    if (_gameEnteredOnce.value || (nowMs - armedAtMs) >= LAUNCH_GRACE_MS) {
      disarmSession(stopOverlay = true)
    }
  }

  /**
   * Called on key/mouse events when AccessibilityService can inspect rootInActiveWindow.
   * Ensures missed window-state transitions never leave key inputs permanently disabled.
   */
  fun syncActiveWindowPackage(
    activeWindowPackage: String?,
    ownPackageName: String,
    nowMs: Long = System.currentTimeMillis()
  ) {
    if (activeWindowPackage.isNullOrBlank() || activeWindowPackage == ownPackageName) return
    onWindowPackageChanged(activeWindowPackage, ownPackageName, nowMs)
  }

  fun isEngineAllowedToRun(): Boolean {
    if (_isPaused.value) return false
    if (_overlaySettings.value.scopedGameOnly) {
      return _armedGamePackage.value != null && _isGameInForeground.value
    }
    return true
  }

  fun shouldShowOverlay(): Boolean {
    if (_overlaySettings.value.scopedGameOnly) {
      return _armedGamePackage.value != null && _isGameInForeground.value
    }
    return true
  }

  fun setOverlayRunning(running: Boolean) {
    _isOverlayRunning.value = running
    if (!running) {
      _isPointerCaptured.value = false
      _isCursorHidden.value = false
    }
  }

  fun setPaused(paused: Boolean) {
    _isPaused.value = paused
    if (paused) {
      currentService()?.cancelAllActiveGestures()
      _isPointerCaptured.value = false
      _isCursorHidden.value = false
    }
  }

  fun togglePaused(): Boolean {
    val next = !_isPaused.value
    setPaused(next)
    return next
  }

  fun setPointerCaptured(captured: Boolean) {
    _isPointerCaptured.value = captured
    _isCursorHidden.value = captured
  }

  fun togglePointerCapture(): Boolean {
    val next = !_isPointerCaptured.value
    _isPointerCaptured.value = next
    _isCursorHidden.value = next
    return next
  }

  fun toggleCursorHidden(): Boolean {
    val next = !_isCursorHidden.value
    _isCursorHidden.value = next
    _isPointerCaptured.value = next
    recordAction(if (next) "CURSOR HIDDEN" else "CURSOR SHOWN")
    return next
  }

  fun setCursorHidden(hidden: Boolean) {
    _isCursorHidden.value = hidden
    _isPointerCaptured.value = hidden
  }

  fun recordAction(label: String) {
    _lastTriggeredAction.value = label
  }

  fun requestProfileSwitch(profileId: String) {
    val target = _allProfiles.value.firstOrNull { it.id == profileId } ?: return
    _activeProfile.value = target
    _onProfileSwitchedFromOverlay.value = profileId
  }

  fun clearPendingProfileSwitch() {
    _onProfileSwitchedFromOverlay.value = null
  }
}
