package com.example.data

enum class KitsuneDestination(val route: String, val label: String) {
    HOME("home", "Início"),
    VR_BOX("vr_box", "VR Box"),
    HAND_TRACKING("hand_tracking", "Hand Tracking"),
    CAMERA("camera", "Passthrough"),
    WALL_SENSOR("wall_sensor", "Sensor de Parede"),
    JARVIS("jarvis", "JARVIS"),
    BROWSER("browser", "Navegador"),
    APPS("apps", "Aplicativos"),
    GAMES("games", "Jogos"),
    EMULATORS("emulators", "Emuladores"),
    FAVORITES("favorites", "Favoritos"),
    COMBAT("combat", "Modo Combate"),
    SETTINGS("settings", "Configurações")
}

enum class FloatingWindowKind(val title: String) {
    MINI_JARVIS("JARVIS HUD"),
    MINI_TELEMETRY("TELEMETRIA"),
    QUICK_CONTROLS("CONTROLES"),
    VIRTUAL_PAD("GAMEPAD"),
    MINI_NOTES("NOTAS XR")
}

data class FloatingWindowState(
    val id: String,
    val kind: FloatingWindowKind,
    val offsetX: Float,
    val offsetY: Float,
    val widthDp: Float,
    val heightDp: Float,
    val minimized: Boolean = false,
    val maximized: Boolean = false,
    val zOrder: Int = 0
)

enum class AppCategory(val label: String) {
    ALL("Todos"),
    GAMES("Jogos"),
    EMULATORS("Emuladores"),
    MEDIA("Mídia"),
    TOOLS("Utilitários")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val isEmulator: Boolean = false
)

data class BrowserTab(
    val id: String,
    val url: String,
    val title: String
)

data class BrowserBookmark(
    val url: String,
    val title: String
)

data class BrowserHistoryEntry(
    val url: String,
    val title: String,
    val timestampMs: Long
)

data class JarvisMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val source: String, // "LOCAL", "GEMINI", "ERRO"
    val timestampMs: Long
)

data class ConnectedController(
    val id: Int,
    val name: String,
    val type: String, // "Gamepad", "Teclado", "Mouse"
    val isExternal: Boolean
)

data class ZipUpdateValidation(
    val fileName: String,
    val isValid: Boolean,
    val versionName: String? = null,
    val versionCode: Int? = null,
    val releaseNotes: String? = null,
    val entryCount: Int = 0,
    val totalUncompressedBytes: Long = 0L,
    val flaggedEntries: List<String> = emptyList(),
    val message: String = "",
    val containsApk: Boolean = false
)

data class DeviceTelemetry(
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val hasHardwareGyro: Boolean = false,
    val hasLightSensor: Boolean = false,
    val hasFlashlight: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val hasBackCamera: Boolean = false,
    val ambientLux: Float? = null,
    val estimatedBrightness: Float = 0.5f,
    val deviceModel: String = ""
)

enum class CameraPriorityMode(val label: String) {
    SHARED_OPTICAL("Fluxo compartilhado (Baixo uso RAM)"),
    PASSTHROUGH_ONLY("Somente Passthrough"),
    HAND_TRACKING("Prioridade Hand Tracking"),
    FAKE_GYRO("Prioridade Fake Gyro"),
    WALL_SENSOR("Prioridade Sensor de Parede")
}

enum class HandGestureType(val label: String) {
    NONE("Nenhuma mão"),
    TRACKING("Rastreando"),
    PINCH_CLICK("Pinça (Clique)"),
    PINCH_DRAG("Pinça sustentada (Arrastar)"),
    OPEN_PALM("Mão aberta (Controles ON)"),
    CLOSED_FIST("Punho fechado (Controles OFF)"),
    TWO_FINGERS("Dois dedos (Ação secundária)"),
    EDGE_RESIZE("Pinça na borda (Redimensionar)")
}

data class HandLandmark(val x: Float, val y: Float)

data class VisionFrameState(
    val isCameraActive: Boolean = false,
    val isFrontCamera: Boolean = false,
    val fps: Int = 0,
    val luminance: Float = 0.5f, // 0..1
    val isDarkEnvironment: Boolean = false,
    val fakeGyroYaw: Float = 0f,
    val fakeGyroPitch: Float = 0f,
    val fakeGyroConfidence: Float = 0f,
    val handDetected: Boolean = false,
    val handSide: String = "—",
    val handConfidence: Float = 0f,
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val gesture: HandGestureType = HandGestureType.NONE,
    val landmarks: List<HandLandmark> = emptyList(),
    val obstacleZones: List<Float> = List(9) { 0f }, // 3x3 normalized alert
    val obstacleMaxRisk: Float = 0f,
    val obstacleConfidence: Float = 0f,
    val controlsVisibleByGesture: Boolean = true,
    val statusMessage: String = "Câmera em espera"
)
