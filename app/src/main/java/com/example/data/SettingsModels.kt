package com.example.data

enum class VisualQuality(val label: String, val targetFps: Int) {
    ECO("Econômico (Moto G04)", 10),
    BALANCED("Equilibrado", 15),
    HIGH("Alta fluidez", 24)
}

data class KitsuneSettings(
    val visualQuality: VisualQuality = VisualQuality.ECO,
    val ecoModeEnabled: Boolean = true,
    val handTrackingEnabled: Boolean = true,
    val handSensitivity: Float = 0.65f,
    val handSmoothing: Float = 0.65f,
    val handOpacity: Float = 0.58f,
    val neonGlowIntensity: Float = 0.72f,
    val motionSensitivity: Float = 0.55f,
    val motionSmoothing: Float = 0.7f,
    val fakeGyroEnabled: Boolean = true,
    val vrIpdDp: Float = 16f,
    val vrScale: Float = 0.92f,
    val vrCurvature: Float = 0.18f,
    val vrOffsetY: Float = 0f,
    val cameraUseFront: Boolean = false,
    val cameraBrightness: Float = 0f, // -0.5..0.5
    val cameraContrast: Float = 1f,   // 0.6..1.8
    val autoFlashOnDarkness: Boolean = false,
    val wallSensorEnabled: Boolean = false,
    val jarvisGeminiEnabled: Boolean = true,
    val jarvisTtsEnabled: Boolean = true,
    val languageCode: String = "pt-BR",
    val launchIntoVrMode: Boolean = false,
    val favoritePackages: Set<String> = emptySet(),
    val favoriteModules: Set<String> = setOf("VR_BOX", "JARVIS", "COMBAT", "BROWSER"),
    val buttonMappings: Map<String, String> = mapOf(
        "CONFIRM" to "KEYCODE_BUTTON_A",
        "BACK" to "KEYCODE_BUTTON_B",
        "MENU" to "KEYCODE_BUTTON_START",
        "COMBAT" to "KEYCODE_BUTTON_Y",
        "JARVIS" to "KEYCODE_BUTTON_X"
    )
)
