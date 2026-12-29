package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appcheck.configureAppCheck
import com.example.data.FloatingWindowKind
import com.example.data.KitsuneDestination
import com.example.ui.components.FloatingWindowOverlay
import com.example.ui.components.KitsuneBackdrop
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.CameraPassthroughScreen
import com.example.ui.screens.CombatModeScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GamesEmulatorsScreen
import com.example.ui.screens.HandTrackingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JarvisScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VrBoxScreen
import com.example.ui.screens.WallSensorScreen
import com.example.ui.theme.KitsuneXRTheme
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.KitsuneViewModel

class MainActivity : ComponentActivity() {

    private var activeViewModel: KitsuneViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            KitsuneXRTheme {
                val vm: KitsuneViewModel = viewModel()
                activeViewModel = vm
                KitsuneXrApp(vm)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val vm = activeViewModel
            val keyName = KeyEvent.keyCodeToString(event.keyCode)
            val isExternalGamepadOrKey = event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
                event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
                event.keyCode != KeyEvent.KEYCODE_BACK
            if (isExternalGamepadOrKey) {
                vm?.onKeyCaptured(keyName)
                val mapping = vm?.settings?.value?.buttonMappings
                when (keyName) {
                    mapping?.get("COMBAT") -> {
                        vm?.navigateTo(KitsuneDestination.COMBAT)
                        return true
                    }
                    mapping?.get("JARVIS") -> {
                        vm?.navigateTo(KitsuneDestination.JARVIS)
                        return true
                    }
                    mapping?.get("MENU") -> {
                        vm?.goHome()
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun KitsuneXrApp(viewModel: KitsuneViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val cameraPriority by viewModel.cameraPriority.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val torchEnabled by viewModel.torchEnabled.collectAsStateWithLifecycle()
    val controllers by viewModel.controllers.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val floatingWindows by viewModel.floatingWindows.collectAsStateWithLifecycle()
    val browserTabs by viewModel.browserTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val browserHistory by viewModel.browserHistory.collectAsStateWithLifecycle()
    val jarvisMessages by viewModel.jarvisMessages.collectAsStateWithLifecycle()
    val jarvisStreaming by viewModel.jarvisStreamingText.collectAsStateWithLifecycle()
    val jarvisLoading by viewModel.jarvisLoading.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceManager.isListening.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceManager.voiceStatus.collectAsStateWithLifecycle()
    val zipValidation by viewModel.zipValidation.collectAsStateWithLifecycle()
    val lastCapturedKey by viewModel.lastCapturedKey.collectAsStateWithLifecycle()
    val virtualNotes by viewModel.virtualNotes.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            Toast.makeText(context, "Permissão de câmera negada. Recursos ópticos ficarão indisponíveis.", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.voiceManager.startListening()
        } else {
            Toast.makeText(context, "Permissão de microfone negada. Use texto no JARVIS.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Always support Android Back navigation from every secondary screen
    BackHandler(enabled = destination != KitsuneDestination.HOME) {
        viewModel.navigateBack()
    }

    Scaffold(
        containerColor = VoidBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        KitsuneBackdrop(
            glowIntensity = settings.neonGlowIntensity,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (destination) {
                    KitsuneDestination.HOME -> HomeScreen(
                        settings = settings,
                        telemetry = telemetry,
                        torchEnabled = torchEnabled,
                        controllersCount = controllers.size,
                        onNavigate = viewModel::navigateTo,
                        onToggleTorch = viewModel::toggleTorch,
                        onToggleEcoMode = {
                            viewModel.updateSettings { it.copy(ecoModeEnabled = !it.ecoModeEnabled) }
                        },
                        onOpenFloatingWindow = viewModel::openFloatingWindow
                    )

                    KitsuneDestination.VR_BOX -> VrBoxScreen(
                        settings = settings,
                        telemetry = telemetry,
                        visionState = visionState,
                        analyzer = viewModel.visionAnalyzer,
                        hasCameraPermission = hasCameraPermission,
                        onUpdateSettings = viewModel::updateSettings,
                        onRecalibrateGyro = viewModel::recalibrateGyro,
                        onNavigate = viewModel::navigateTo,
                        onBack = viewModel::navigateBack,
                        onNotify = viewModel::emitToast
                    )

                    KitsuneDestination.HAND_TRACKING -> HandTrackingScreen(
                        settings = settings,
                        visionState = visionState,
                        analyzer = viewModel.visionAnalyzer,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onUpdateSettings = viewModel::updateSettings,
                        onSwitchCamera = viewModel::switchCamera,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.CAMERA -> CameraPassthroughScreen(
                        settings = settings,
                        telemetry = telemetry,
                        visionState = visionState,
                        cameraPriority = cameraPriority,
                        torchEnabled = torchEnabled,
                        analyzer = viewModel.visionAnalyzer,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onUpdateSettings = viewModel::updateSettings,
                        onSetPriority = viewModel::setCameraPriority,
                        onSwitchCamera = viewModel::switchCamera,
                        onToggleTorch = viewModel::toggleTorch,
                        onRecalibrateGyro = viewModel::recalibrateGyro,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.WALL_SENSOR -> WallSensorScreen(
                        settings = settings,
                        visionState = visionState,
                        analyzer = viewModel.visionAnalyzer,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onUpdateSettings = viewModel::updateSettings,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.JARVIS -> JarvisScreen(
                        settings = settings,
                        messages = jarvisMessages,
                        streamingText = jarvisStreaming,
                        isLoading = jarvisLoading,
                        isListening = isListening,
                        voiceStatus = voiceStatus,
                        hasMicPermission = hasMicPermission,
                        onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onToggleListening = {
                            if (isListening) viewModel.voiceManager.stopListening()
                            else viewModel.voiceManager.startListening()
                        },
                        onSendMessage = viewModel::sendJarvisMessage,
                        onToggleTts = {
                            viewModel.updateSettings { it.copy(jarvisTtsEnabled = !it.jarvisTtsEnabled) }
                        },
                        onClearHistory = viewModel::clearJarvisHistory,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.BROWSER -> BrowserScreen(
                        tabs = browserTabs,
                        activeTabId = activeTabId,
                        bookmarks = bookmarks,
                        history = browserHistory,
                        normalizeUrl = viewModel::normalizeUrl,
                        onNewTab = viewModel::openNewBrowserTab,
                        onSelectTab = viewModel::selectBrowserTab,
                        onCloseTab = viewModel::closeBrowserTab,
                        onUpdateTab = viewModel::updateActiveTab,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onClearHistory = viewModel::clearBrowserHistory,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.APPS -> AppsScreen(
                        apps = installedApps,
                        isLoading = appsLoading,
                        favoritePackages = settings.favoritePackages,
                        hardware = viewModel.hardware,
                        onLaunchApp = viewModel::launchInstalledApp,
                        onToggleFavorite = viewModel::toggleFavoritePackage,
                        onRefresh = viewModel::refreshInstalledApps,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.GAMES -> GamesEmulatorsScreen(
                        emulatorsOnly = false,
                        apps = installedApps,
                        settings = settings,
                        controllers = controllers,
                        lastCapturedKey = lastCapturedKey,
                        hardware = viewModel.hardware,
                        onLaunchApp = viewModel::launchInstalledApp,
                        onToggleFavorite = viewModel::toggleFavoritePackage,
                        onRefreshControllers = viewModel::refreshControllers,
                        onUpdateMapping = viewModel::updateButtonMapping,
                        onOpenVirtualPad = { viewModel.openFloatingWindow(FloatingWindowKind.VIRTUAL_PAD) },
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.EMULATORS -> GamesEmulatorsScreen(
                        emulatorsOnly = true,
                        apps = installedApps,
                        settings = settings,
                        controllers = controllers,
                        lastCapturedKey = lastCapturedKey,
                        hardware = viewModel.hardware,
                        onLaunchApp = viewModel::launchInstalledApp,
                        onToggleFavorite = viewModel::toggleFavoritePackage,
                        onRefreshControllers = viewModel::refreshControllers,
                        onUpdateMapping = viewModel::updateButtonMapping,
                        onOpenVirtualPad = { viewModel.openFloatingWindow(FloatingWindowKind.VIRTUAL_PAD) },
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.FAVORITES -> FavoritesScreen(
                        settings = settings,
                        apps = installedApps,
                        bookmarks = bookmarks,
                        hardware = viewModel.hardware,
                        onNavigate = viewModel::navigateTo,
                        onLaunchApp = viewModel::launchInstalledApp,
                        onOpenUrlInBrowser = { url ->
                            viewModel.openNewBrowserTab(url)
                            viewModel.navigateTo(KitsuneDestination.BROWSER)
                        },
                        onToggleFavoritePackage = viewModel::toggleFavoritePackage,
                        onToggleFavoriteModule = viewModel::toggleFavoriteModule,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onBack = viewModel::navigateBack
                    )

                    KitsuneDestination.COMBAT -> CombatModeScreen(
                        telemetry = telemetry,
                        visionState = visionState,
                        torchEnabled = torchEnabled,
                        onToggleTorch = viewModel::toggleTorch,
                        onRecalibrateGyro = viewModel::recalibrateGyro,
                        onExit = viewModel::navigateBack
                    )

                    KitsuneDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        telemetry = telemetry,
                        hasCameraPermission = hasCameraPermission,
                        hasMicPermission = hasMicPermission,
                        zipValidation = zipValidation,
                        onUpdateSettings = viewModel::updateSettings,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onPickUpdateZip = viewModel::validateUpdateZip,
                        onClearZipValidation = viewModel::clearZipValidation,
                        onBack = viewModel::navigateBack
                    )
                }

                // Floating Virtual Windows Layer (accessible over internal modules)
                FloatingWindowOverlay(
                    windows = floatingWindows,
                    telemetry = telemetry,
                    visionState = visionState,
                    torchEnabled = torchEnabled,
                    notesText = virtualNotes,
                    onNotesChange = viewModel::updateVirtualNotes,
                    onBringToFront = viewModel::bringWindowToFront,
                    onMove = viewModel::moveFloatingWindow,
                    onResize = viewModel::resizeFloatingWindow,
                    onToggleMinimize = viewModel::toggleMinimizeWindow,
                    onToggleMaximize = viewModel::toggleMaximizeWindow,
                    onClose = viewModel::closeFloatingWindow,
                    onToggleTorch = viewModel::toggleTorch,
                    onRecalibrateGyro = viewModel::recalibrateGyro,
                    onOpenJarvis = { viewModel.navigateTo(KitsuneDestination.JARVIS) },
                    onOpenVr = { viewModel.navigateTo(KitsuneDestination.VR_BOX) }
                )
            }
        }
    }
}
