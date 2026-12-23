package com.example.ui.viewmodel

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DefaultProfiles
import com.example.data.model.AspectPreset
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.GameApp
import com.example.data.model.HardwareDeviceInfo
import com.example.data.model.InputBinding
import com.example.data.model.InstalledAppInfo
import com.example.data.model.MappingProfile
import com.example.data.model.MouseActionMode
import com.example.data.model.MouseLookConfig
import com.example.data.model.NodeAccent
import com.example.data.model.NodeShape
import com.example.data.model.OverlaySettings
import com.example.data.repository.MappingRepository
import com.example.engine.EngineRuntimeBridge
import com.example.engine.FloatingOverlayService
import com.example.engine.HardwareDeviceMonitor
import com.example.engine.SystemIntegrationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppTab {
  PROFILES,
  EDITOR,
  MOUSE,
  SETUP
}

data class MainUiState(
  val currentTab: AppTab = AppTab.PROFILES,
  val games: List<GameApp> = emptyList(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val selectedGamePackage: String = DefaultProfiles.FREE_FIRE_PKG,
  val profiles: List<MappingProfile> = emptyList(),
  val activeProfileId: String? = null,
  val selectedNodeId: String? = null,
  val isCapturingBinding: Boolean = false,
  val isCapturingCursorKey: Boolean = false,
  val overlaySettings: OverlaySettings = OverlaySettings(),
  val hardwareDevices: List<HardwareDeviceInfo> = emptyList(),
  val hasOverlayPermission: Boolean = false,
  val isAccessibilityEnabled: Boolean = false,
  val isOverlayRunning: Boolean = false,
  val isPaused: Boolean = false,
  val isPointerCaptured: Boolean = false,
  val isCursorHidden: Boolean = false,
  val armedGamePackage: String? = null,
  val armedGameName: String? = null,
  val isGameInForeground: Boolean = false,
  val lastTriggeredAction: String? = null,
  val installedFreeFirePackage: String? = null,
  val isLoading: Boolean = true
) {
  val selectedGame: GameApp?
    get() = games.firstOrNull { it.packageName == selectedGamePackage } ?: games.firstOrNull()

  val profilesForSelectedGame: List<MappingProfile>
    get() {
      val matching = profiles.filter { it.gamePackage == selectedGamePackage }
      return matching.ifEmpty { profiles }
    }

  val activeProfile: MappingProfile?
    get() = profiles.firstOrNull { it.id == activeProfileId }
      ?: profilesForSelectedGame.firstOrNull { it.isActive }
      ?: profilesForSelectedGame.firstOrNull()
      ?: profiles.firstOrNull()

  val selectedNode: ControlNode?
    get() = activeProfile?.nodes?.firstOrNull { it.id == selectedNodeId }

  val hasKeyboard: Boolean
    get() = hardwareDevices.any { it.hasKeyboard }

  val hasMouse: Boolean
    get() = hardwareDevices.any { it.hasMouse }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = MappingRepository(application)
  private val deviceMonitor = HardwareDeviceMonitor(application)

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  init {
    deviceMonitor.start()
    refreshSystemStatus()
    loadInstalledApps()

    viewModelScope.launch {
      repository.ensureSeeded()
    }

    viewModelScope.launch {
      combine(
        repository.gamesFlow,
        repository.profilesFlow,
        repository.overlaySettingsFlow,
        deviceMonitor.devices
      ) { games, profiles, settings, devices ->
        Quad(games, profiles, settings, devices)
      }.collectLatest { (games, profiles, settings, devices) ->
        val selectedPkg = games.firstOrNull { it.packageName == settings.selectedGamePackage }?.packageName
          ?: games.firstOrNull()?.packageName
          ?: DefaultProfiles.FREE_FIRE_PKG

        val gameProfiles = profiles.filter { it.gamePackage == selectedPkg }
        val active = profiles.firstOrNull { it.id == settings.activeProfileId }
          ?: gameProfiles.firstOrNull { it.isActive }
          ?: gameProfiles.firstOrNull()
          ?: profiles.firstOrNull()

        EngineRuntimeBridge.updateProfiles(profiles, active)
        EngineRuntimeBridge.updateOverlaySettings(settings)

        _uiState.value = _uiState.value.copy(
          games = games,
          selectedGamePackage = selectedPkg,
          profiles = profiles,
          activeProfileId = active?.id,
          overlaySettings = settings,
          hardwareDevices = devices,
          isLoading = false,
          selectedNodeId = _uiState.value.selectedNodeId?.takeIf { selId ->
            active?.nodes?.any { it.id == selId } == true
          }
        )
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isAccessibilityConnected.collectLatest { connected ->
        _uiState.value = _uiState.value.copy(
          isAccessibilityEnabled = connected || SystemIntegrationHelper.isAccessibilityServiceEnabled(getApplication())
        )
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isOverlayRunning.collectLatest { running ->
        _uiState.value = _uiState.value.copy(isOverlayRunning = running)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isPaused.collectLatest { paused ->
        _uiState.value = _uiState.value.copy(isPaused = paused)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isPointerCaptured.collectLatest { captured ->
        _uiState.value = _uiState.value.copy(isPointerCaptured = captured)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isCursorHidden.collectLatest { hidden ->
        _uiState.value = _uiState.value.copy(isCursorHidden = hidden)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.armedGamePackage.collectLatest { pkg ->
        _uiState.value = _uiState.value.copy(armedGamePackage = pkg)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.armedGameName.collectLatest { name ->
        _uiState.value = _uiState.value.copy(armedGameName = name)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.isGameInForeground.collectLatest { fg ->
        _uiState.value = _uiState.value.copy(isGameInForeground = fg)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.lastTriggeredAction.collectLatest { act ->
        _uiState.value = _uiState.value.copy(lastTriggeredAction = act)
      }
    }

    viewModelScope.launch {
      EngineRuntimeBridge.onProfileSwitchedFromOverlay.collectLatest { switchedId ->
        if (switchedId != null) {
          repository.setActiveProfile(switchedId)
          EngineRuntimeBridge.clearPendingProfileSwitch()
        }
      }
    }
  }

  private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  override fun onCleared() {
    deviceMonitor.stop()
    super.onCleared()
  }

  fun refreshSystemStatus() {
    val ctx = getApplication<Application>()
    deviceMonitor.refresh()
    _uiState.value = _uiState.value.copy(
      hasOverlayPermission = SystemIntegrationHelper.hasOverlayPermission(ctx),
      isAccessibilityEnabled = SystemIntegrationHelper.isAccessibilityServiceEnabled(ctx),
      installedFreeFirePackage = SystemIntegrationHelper.findInstalledFreeFirePackage(ctx)
    )
  }

  fun loadInstalledApps() {
    viewModelScope.launch {
      val apps = withContext(Dispatchers.IO) {
        SystemIntegrationHelper.queryInstalledLauncherApps(getApplication())
      }
      _uiState.value = _uiState.value.copy(installedApps = apps)
    }
  }

  fun selectTab(tab: AppTab) {
    _uiState.value = _uiState.value.copy(
      currentTab = tab,
      isCapturingBinding = false,
      isCapturingCursorKey = false
    )
  }

  fun toast(msg: String) {
    _messages.tryEmit(msg)
  }

  // Game Management & Scoped Launching
  fun selectGame(packageName: String) {
    viewModelScope.launch {
      repository.selectGame(packageName)
      val firstProfile = _uiState.value.profiles.firstOrNull { it.gamePackage == packageName }
      if (firstProfile != null) {
        repository.setActiveProfile(firstProfile.id)
      }
    }
  }

  fun addGame(packageName: String, name: String) {
    viewModelScope.launch {
      val game = repository.addGame(packageName, name)
      repository.selectGame(game.packageName)
      toast("Added ${game.name} with starter layout")
    }
  }

  fun deleteGame(game: GameApp) {
    if (game.isBuiltIn || _uiState.value.games.size <= 1) {
      toast("Built-in Free Fire profile cannot be removed")
      return
    }
    viewModelScope.launch {
      if (_uiState.value.armedGamePackage == game.packageName) {
        stopGameSession()
      }
      repository.deleteGame(game.packageName)
      val fallback = _uiState.value.games.firstOrNull { it.packageName != game.packageName }
      if (fallback != null) {
        repository.selectGame(fallback.packageName)
      }
      toast("Removed ${game.name}")
    }
  }

  fun isGameInstalled(packageName: String): Boolean =
    SystemIntegrationHelper.isPackageInstalled(getApplication(), packageName)

  fun launchGameSession(game: GameApp) {
    val ctx = getApplication<Application>()
    // Make sure active profile belongs to this game
    val matching = _uiState.value.profiles.firstOrNull {
      it.id == _uiState.value.activeProfileId && it.gamePackage == game.packageName
    } ?: _uiState.value.profiles.firstOrNull { it.gamePackage == game.packageName }

    if (matching != null) {
      viewModelScope.launch { repository.setActiveProfile(matching.id) }
      EngineRuntimeBridge.updateProfiles(_uiState.value.profiles, matching)
    }

    if (!SystemIntegrationHelper.isPackageInstalled(ctx, game.packageName)) {
      toast("${game.name} is not installed on this device")
      return
    }

    if (!SystemIntegrationHelper.hasOverlayPermission(ctx)) {
      toast("Grant Display Over Other Apps permission first")
      SystemIntegrationHelper.openOverlaySettings(ctx)
      return
    }

    if (!SystemIntegrationHelper.isAccessibilityServiceEnabled(ctx)) {
      toast("Enable KeyStrike Input Service in Setup first so keys work")
      _uiState.value = _uiState.value.copy(currentTab = AppTab.SETUP)
      return
    }

    EngineRuntimeBridge.armGameSession(game.packageName, game.name)
    FloatingOverlayService.start(ctx)
    val launched = SystemIntegrationHelper.launchPackage(ctx, game.packageName)
    if (launched) {
      toast("Armed for ${game.name} · Stops automatically when closed")
    } else {
      EngineRuntimeBridge.disarmSession(stopOverlay = true)
      toast("Could not launch ${game.name}")
    }
  }

  fun stopGameSession() {
    EngineRuntimeBridge.disarmSession(stopOverlay = true)
    FloatingOverlayService.stop(getApplication())
    toast("Game session stopped")
  }

  // Profile Management
  fun activateProfile(profileId: String, openEditor: Boolean = false) {
    viewModelScope.launch {
      repository.setActiveProfile(profileId)
      if (openEditor) {
        _uiState.value = _uiState.value.copy(
          activeProfileId = profileId,
          currentTab = AppTab.EDITOR,
          selectedNodeId = null
        )
      } else {
        toast("Active layout switched")
      }
    }
  }

  fun createProfile(name: String) {
    val game = _uiState.value.selectedGame
    viewModelScope.launch {
      val created = repository.createProfile(
        name = name,
        gamePackage = game?.packageName ?: DefaultProfiles.FREE_FIRE_PKG,
        gameName = game?.name ?: "Free Fire"
      )
      repository.setActiveProfile(created.id)
      toast("Created ${created.name}")
    }
  }

  fun duplicateProfile(profile: MappingProfile) {
    viewModelScope.launch {
      val cloned = repository.duplicateProfile(profile)
      repository.setActiveProfile(cloned.id)
      toast("Duplicated as ${cloned.name}")
    }
  }

  fun renameProfile(profile: MappingProfile, newName: String) {
    viewModelScope.launch {
      repository.renameProfile(profile, newName)
      toast("Renamed to $newName")
    }
  }

  fun deleteProfile(profile: MappingProfile) {
    if (_uiState.value.profiles.size <= 1) {
      toast("Keep at least one layout")
      return
    }
    viewModelScope.launch {
      repository.deleteProfile(profile.id)
      toast("Deleted ${profile.name}")
    }
  }

  fun resetActiveProfileToDefault() {
    val active = _uiState.value.activeProfile ?: return
    viewModelScope.launch {
      repository.resetProfileToDefault(active)
      _uiState.value = _uiState.value.copy(selectedNodeId = null)
      toast("Layout reset to defaults")
    }
  }

  fun updateAspectPreset(preset: AspectPreset) {
    val active = _uiState.value.activeProfile ?: return
    viewModelScope.launch {
      repository.saveProfile(active.copy(aspectPreset = preset))
    }
  }

  fun updateBackgroundUri(uri: String?) {
    val active = _uiState.value.activeProfile ?: return
    viewModelScope.launch {
      repository.saveProfile(active.copy(backgroundUri = uri))
      toast(if (uri != null) "HUD screenshot loaded" else "Restored tactical backdrop")
    }
  }

  fun exportProfileJson(profile: MappingProfile): String = repository.exportProfileJson(profile)

  fun importProfileJson(rawJson: String) {
    viewModelScope.launch {
      val result = repository.importProfileJson(rawJson, _uiState.value.selectedGame)
      result.onSuccess { imported ->
        repository.setActiveProfile(imported.id)
        toast("Imported ${imported.name} (${imported.nodes.size} controls)")
      }.onFailure { err ->
        toast("Import failed: ${err.message ?: "Invalid JSON"}")
      }
    }
  }

  // Editor Node Actions
  fun selectNode(nodeId: String?) {
    _uiState.value = _uiState.value.copy(
      selectedNodeId = nodeId,
      isCapturingBinding = false
    )
  }

  fun setCapturingBinding(capturing: Boolean) {
    _uiState.value = _uiState.value.copy(
      isCapturingBinding = capturing,
      isCapturingCursorKey = false
    )
  }

  fun setCapturingCursorKey(capturing: Boolean) {
    _uiState.value = _uiState.value.copy(
      isCapturingCursorKey = capturing,
      isCapturingBinding = false
    )
  }

  fun addControlNode(type: ControlType) {
    val active = _uiState.value.activeProfile ?: return
    val newId = "${active.id}_${UUID.randomUUID().toString().take(6)}"
    val newNode = when (type) {
      ControlType.SINGLE_TAP -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "TAP", actionName = "Custom Tap",
        xFraction = 0.50f, yFraction = 0.50f, sizeDp = 48f,
        shape = NodeShape.CIRCLE, accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_E)
      )
      ControlType.HOLD -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "HOLD", actionName = "Hold Action",
        xFraction = 0.52f, yFraction = 0.56f, sizeDp = 50f,
        shape = NodeShape.HEX, accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_V),
        repeatWhileHeld = false
      )
      ControlType.JOYSTICK -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "WASD", actionName = "Movement Joystick",
        xFraction = 0.18f, yFraction = 0.72f, sizeDp = 76f,
        shape = NodeShape.RING, accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_W),
        secondaryBindings = listOf(
          InputBinding.key(KeyEvent.KEYCODE_W),
          InputBinding.key(KeyEvent.KEYCODE_A),
          InputBinding.key(KeyEvent.KEYCODE_S),
          InputBinding.key(KeyEvent.KEYCODE_D)
        )
      )
      ControlType.MOUSE_LOOK -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "AIM", actionName = "Camera Mouse-Look",
        xFraction = 0.68f, yFraction = 0.46f, sizeDp = 56f,
        shape = NodeShape.HEX, accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.mouseMove()
      )
      ControlType.LEFT_CLICK -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "LMB", actionName = "Left Click Action",
        xFraction = 0.80f, yFraction = 0.68f, sizeDp = 58f,
        shape = NodeShape.CIRCLE, accent = NodeAccent.AMBER,
        primaryBinding = InputBinding.mouseButton(InputBinding.MOUSE_LEFT),
        mouseActionMode = MouseActionMode.FIRE,
        repeatWhileHeld = true
      )
      ControlType.RIGHT_CLICK -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "RMB", actionName = "Right Click Action",
        xFraction = 0.90f, yFraction = 0.48f, sizeDp = 54f,
        shape = NodeShape.HEX, accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.mouseButton(InputBinding.MOUSE_RIGHT),
        mouseActionMode = MouseActionMode.SCOPE
      )
      ControlType.SCROLL_WHEEL -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "SCR", actionName = "Scroll Wheel Action",
        xFraction = 0.64f, yFraction = 0.16f, sizeDp = 44f,
        shape = NodeShape.RING, accent = NodeAccent.CYAN,
        primaryBinding = InputBinding.scrollUp(),
        secondaryBindings = listOf(InputBinding.scrollDown())
      )
      ControlType.MULTI_KEY -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "CMBO", actionName = "Multi-Key Combo",
        xFraction = 0.56f, yFraction = 0.36f, sizeDp = 48f,
        shape = NodeShape.HEX, accent = NodeAccent.EMERALD,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_Q),
        secondaryBindings = listOf(
          InputBinding.key(KeyEvent.KEYCODE_1),
          InputBinding.key(KeyEvent.KEYCODE_2)
        )
      )
      ControlType.CUSTOM_ACTION -> ControlNode(
        id = newId, profileId = active.id, type = type,
        label = "SWP", actionName = "Custom Drag / Swipe",
        xFraction = 0.48f, yFraction = 0.64f,
        targetXFraction = 0.62f, targetYFraction = 0.44f,
        sizeDp = 48f, shape = NodeShape.PILL, accent = NodeAccent.CRIMSON,
        primaryBinding = InputBinding.key(KeyEvent.KEYCODE_X),
        durationMs = 180L
      )
    }
    viewModelScope.launch {
      repository.upsertNode(newNode)
      _uiState.value = _uiState.value.copy(selectedNodeId = newId)
      toast("Added ${type.displayName}")
    }
  }

  fun updateNode(updated: ControlNode) {
    val profiles = _uiState.value.profiles.map { prof ->
      if (prof.id == updated.profileId) {
        prof.copy(nodes = prof.nodes.map { if (it.id == updated.id) updated else it })
      } else prof
    }
    _uiState.value = _uiState.value.copy(profiles = profiles)
    val active = profiles.firstOrNull { it.id == _uiState.value.activeProfileId }
    EngineRuntimeBridge.updateProfiles(profiles, active)

    viewModelScope.launch {
      repository.upsertNode(updated)
    }
  }

  fun moveNodeInMemory(nodeId: String, xFraction: Float, yFraction: Float) {
    val active = _uiState.value.activeProfile ?: return
    val clampedX = xFraction.coerceIn(0.03f, 0.97f)
    val clampedY = yFraction.coerceIn(0.03f, 0.97f)
    val profiles = _uiState.value.profiles.map { prof ->
      if (prof.id == active.id) {
        prof.copy(
          nodes = prof.nodes.map { n ->
            if (n.id == nodeId) n.copy(xFraction = clampedX, yFraction = clampedY) else n
          }
        )
      } else prof
    }
    _uiState.value = _uiState.value.copy(profiles = profiles)
  }

  fun commitNodePosition(nodeId: String) {
    val active = _uiState.value.activeProfile ?: return
    val node = active.nodes.firstOrNull { it.id == nodeId } ?: return
    EngineRuntimeBridge.updateProfiles(_uiState.value.profiles, active)
    viewModelScope.launch { repository.upsertNode(node) }
  }

  fun duplicateNode(node: ControlNode) {
    val cloned = node.copy(
      id = "${node.profileId}_${UUID.randomUUID().toString().take(6)}",
      xFraction = (node.xFraction + 0.06f).coerceAtMost(0.94f),
      yFraction = (node.yFraction + 0.06f).coerceAtMost(0.94f),
      label = "${node.label}+"
    )
    viewModelScope.launch {
      repository.upsertNode(cloned)
      _uiState.value = _uiState.value.copy(selectedNodeId = cloned.id)
      toast("Duplicated control")
    }
  }

  fun deleteNode(nodeId: String) {
    viewModelScope.launch {
      repository.deleteNode(nodeId)
      _uiState.value = _uiState.value.copy(selectedNodeId = null)
      toast("Control removed")
    }
  }

  fun bindSelectedNode(binding: InputBinding) {
    val node = _uiState.value.selectedNode ?: return
    updateNode(node.copy(primaryBinding = binding))
    _uiState.value = _uiState.value.copy(isCapturingBinding = false)
    toast("Bound ${node.label} → ${binding.label}")
  }

  fun updateCursorToggleBinding(binding: InputBinding) {
    updateMouseConfig { it.copy(cursorToggleBinding = binding) }
    _uiState.value = _uiState.value.copy(isCapturingCursorKey = false)
    toast("Cursor hide/show key → ${binding.label}")
  }

  fun saveActiveLayoutNow() {
    val active = _uiState.value.activeProfile ?: return
    EngineRuntimeBridge.updateProfiles(_uiState.value.profiles, active)
    viewModelScope.launch {
      repository.saveProfile(active)
      toast("Saved ${active.name}")
    }
  }

  // Mouse Sensitivity & Left/Right Button Configuration
  fun updateMouseConfig(transform: (MouseLookConfig) -> MouseLookConfig) {
    val active = _uiState.value.activeProfile ?: return
    val next = transform(active.mouseConfig)
    val profiles = _uiState.value.profiles.map {
      if (it.id == active.id) it.copy(mouseConfig = next) else it
    }
    _uiState.value = _uiState.value.copy(profiles = profiles)
    EngineRuntimeBridge.updateProfiles(profiles, profiles.firstOrNull { it.id == active.id })
    viewModelScope.launch {
      repository.updateMouseConfig(active, next)
    }
  }

  fun updateMouseButtonMode(type: ControlType, mode: MouseActionMode, repeatWhileHeld: Boolean? = null) {
    val active = _uiState.value.activeProfile ?: return
    val node = active.nodes.firstOrNull { it.type == type } ?: return
    updateNode(
      node.copy(
        mouseActionMode = mode,
        repeatWhileHeld = repeatWhileHeld ?: node.repeatWhileHeld
      )
    )
  }

  // Overlay & Service Controls
  fun setOverlayOpacity(value: Float) {
    viewModelScope.launch { repository.updateOverlayOpacity(value) }
  }

  fun setShowKeyLabels(enabled: Boolean) {
    viewModelScope.launch { repository.updateShowKeyLabels(enabled) }
  }

  fun setAutoCollapse(enabled: Boolean) {
    viewModelScope.launch { repository.updateAutoCollapse(enabled) }
  }

  fun setScopedGameOnly(enabled: Boolean) {
    viewModelScope.launch { repository.updateScopedGameOnly(enabled) }
    if (!enabled) {
      toast("Overlay can now run outside launched games")
    } else {
      toast("Strict mode: runs only inside launched games")
    }
  }

  fun acceptDisclosure() {
    viewModelScope.launch { repository.acceptDisclosure() }
  }

  fun toggleOverlayService() {
    val ctx = getApplication<Application>()
    if (_uiState.value.isOverlayRunning) {
      stopGameSession()
    } else {
      if (_uiState.value.overlaySettings.scopedGameOnly) {
        val game = _uiState.value.selectedGame
        if (game != null) {
          launchGameSession(game)
        } else {
          toast("Add and launch a game to activate mapping")
        }
        return
      }
      if (!SystemIntegrationHelper.hasOverlayPermission(ctx)) {
        toast("Grant Draw Over Apps permission first")
        SystemIntegrationHelper.openOverlaySettings(ctx)
        return
      }
      FloatingOverlayService.start(ctx)
      toast("Floating overlay started")
    }
  }

  fun toggleEnginePause() {
    val paused = EngineRuntimeBridge.togglePaused()
    toast(if (paused) "Mapping paused" else "Mapping resumed")
  }

  fun togglePointerCapture() {
    if (!_uiState.value.isOverlayRunning) {
      toast("Launch a game first to toggle cursor hide/show")
      return
    }
    val hidden = EngineRuntimeBridge.toggleCursorHidden()
    toast(if (hidden) "Mouse cursor hidden" else "Mouse cursor visible")
  }

  fun launchFreeFire() {
    val ffGame = _uiState.value.games.firstOrNull {
      it.packageName == DefaultProfiles.FREE_FIRE_PKG
    } ?: GameApp(DefaultProfiles.FREE_FIRE_PKG, "Free Fire", isBuiltIn = true)
    launchGameSession(ffGame)
  }
}
