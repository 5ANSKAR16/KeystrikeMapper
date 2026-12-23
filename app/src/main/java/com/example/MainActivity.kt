package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.InputBinding
import com.example.data.model.MappingProfile
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.MouseScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.KeyStrikeTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.flow.collectLatest

private data class NavDestination(
  val tab: AppTab,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
)

private val destinations = listOf(
  NavDestination(AppTab.PROFILES, "Profiles", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_profiles"),
  NavDestination(AppTab.EDITOR, "Editor", Icons.Filled.Edit, Icons.Outlined.Edit, "nav_editor"),
  NavDestination(AppTab.MOUSE, "Mouse", Icons.Filled.Mouse, Icons.Outlined.Mouse, "nav_mouse"),
  NavDestination(AppTab.SETUP, "Setup", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_setup")
)

class MainActivity : ComponentActivity() {
  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val darkBar = Color.parseColor("#0B0E14")
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(darkBar),
      navigationBarStyle = SystemBarStyle.dark(darkBar)
    )
    WindowCompat.getInsetsController(window, window.decorView).apply {
      isAppearanceLightStatusBars = false
      isAppearanceLightNavigationBars = false
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.navigationBars())
    }
    handleDeepLink(intent)

    setContent {
      KeyStrikeTheme {
        KeyStrikeApp(viewModel = viewModel)
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      WindowCompat.getInsetsController(window, window.decorView).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.navigationBars())
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshSystemStatus()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleDeepLink(intent)
  }

  private fun handleDeepLink(intent: Intent?) {
    when (intent?.getStringExtra("open_tab")) {
      "editor" -> viewModel.selectTab(AppTab.EDITOR)
      "mouse" -> viewModel.selectTab(AppTab.MOUSE)
      "setup" -> viewModel.selectTab(AppTab.SETUP)
    }
  }

  // Real physical keyboard capture while Editor "Assign Input" or Cursor Toggle key capture is active
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val st = viewModel.uiState.value
    if ((st.isCapturingBinding || st.isCapturingCursorKey) && event.action == KeyEvent.ACTION_DOWN) {
      if (event.keyCode != KeyEvent.KEYCODE_BACK && event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
        event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
      ) {
        val binding = InputBinding.key(event.keyCode)
        if (st.isCapturingCursorKey) {
          viewModel.updateCursorToggleBinding(binding)
        } else {
          viewModel.bindSelectedNode(binding)
        }
        return true
      }
    }
    return super.dispatchKeyEvent(event)
  }

  // Real physical mouse button & scroll wheel capture while binding capture is active
  override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
    val st = viewModel.uiState.value
    if (st.isCapturingBinding || st.isCapturingCursorKey) {
      when (ev.actionMasked) {
        MotionEvent.ACTION_BUTTON_PRESS -> {
          val btn = ev.actionButton
          if (btn != 0) {
            val binding = InputBinding.mouseButton(btn)
            if (st.isCapturingCursorKey) viewModel.updateCursorToggleBinding(binding)
            else viewModel.bindSelectedNode(binding)
            return true
          }
        }
        MotionEvent.ACTION_SCROLL -> {
          val scrollY = ev.getAxisValue(MotionEvent.AXIS_VSCROLL)
          if (scrollY > 0f) {
            if (st.isCapturingCursorKey) viewModel.updateCursorToggleBinding(InputBinding.scrollUp())
            else viewModel.bindSelectedNode(InputBinding.scrollUp())
            return true
          } else if (scrollY < 0f) {
            if (st.isCapturingCursorKey) viewModel.updateCursorToggleBinding(InputBinding.scrollDown())
            else viewModel.bindSelectedNode(InputBinding.scrollDown())
            return true
          }
        }
      }
    }
    return super.dispatchGenericMotionEvent(ev)
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    val st = viewModel.uiState.value
    if ((st.isCapturingBinding || st.isCapturingCursorKey) &&
      ev.actionMasked == MotionEvent.ACTION_DOWN &&
      (ev.source and android.view.InputDevice.SOURCE_MOUSE) == android.view.InputDevice.SOURCE_MOUSE
    ) {
      val btn = ev.buttonState
      if (btn != 0) {
        val binding = InputBinding.mouseButton(btn)
        if (st.isCapturingCursorKey) viewModel.updateCursorToggleBinding(binding)
        else viewModel.bindSelectedNode(binding)
        return true
      }
    }
    return super.dispatchTouchEvent(ev)
  }
}

@Composable
private fun KeyStrikeApp(viewModel: MainViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  var pendingExportProfile by remember { mutableStateOf<MappingProfile?>(null) }

  // Zero-permission SAF JSON Import
  val importLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.getOrNull()?.let { json ->
        viewModel.importProfileJson(json)
      } ?: viewModel.toast("Could not read JSON file")
    }
  }

  // Zero-permission SAF JSON Export
  val exportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    val target = pendingExportProfile ?: state.activeProfile
    if (uri != null && target != null) {
      val json = viewModel.exportProfileJson(target)
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
        viewModel.toast("Exported ${target.name}.json")
      }.onFailure {
        viewModel.toast("Export failed")
      }
    }
    pendingExportProfile = null
  }

  LaunchedEffect(Unit) {
    viewModel.messages.collectLatest { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  BackHandler(enabled = state.isCapturingBinding || state.isCapturingCursorKey || state.currentTab != AppTab.PROFILES) {
    when {
      state.isCapturingBinding -> viewModel.setCapturingBinding(false)
      state.isCapturingCursorKey -> viewModel.setCapturingCursorKey(false)
      else -> viewModel.selectTab(AppTab.PROFILES)
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            windowInsets = WindowInsets.navigationBars
          ) {
            destinations.forEach { dest ->
              val selected = state.currentTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label
                  )
                },
                label = {
                  Text(dest.label, style = MaterialTheme.typography.labelSmall)
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useRail) {
          NavigationRail(
            modifier = Modifier
              .fillMaxHeight()
              .windowInsetsPadding(WindowInsets.navigationBars),
            containerColor = MaterialTheme.colorScheme.surface
          ) {
            destinations.forEach { dest ->
              val selected = state.currentTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label
                  )
                },
                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          when (state.currentTab) {
            AppTab.PROFILES -> ProfilesScreen(
              state = state,
              onSelectGame = viewModel::selectGame,
              onAddGame = viewModel::addGame,
              onDeleteGame = viewModel::deleteGame,
              onRefreshInstalledApps = viewModel::loadInstalledApps,
              onLaunchGame = viewModel::launchGameSession,
              onStopSession = viewModel::stopGameSession,
              onActivateProfile = viewModel::activateProfile,
              onCreateProfile = viewModel::createProfile,
              onDuplicateProfile = viewModel::duplicateProfile,
              onRenameProfile = viewModel::renameProfile,
              onDeleteProfile = viewModel::deleteProfile,
              onImportJson = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
              onExportJson = { profile ->
                pendingExportProfile = profile
                val fileName = "${profile.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}.json"
                exportLauncher.launch(fileName)
              },
              onResetProfile = viewModel::resetActiveProfileToDefault,
              onOpenEditor = { viewModel.selectTab(AppTab.EDITOR) },
              onOpenSetup = { viewModel.selectTab(AppTab.SETUP) },
              onToggleOverlay = viewModel::toggleOverlayService
            )

            AppTab.EDITOR -> EditorScreen(
              state = state,
              onSelectNode = viewModel::selectNode,
              onAddNode = viewModel::addControlNode,
              onMoveNode = viewModel::moveNodeInMemory,
              onCommitNode = viewModel::commitNodePosition,
              onUpdateNode = viewModel::updateNode,
              onBindNode = viewModel::bindSelectedNode,
              onStartCapture = { viewModel.setCapturingBinding(true) },
              onCancelCapture = { viewModel.setCapturingBinding(false) },
              onDuplicateNode = viewModel::duplicateNode,
              onDeleteNode = viewModel::deleteNode,
              onAspectPreset = viewModel::updateAspectPreset,
              onPickBackgroundUri = viewModel::updateBackgroundUri,
              onResetProfile = viewModel::resetActiveProfileToDefault,
              onSaveLayout = viewModel::saveActiveLayoutNow
            )

            AppTab.MOUSE -> MouseScreen(
              state = state,
              onUpdateMouseConfig = viewModel::updateMouseConfig,
              onUpdateMouseButtonMode = viewModel::updateMouseButtonMode,
              onStartCursorKeyCapture = { viewModel.setCapturingCursorKey(true) },
              onCancelCursorKeyCapture = { viewModel.setCapturingCursorKey(false) },
              onBindCursorToggleKey = viewModel::updateCursorToggleBinding,
              onToggleCapture = viewModel::togglePointerCapture,
              onJumpToEditor = { viewModel.selectTab(AppTab.EDITOR) }
            )

            AppTab.SETUP -> SetupScreen(
              state = state,
              onRefresh = viewModel::refreshSystemStatus,
              onToggleOverlay = viewModel::toggleOverlayService,
              onTogglePause = viewModel::toggleEnginePause,
              onStopSession = viewModel::stopGameSession,
              onScopedGameOnlyChange = viewModel::setScopedGameOnly,
              onOpacityChange = viewModel::setOverlayOpacity,
              onShowLabelsChange = viewModel::setShowKeyLabels,
              onAutoCollapseChange = viewModel::setAutoCollapse,
              onAcceptDisclosure = viewModel::acceptDisclosure,
              onLaunchGame = viewModel::launchFreeFire
            )
          }
        }
      }
    }
  }
}
