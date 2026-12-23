package com.example.engine

import com.example.data.model.MappingProfile
import com.example.data.model.OverlaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object EngineRuntimeBridge {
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

  private val _lastTriggeredAction = MutableStateFlow<String?>(null)
  val lastTriggeredAction: StateFlow<String?> = _lastTriggeredAction.asStateFlow()

  private val _onProfileSwitchedFromOverlay = MutableStateFlow<String?>(null)
  val onProfileSwitchedFromOverlay: StateFlow<String?> = _onProfileSwitchedFromOverlay.asStateFlow()

  private var serviceRef: WeakReference<KeyStrikeAccessibilityService>? = null

  fun attachAccessibilityService(service: KeyStrikeAccessibilityService) {
    serviceRef = WeakReference(service)
    _isAccessibilityConnected.value = true
  }

  fun detachAccessibilityService() {
    serviceRef = null
    _isAccessibilityConnected.value = false
    _isPointerCaptured.value = false
  }

  fun currentService(): KeyStrikeAccessibilityService? = serviceRef?.get()

  fun updateProfiles(profiles: List<MappingProfile>, active: MappingProfile?) {
    _allProfiles.value = profiles
    _activeProfile.value = active
  }

  fun updateOverlaySettings(settings: OverlaySettings) {
    _overlaySettings.value = settings
  }

  fun setOverlayRunning(running: Boolean) {
    _isOverlayRunning.value = running
    if (!running) {
      _isPointerCaptured.value = false
    }
  }

  fun setPaused(paused: Boolean) {
    _isPaused.value = paused
    if (paused) {
      currentService()?.cancelAllActiveGestures()
      _isPointerCaptured.value = false
    }
  }

  fun togglePaused(): Boolean {
    val next = !_isPaused.value
    setPaused(next)
    return next
  }

  fun setPointerCaptured(captured: Boolean) {
    _isPointerCaptured.value = captured
  }

  fun togglePointerCapture(): Boolean {
    val next = !_isPointerCaptured.value
    _isPointerCaptured.value = next
    return next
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
