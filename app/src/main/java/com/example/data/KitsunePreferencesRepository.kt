package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.kitsuneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kitsune_xr_prefs"
)

class KitsunePreferencesRepository(private val context: Context) {

    private object Keys {
        val VISUAL_QUALITY = stringPreferencesKey("visual_quality")
        val ECO_MODE = booleanPreferencesKey("eco_mode")
        val HAND_TRACKING = booleanPreferencesKey("hand_tracking")
        val HAND_SENSITIVITY = floatPreferencesKey("hand_sensitivity")
        val HAND_SMOOTHING = floatPreferencesKey("hand_smoothing")
        val HAND_OPACITY = floatPreferencesKey("hand_opacity")
        val NEON_GLOW = floatPreferencesKey("neon_glow")
        val MOTION_SENSITIVITY = floatPreferencesKey("motion_sensitivity")
        val MOTION_SMOOTHING = floatPreferencesKey("motion_smoothing")
        val FAKE_GYRO = booleanPreferencesKey("fake_gyro")
        val VR_IPD_DP = floatPreferencesKey("vr_ipd_dp")
        val VR_SCALE = floatPreferencesKey("vr_scale")
        val VR_CURVATURE = floatPreferencesKey("vr_curvature")
        val VR_OFFSET_Y = floatPreferencesKey("vr_offset_y")
        val CAMERA_FRONT = booleanPreferencesKey("camera_front")
        val CAMERA_BRIGHTNESS = floatPreferencesKey("camera_brightness")
        val CAMERA_CONTRAST = floatPreferencesKey("camera_contrast")
        val AUTO_FLASH = booleanPreferencesKey("auto_flash")
        val WALL_SENSOR = booleanPreferencesKey("wall_sensor")
        val JARVIS_GEMINI = booleanPreferencesKey("jarvis_gemini")
        val JARVIS_TTS = booleanPreferencesKey("jarvis_tts")
        val LANGUAGE = stringPreferencesKey("language")
        val LAUNCH_VR = booleanPreferencesKey("launch_vr")
        val FAVORITE_PACKAGES = stringSetPreferencesKey("favorite_packages")
        val FAVORITE_MODULES = stringSetPreferencesKey("favorite_modules")
        val BUTTON_MAPPINGS_JSON = stringPreferencesKey("button_mappings_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val HISTORY_JSON = stringPreferencesKey("history_json")
        val JARVIS_HISTORY_JSON = stringPreferencesKey("jarvis_history_json")
    }

    val settingsFlow: Flow<KitsuneSettings> = context.kitsuneDataStore.data.map { prefs ->
        val quality = runCatching {
            VisualQuality.valueOf(prefs[Keys.VISUAL_QUALITY] ?: VisualQuality.ECO.name)
        }.getOrDefault(VisualQuality.ECO)

        val mappings = decodeStringMap(prefs[Keys.BUTTON_MAPPINGS_JSON])
            .ifEmpty { KitsuneSettings().buttonMappings }

        KitsuneSettings(
            visualQuality = quality,
            ecoModeEnabled = prefs[Keys.ECO_MODE] ?: true,
            handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: true,
            handSensitivity = prefs[Keys.HAND_SENSITIVITY] ?: 0.65f,
            handSmoothing = prefs[Keys.HAND_SMOOTHING] ?: 0.65f,
            handOpacity = prefs[Keys.HAND_OPACITY] ?: 0.58f,
            neonGlowIntensity = prefs[Keys.NEON_GLOW] ?: 0.72f,
            motionSensitivity = prefs[Keys.MOTION_SENSITIVITY] ?: 0.55f,
            motionSmoothing = prefs[Keys.MOTION_SMOOTHING] ?: 0.7f,
            fakeGyroEnabled = prefs[Keys.FAKE_GYRO] ?: true,
            vrIpdDp = prefs[Keys.VR_IPD_DP] ?: 16f,
            vrScale = prefs[Keys.VR_SCALE] ?: 0.92f,
            vrCurvature = prefs[Keys.VR_CURVATURE] ?: 0.18f,
            vrOffsetY = prefs[Keys.VR_OFFSET_Y] ?: 0f,
            cameraUseFront = prefs[Keys.CAMERA_FRONT] ?: false,
            cameraBrightness = prefs[Keys.CAMERA_BRIGHTNESS] ?: 0f,
            cameraContrast = prefs[Keys.CAMERA_CONTRAST] ?: 1f,
            autoFlashOnDarkness = prefs[Keys.AUTO_FLASH] ?: false,
            wallSensorEnabled = prefs[Keys.WALL_SENSOR] ?: false,
            jarvisGeminiEnabled = prefs[Keys.JARVIS_GEMINI] ?: true,
            jarvisTtsEnabled = prefs[Keys.JARVIS_TTS] ?: true,
            languageCode = prefs[Keys.LANGUAGE] ?: "pt-BR",
            launchIntoVrMode = prefs[Keys.LAUNCH_VR] ?: false,
            favoritePackages = prefs[Keys.FAVORITE_PACKAGES] ?: emptySet(),
            favoriteModules = prefs[Keys.FAVORITE_MODULES]
                ?: setOf("VR_BOX", "JARVIS", "COMBAT", "BROWSER"),
            buttonMappings = mappings
        )
    }

    val bookmarksFlow: Flow<List<BrowserBookmark>> = context.kitsuneDataStore.data.map { prefs ->
        decodeBookmarks(prefs[Keys.BOOKMARKS_JSON]).ifEmpty {
            listOf(
                BrowserBookmark("https://www.google.com", "Google"),
                BrowserBookmark("https://www.youtube.com", "YouTube"),
                BrowserBookmark("https://pt.wikipedia.org", "Wikipédia")
            )
        }
    }

    val historyFlow: Flow<List<BrowserHistoryEntry>> = context.kitsuneDataStore.data.map { prefs ->
        decodeHistory(prefs[Keys.HISTORY_JSON])
    }

    val jarvisHistoryFlow: Flow<List<JarvisMessage>> = context.kitsuneDataStore.data.map { prefs ->
        decodeJarvisMessages(prefs[Keys.JARVIS_HISTORY_JSON])
    }

    suspend fun updateSettings(transform: (KitsuneSettings) -> KitsuneSettings) {
        context.kitsuneDataStore.edit { prefs ->
            val currentQuality = runCatching {
                VisualQuality.valueOf(prefs[Keys.VISUAL_QUALITY] ?: VisualQuality.ECO.name)
            }.getOrDefault(VisualQuality.ECO)
            val current = KitsuneSettings(
                visualQuality = currentQuality,
                ecoModeEnabled = prefs[Keys.ECO_MODE] ?: true,
                handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: true,
                handSensitivity = prefs[Keys.HAND_SENSITIVITY] ?: 0.65f,
                handSmoothing = prefs[Keys.HAND_SMOOTHING] ?: 0.65f,
                handOpacity = prefs[Keys.HAND_OPACITY] ?: 0.58f,
                neonGlowIntensity = prefs[Keys.NEON_GLOW] ?: 0.72f,
                motionSensitivity = prefs[Keys.MOTION_SENSITIVITY] ?: 0.55f,
                motionSmoothing = prefs[Keys.MOTION_SMOOTHING] ?: 0.7f,
                fakeGyroEnabled = prefs[Keys.FAKE_GYRO] ?: true,
                vrIpdDp = prefs[Keys.VR_IPD_DP] ?: 16f,
                vrScale = prefs[Keys.VR_SCALE] ?: 0.92f,
                vrCurvature = prefs[Keys.VR_CURVATURE] ?: 0.18f,
                vrOffsetY = prefs[Keys.VR_OFFSET_Y] ?: 0f,
                cameraUseFront = prefs[Keys.CAMERA_FRONT] ?: false,
                cameraBrightness = prefs[Keys.CAMERA_BRIGHTNESS] ?: 0f,
                cameraContrast = prefs[Keys.CAMERA_CONTRAST] ?: 1f,
                autoFlashOnDarkness = prefs[Keys.AUTO_FLASH] ?: false,
                wallSensorEnabled = prefs[Keys.WALL_SENSOR] ?: false,
                jarvisGeminiEnabled = prefs[Keys.JARVIS_GEMINI] ?: true,
                jarvisTtsEnabled = prefs[Keys.JARVIS_TTS] ?: true,
                languageCode = prefs[Keys.LANGUAGE] ?: "pt-BR",
                launchIntoVrMode = prefs[Keys.LAUNCH_VR] ?: false,
                favoritePackages = prefs[Keys.FAVORITE_PACKAGES] ?: emptySet(),
                favoriteModules = prefs[Keys.FAVORITE_MODULES]
                    ?: setOf("VR_BOX", "JARVIS", "COMBAT", "BROWSER"),
                buttonMappings = decodeStringMap(prefs[Keys.BUTTON_MAPPINGS_JSON])
                    .ifEmpty { KitsuneSettings().buttonMappings }
            )
            val next = transform(current)
            prefs[Keys.VISUAL_QUALITY] = next.visualQuality.name
            prefs[Keys.ECO_MODE] = next.ecoModeEnabled
            prefs[Keys.HAND_TRACKING] = next.handTrackingEnabled
            prefs[Keys.HAND_SENSITIVITY] = next.handSensitivity
            prefs[Keys.HAND_SMOOTHING] = next.handSmoothing
            prefs[Keys.HAND_OPACITY] = next.handOpacity
            prefs[Keys.NEON_GLOW] = next.neonGlowIntensity
            prefs[Keys.MOTION_SENSITIVITY] = next.motionSensitivity
            prefs[Keys.MOTION_SMOOTHING] = next.motionSmoothing
            prefs[Keys.FAKE_GYRO] = next.fakeGyroEnabled
            prefs[Keys.VR_IPD_DP] = next.vrIpdDp
            prefs[Keys.VR_SCALE] = next.vrScale
            prefs[Keys.VR_CURVATURE] = next.vrCurvature
            prefs[Keys.VR_OFFSET_Y] = next.vrOffsetY
            prefs[Keys.CAMERA_FRONT] = next.cameraUseFront
            prefs[Keys.CAMERA_BRIGHTNESS] = next.cameraBrightness
            prefs[Keys.CAMERA_CONTRAST] = next.cameraContrast
            prefs[Keys.AUTO_FLASH] = next.autoFlashOnDarkness
            prefs[Keys.WALL_SENSOR] = next.wallSensorEnabled
            prefs[Keys.JARVIS_GEMINI] = next.jarvisGeminiEnabled
            prefs[Keys.JARVIS_TTS] = next.jarvisTtsEnabled
            prefs[Keys.LANGUAGE] = next.languageCode
            prefs[Keys.LAUNCH_VR] = next.launchIntoVrMode
            prefs[Keys.FAVORITE_PACKAGES] = next.favoritePackages
            prefs[Keys.FAVORITE_MODULES] = next.favoriteModules
            prefs[Keys.BUTTON_MAPPINGS_JSON] = encodeStringMap(next.buttonMappings)
        }
    }

    suspend fun saveBookmarks(bookmarks: List<BrowserBookmark>) {
        context.kitsuneDataStore.edit { prefs ->
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(bookmarks.take(40))
        }
    }

    suspend fun saveHistory(entries: List<BrowserHistoryEntry>) {
        context.kitsuneDataStore.edit { prefs ->
            prefs[Keys.HISTORY_JSON] = encodeHistory(entries.take(50))
        }
    }

    suspend fun saveJarvisHistory(messages: List<JarvisMessage>) {
        context.kitsuneDataStore.edit { prefs ->
            prefs[Keys.JARVIS_HISTORY_JSON] = encodeJarvisMessages(messages.takeLast(40))
        }
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = obj.optString(key)
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeBookmarks(items: List<BrowserBookmark>): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("url", it.url).put("title", it.title))
        }
        return arr.toString()
    }

    private fun decodeBookmarks(raw: String?): List<BrowserBookmark> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                BrowserBookmark(obj.getString("url"), obj.optString("title", obj.getString("url")))
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHistory(items: List<BrowserHistoryEntry>): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("url", it.url)
                    .put("title", it.title)
                    .put("ts", it.timestampMs)
            )
        }
        return arr.toString()
    }

    private fun decodeHistory(raw: String?): List<BrowserHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                BrowserHistoryEntry(
                    obj.getString("url"),
                    obj.optString("title", obj.getString("url")),
                    obj.optLong("ts", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeJarvisMessages(items: List<JarvisMessage>): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("isUser", it.isUser)
                    .put("text", it.text)
                    .put("source", it.source)
                    .put("ts", it.timestampMs)
            )
        }
        return arr.toString()
    }

    private fun decodeJarvisMessages(raw: String?): List<JarvisMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                JarvisMessage(
                    id = obj.getString("id"),
                    isUser = obj.getBoolean("isUser"),
                    text = obj.getString("text"),
                    source = obj.optString("source", "LOCAL"),
                    timestampMs = obj.optLong("ts", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
