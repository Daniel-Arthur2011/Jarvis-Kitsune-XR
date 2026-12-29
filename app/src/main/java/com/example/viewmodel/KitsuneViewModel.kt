package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DeviceHardwareManager
import com.example.core.KitsuneVisionAnalyzer
import com.example.core.ZipUpdateValidator
import com.example.data.BrowserBookmark
import com.example.data.BrowserHistoryEntry
import com.example.data.BrowserTab
import com.example.data.CameraPriorityMode
import com.example.data.ConnectedController
import com.example.data.DeviceTelemetry
import com.example.data.FloatingWindowKind
import com.example.data.FloatingWindowState
import com.example.data.InstalledAppInfo
import com.example.data.JarvisMessage
import com.example.data.KitsuneDestination
import com.example.data.KitsunePreferencesRepository
import com.example.data.KitsuneSettings
import com.example.data.VisionFrameState
import com.example.data.ZipUpdateValidation
import com.example.jarvis.JarvisAction
import com.example.jarvis.JarvisRepository
import com.example.jarvis.JarvisVoiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "KitsuneViewModel"

class KitsuneViewModel(application: Application) : AndroidViewModel(application) {

    val prefsRepo = KitsunePreferencesRepository(application)
    val hardware = DeviceHardwareManager(application)
    private val jarvisRepo = JarvisRepository()

    val settings: StateFlow<KitsuneSettings> = prefsRepo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        KitsuneSettings()
    )

    val bookmarks: StateFlow<List<BrowserBookmark>> = prefsRepo.bookmarksFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    val browserHistory: StateFlow<List<BrowserHistoryEntry>> = prefsRepo.historyFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    private val _currentDestination = MutableStateFlow(KitsuneDestination.HOME)
    val currentDestination: StateFlow<KitsuneDestination> = _currentDestination.asStateFlow()

    private val _backStack = MutableStateFlow<List<KitsuneDestination>>(emptyList())

    private val _visionState = MutableStateFlow(VisionFrameState())
    val visionState: StateFlow<VisionFrameState> = _visionState.asStateFlow()

    private val _cameraPriority = MutableStateFlow(CameraPriorityMode.SHARED_OPTICAL)
    val cameraPriority: StateFlow<CameraPriorityMode> = _cameraPriority.asStateFlow()

    private val _telemetry = MutableStateFlow(hardware.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    val torchEnabled: StateFlow<Boolean> = hardware.torchEnabled
    val controllers: StateFlow<List<ConnectedController>> = hardware.controllers

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _floatingWindows = MutableStateFlow<List<FloatingWindowState>>(emptyList())
    val floatingWindows: StateFlow<List<FloatingWindowState>> = _floatingWindows.asStateFlow()
    private var nextZOrder = 1

    private val _browserTabs = MutableStateFlow(
        listOf(BrowserTab(UUID.randomUUID().toString(), "https://www.google.com", "Google"))
    )
    val browserTabs: StateFlow<List<BrowserTab>> = _browserTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_browserTabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _jarvisMessages = MutableStateFlow<List<JarvisMessage>>(emptyList())
    val jarvisMessages: StateFlow<List<JarvisMessage>> = _jarvisMessages.asStateFlow()

    private val _jarvisStreamingText = MutableStateFlow<String?>(null)
    val jarvisStreamingText: StateFlow<String?> = _jarvisStreamingText.asStateFlow()

    private val _jarvisLoading = MutableStateFlow(false)
    val jarvisLoading: StateFlow<Boolean> = _jarvisLoading.asStateFlow()

    private val _jarvisError = MutableStateFlow<String?>(null)
    val jarvisError: StateFlow<String?> = _jarvisError.asStateFlow()

    private val _zipValidation = MutableStateFlow<ZipUpdateValidation?>(null)
    val zipValidation: StateFlow<ZipUpdateValidation?> = _zipValidation.asStateFlow()

    private val _lastCapturedKey = MutableStateFlow<String?>(null)
    val lastCapturedKey: StateFlow<String?> = _lastCapturedKey.asStateFlow()

    private val _virtualNotes = MutableStateFlow("• Notas rápidas XR salvas na sessão atual.\n• Use comandos de voz ou teclado.")
    val virtualNotes: StateFlow<String> = _virtualNotes.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var telemetryJob: Job? = null
    private var jarvisJob: Job? = null
    private var autoFlashLockMs = 0L
    private var appliedInitialVr = false

    val visionAnalyzer = KitsuneVisionAnalyzer { frame ->
        _visionState.value = frame
        maybeAutoTorch(frame)
    }

    val voiceManager = JarvisVoiceManager(application) { spoken ->
        sendJarvisMessage(spoken)
    }

    init {
        hardware.startListeners()
        syncAnalyzerWithSettings(settings.value)
        refreshInstalledApps()

        viewModelScope.launch {
            settings.collect { s ->
                syncAnalyzerWithSettings(s)
                if (!appliedInitialVr && s.launchIntoVrMode) {
                    appliedInitialVr = true
                    navigateTo(KitsuneDestination.VR_BOX)
                }
            }
        }

        viewModelScope.launch {
            prefsRepo.jarvisHistoryFlow.collect { saved ->
                if (_jarvisMessages.value.isEmpty() && saved.isNotEmpty()) {
                    _jarvisMessages.value = saved
                } else if (_jarvisMessages.value.isEmpty()) {
                    _jarvisMessages.value = listOf(
                        JarvisMessage(
                            id = "welcome",
                            isUser = false,
                            text = "Kitsune XR online. Sou JARVIS. Diga um comando local (ex.: \"abrir VR\", \"ligar lanterna\", \"status\") ou faça qualquer pergunta com Gemini.",
                            source = "LOCAL",
                            timestampMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }

        telemetryJob = viewModelScope.launch {
            while (isActive) {
                val estBrightness = _visionState.value.luminance
                _telemetry.value = hardware.readTelemetry(estBrightness)
                val waitMs = if (settings.value.ecoModeEnabled) 4500L else 2000L
                delay(waitMs)
            }
        }
    }

    private fun syncAnalyzerWithSettings(s: KitsuneSettings) {
        visionAnalyzer.targetFps = if (s.ecoModeEnabled) 10 else s.visualQuality.targetFps
        visionAnalyzer.isFrontCamera = s.cameraUseFront
        visionAnalyzer.handTrackingEnabled = s.handTrackingEnabled
        visionAnalyzer.fakeGyroEnabled = s.fakeGyroEnabled
        visionAnalyzer.wallSensorEnabled = s.wallSensorEnabled || _currentDestination.value == KitsuneDestination.WALL_SENSOR
        visionAnalyzer.motionSensitivity = s.motionSensitivity
        visionAnalyzer.motionSmoothing = s.motionSmoothing
        visionAnalyzer.handSensitivity = s.handSensitivity
        visionAnalyzer.handSmoothing = s.handSmoothing
    }

    private fun maybeAutoTorch(frame: VisionFrameState) {
        val s = settings.value
        if (!s.autoFlashOnDarkness || !hardware.readTelemetry().hasFlashlight) return
        val now = System.currentTimeMillis()
        if (now - autoFlashLockMs < 4000L) return
        val hardwareLux = _telemetry.value.ambientLux
        val darkBySensor = hardwareLux != null && hardwareLux < 8f
        val darkByCam = hardwareLux == null && frame.isDarkEnvironment
        val brightBySensor = hardwareLux != null && hardwareLux > 28f
        val brightByCam = hardwareLux == null && frame.luminance > 0.34f

        if ((darkBySensor || darkByCam) && !torchEnabled.value) {
            if (hardware.setTorch(true)) {
                autoFlashLockMs = now
                emitToast("Ambiente escuro detectado — lanterna ativada automaticamente.")
            }
        } else if ((brightBySensor || brightByCam) && torchEnabled.value) {
            hardware.setTorch(false)
            autoFlashLockMs = now
        }
    }

    fun navigateTo(destination: KitsuneDestination) {
        if (_currentDestination.value == destination) return
        _backStack.update { it + _currentDestination.value }
        _currentDestination.value = destination
        visionAnalyzer.wallSensorEnabled = settings.value.wallSensorEnabled ||
            destination == KitsuneDestination.WALL_SENSOR
    }

    fun navigateBack(): Boolean {
        val stack = _backStack.value
        if (stack.isEmpty()) {
            if (_currentDestination.value != KitsuneDestination.HOME) {
                _currentDestination.value = KitsuneDestination.HOME
                return true
            }
            return false
        }
        val previous = stack.last()
        _backStack.value = stack.dropLast(1)
        _currentDestination.value = previous
        visionAnalyzer.wallSensorEnabled = settings.value.wallSensorEnabled ||
            previous == KitsuneDestination.WALL_SENSOR
        return true
    }

    fun goHome() {
        _backStack.value = emptyList()
        _currentDestination.value = KitsuneDestination.HOME
    }

    fun updateSettings(transform: (KitsuneSettings) -> KitsuneSettings) {
        viewModelScope.launch {
            prefsRepo.updateSettings(transform)
        }
    }

    fun setCameraPriority(mode: CameraPriorityMode) {
        _cameraPriority.value = mode
        when (mode) {
            CameraPriorityMode.PASSTHROUGH_ONLY -> {
                visionAnalyzer.handTrackingEnabled = false
                visionAnalyzer.fakeGyroEnabled = false
                visionAnalyzer.wallSensorEnabled = false
            }
            CameraPriorityMode.HAND_TRACKING -> {
                visionAnalyzer.handTrackingEnabled = true
                visionAnalyzer.wallSensorEnabled = false
            }
            CameraPriorityMode.FAKE_GYRO -> {
                visionAnalyzer.fakeGyroEnabled = true
                visionAnalyzer.wallSensorEnabled = false
            }
            CameraPriorityMode.WALL_SENSOR -> {
                visionAnalyzer.wallSensorEnabled = true
            }
            CameraPriorityMode.SHARED_OPTICAL -> syncAnalyzerWithSettings(settings.value)
        }
        emitToast("Prioridade da câmera: ${mode.label}")
    }

    fun toggleTorch() {
        if (!_telemetry.value.hasFlashlight) {
            emitToast("Este aparelho não informou suporte a flash/lanterna.")
            return
        }
        val next = !torchEnabled.value
        val ok = hardware.setTorch(next)
        if (!ok) {
            emitToast("Não foi possível alternar a lanterna (verifique permissão/uso da câmera).")
        }
    }

    fun switchCamera() {
        val nextFront = !settings.value.cameraUseFront
        updateSettings { it.copy(cameraUseFront = nextFront) }
        emitToast(if (nextFront) "Alternando para câmera frontal." else "Alternando para câmera traseira.")
    }

    fun recalibrateGyro() {
        visionAnalyzer.recalibrateGyro()
        hardware.vibrateLight()
        emitToast("Fake Gyro recalibrado.")
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _appsLoading.value = true
            val apps = withContext(Dispatchers.IO) { hardware.loadInstalledApps() }
            _installedApps.value = apps
            _appsLoading.value = false
        }
    }

    fun launchInstalledApp(packageName: String) {
        val ok = hardware.launchApp(packageName)
        if (!ok) {
            emitToast("Não foi possível abrir o aplicativo selecionado.")
        }
    }

    fun toggleFavoritePackage(packageName: String) {
        updateSettings { s ->
            val set = s.favoritePackages.toMutableSet()
            if (!set.add(packageName)) set.remove(packageName)
            s.copy(favoritePackages = set)
        }
    }

    fun toggleFavoriteModule(routeKey: String) {
        updateSettings { s ->
            val set = s.favoriteModules.toMutableSet()
            if (!set.add(routeKey)) set.remove(routeKey)
            s.copy(favoriteModules = set)
        }
    }

    fun refreshControllers() {
        hardware.refreshControllers()
        val count = controllers.value.size
        emitToast(
            if (count == 0) "Nenhum controle externo detectado."
            else "$count dispositivo(s) de entrada detectado(s)."
        )
    }

    fun onKeyCaptured(keyName: String) {
        _lastCapturedKey.value = keyName
    }

    fun updateButtonMapping(action: String, keyName: String) {
        updateSettings { s ->
            val updated = s.buttonMappings.toMutableMap()
            updated[action] = keyName
            s.copy(buttonMappings = updated)
        }
        emitToast("Botão '$action' mapeado para $keyName.")
    }

    // Floating Windows Manager
    fun openFloatingWindow(kind: FloatingWindowKind) {
        _floatingWindows.update { list ->
            val existing = list.find { it.kind == kind }
            if (existing != null) {
                list.map {
                    if (it.id == existing.id) it.copy(minimized = false, zOrder = nextZOrder++)
                    else it
                }
            } else {
                val offset = (list.size * 22f).coerceAtMost(88f)
                list + FloatingWindowState(
                    id = UUID.randomUUID().toString(),
                    kind = kind,
                    offsetX = 24f + offset,
                    offsetY = 96f + offset,
                    widthDp = if (kind == FloatingWindowKind.VIRTUAL_PAD) 280f else 252f,
                    heightDp = if (kind == FloatingWindowKind.QUICK_CONTROLS) 230f else 210f,
                    zOrder = nextZOrder++
                )
            }
        }
    }

    fun bringWindowToFront(id: String) {
        _floatingWindows.update { list ->
            list.map { if (it.id == id) it.copy(zOrder = nextZOrder++) else it }
        }
    }

    fun moveFloatingWindow(id: String, dx: Float, dy: Float) {
        _floatingWindows.update { list ->
            list.map {
                if (it.id == id && !it.maximized) {
                    it.copy(
                        offsetX = (it.offsetX + dx).coerceIn(0f, 320f),
                        offsetY = (it.offsetY + dy).coerceIn(48f, 640f)
                    )
                } else it
            }
        }
    }

    fun resizeFloatingWindow(id: String, dw: Float, dh: Float) {
        _floatingWindows.update { list ->
            list.map {
                if (it.id == id && !it.maximized) {
                    it.copy(
                        widthDp = (it.widthDp + dw).coerceIn(190f, 360f),
                        heightDp = (it.heightDp + dh).coerceIn(150f, 440f)
                    )
                } else it
            }
        }
    }

    fun toggleMinimizeWindow(id: String) {
        _floatingWindows.update { list ->
            list.map { if (it.id == id) it.copy(minimized = !it.minimized) else it }
        }
    }

    fun toggleMaximizeWindow(id: String) {
        _floatingWindows.update { list ->
            list.map { if (it.id == id) it.copy(maximized = !it.maximized, minimized = false, zOrder = nextZOrder++) else it }
        }
    }

    fun closeFloatingWindow(id: String) {
        _floatingWindows.update { list -> list.filterNot { it.id == id } }
    }

    fun updateVirtualNotes(text: String) {
        _virtualNotes.value = text
    }

    // Browser Tabs / Bookmarks / History
    fun openNewBrowserTab(url: String = "https://www.google.com") {
        val tab = BrowserTab(UUID.randomUUID().toString(), normalizeUrl(url), "Nova aba")
        _browserTabs.update { it + tab }
        _activeTabId.value = tab.id
    }

    fun selectBrowserTab(id: String) {
        _activeTabId.value = id
    }

    fun closeBrowserTab(id: String) {
        _browserTabs.update { current ->
            if (current.size <= 1) current
            else current.filterNot { it.id == id }
        }
        if (_browserTabs.value.none { it.id == _activeTabId.value }) {
            _activeTabId.value = _browserTabs.value.first().id
        }
    }

    fun updateActiveTab(url: String, title: String) {
        val activeId = _activeTabId.value
        _browserTabs.update { tabs ->
            tabs.map { if (it.id == activeId) it.copy(url = url, title = title.ifBlank { url }) else it }
        }
        if (url.startsWith("http")) {
            viewModelScope.launch {
                val updated = (listOf(BrowserHistoryEntry(url, title.ifBlank { url }, System.currentTimeMillis())) +
                    browserHistory.value.filterNot { it.url == url }).take(50)
                prefsRepo.saveHistory(updated)
            }
        }
    }

    fun toggleBookmark(url: String, title: String) {
        viewModelScope.launch {
            val current = bookmarks.value
            val exists = current.any { it.url == url }
            val next = if (exists) current.filterNot { it.url == url }
            else listOf(BrowserBookmark(url, title.ifBlank { url })) + current
            prefsRepo.saveBookmarks(next)
            emitToast(if (exists) "Removido dos favoritos." else "Salvo nos favoritos do navegador.")
        }
    }

    fun clearBrowserHistory() {
        viewModelScope.launch {
            prefsRepo.saveHistory(emptyList())
            emitToast("Histórico do navegador limpo.")
        }
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "https://www.google.com"
        return when {
            trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
    }

    // JARVIS Assistant
    fun sendJarvisMessage(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isBlank()) return
        _jarvisError.value = null

        val userMsg = JarvisMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = prompt,
            source = "USER",
            timestampMs = System.currentTimeMillis()
        )
        appendJarvisMessage(userMsg)

        val t = _telemetry.value
        val ramText = "RAM ${t.ramUsedMb}/${t.ramTotalMb} MB"
        val batText = "Bateria ${t.batteryPercent}%" + if (t.isCharging) " (carregando)" else ""

        val local = jarvisRepo.matchLocalCommand(prompt, ramText, batText)
        if (local != null) {
            val replyMsg = JarvisMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = local.reply,
                source = "LOCAL",
                timestampMs = System.currentTimeMillis()
            )
            appendJarvisMessage(replyMsg)
            voiceManager.speak(local.reply, settings.value.jarvisTtsEnabled)
            executeJarvisAction(local.action)
            return
        }

        if (!settings.value.jarvisGeminiEnabled) {
            val notice = "IA Gemini desativada nas configurações. Comandos locais continuam ativos — diga \"ajuda\" para ver a lista."
            appendJarvisMessage(
                JarvisMessage(UUID.randomUUID().toString(), false, notice, "LOCAL", System.currentTimeMillis())
            )
            return
        }

        jarvisJob?.cancel()
        jarvisJob = viewModelScope.launch {
            _jarvisLoading.value = true
            _jarvisStreamingText.value = null
            try {
                val historyPairs = _jarvisMessages.value
                    .dropLast(1)
                    .filter { it.source != "ERRO" }
                    .map { it.isUser to it.text }

                val full = jarvisRepo.streamGeminiReply(
                    prompt = prompt,
                    historyPairs = historyPairs,
                    onChunk = { partial ->
                        _jarvisLoading.value = false
                        _jarvisStreamingText.value = partial
                    }
                )
                _jarvisStreamingText.value = null
                _jarvisLoading.value = false

                if (full.isNotBlank()) {
                    appendJarvisMessage(
                        JarvisMessage(UUID.randomUUID().toString(), false, full, "GEMINI", System.currentTimeMillis())
                    )
                    voiceManager.speak(full, settings.value.jarvisTtsEnabled)
                } else {
                    val emptyMsg = "O Gemini retornou uma resposta vazia. Tente novamente."
                    _jarvisError.value = emptyMsg
                    appendJarvisMessage(
                        JarvisMessage(UUID.randomUUID().toString(), false, emptyMsg, "ERRO", System.currentTimeMillis())
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _jarvisLoading.value = false
                _jarvisStreamingText.value = null
                val msg = "Tempo limite atingido ao consultar Gemini. Verifique a conexão e tente novamente."
                _jarvisError.value = msg
                Log.e(TAG, "JARVIS Gemini timed out", e)
            } catch (e: CancellationException) {
                _jarvisLoading.value = false
                _jarvisStreamingText.value = null
                throw e
            } catch (e: Exception) {
                _jarvisLoading.value = false
                _jarvisStreamingText.value = null
                val msg = "Erro ao consultar Gemini via Firebase AI Logic: ${e.localizedMessage ?: "falha desconhecida"}."
                _jarvisError.value = msg
                appendJarvisMessage(
                    JarvisMessage(UUID.randomUUID().toString(), false, msg, "ERRO", System.currentTimeMillis())
                )
                Log.e(TAG, "JARVIS Gemini error", e)
            }
        }
    }

    private fun executeJarvisAction(action: JarvisAction) {
        when (action) {
            JarvisAction.NONE -> Unit
            is JarvisAction.OpenDestination -> {
                val dest = KitsuneDestination.entries.firstOrNull { it.route == action.route }
                if (dest != null) navigateTo(dest)
            }
            is JarvisAction.ToggleTorch -> {
                val ok = hardware.setTorch(action.enabled)
                if (!ok) emitToast("Flash indisponível ou permissão de câmera ausente.")
            }
            is JarvisAction.SetEcoMode -> updateSettings { it.copy(ecoModeEnabled = action.enabled) }
            is JarvisAction.SetHandTracking -> updateSettings { it.copy(handTrackingEnabled = action.enabled) }
            JarvisAction.RecalibrateGyro -> recalibrateGyro()
            JarvisAction.OpenFloatingControls -> openFloatingWindow(FloatingWindowKind.QUICK_CONTROLS)
            is JarvisAction.OpenInstalledApp -> {
                val match = _installedApps.value.firstOrNull {
                    it.label.contains(action.query, ignoreCase = true) ||
                        it.packageName.contains(action.query, ignoreCase = true)
                }
                if (match != null) {
                    launchInstalledApp(match.packageName)
                } else {
                    emitToast("Aplicativo '${action.query}' não encontrado.")
                }
            }
        }
    }

    private fun appendJarvisMessage(msg: JarvisMessage) {
        val next = (_jarvisMessages.value + msg).takeLast(40)
        _jarvisMessages.value = next
        viewModelScope.launch { prefsRepo.saveJarvisHistory(next) }
    }

    fun clearJarvisHistory() {
        val welcome = listOf(
            JarvisMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Histórico reiniciado. Pronto para novos comandos.",
                source = "LOCAL",
                timestampMs = System.currentTimeMillis()
            )
        )
        _jarvisMessages.value = welcome
        _jarvisError.value = null
        viewModelScope.launch { prefsRepo.saveJarvisHistory(welcome) }
    }

    // ZIP Update Validator
    fun validateUpdateZip(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ZipUpdateValidator.validate(getApplication(), uri)
            }
            _zipValidation.value = result
            emitToast(if (result.isValid) "Pacote ZIP validado!" else "Atenção na validação do ZIP.")
        }
    }

    fun clearZipValidation() {
        _zipValidation.value = null
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        telemetryJob?.cancel()
        jarvisJob?.cancel()
        hardware.stopListeners()
        voiceManager.release()
    }
}
