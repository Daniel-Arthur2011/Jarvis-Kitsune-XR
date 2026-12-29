package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.input.InputManager
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.InputDevice
import com.example.data.AppCategory
import com.example.data.ConnectedController
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "DeviceHardwareManager"

class DeviceHardwareManager(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _ambientLux = MutableStateFlow<Float?>(null)
    val ambientLux: StateFlow<Float?> = _ambientLux.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _controllers = MutableStateFlow<List<ConnectedController>>(emptyList())
    val controllers: StateFlow<List<ConnectedController>> = _controllers.asStateFlow()

    private var lightListenerRegistered = false
    private var inputListenerRegistered = false
    private var flashCameraId: String? = null
    private var hasFrontCamera: Boolean = false
    private var hasBackCamera: Boolean = false

    val knownEmulators = mapOf(
        "org.ppsspp.ppsspp" to "PPSSPP (PSP)",
        "org.ppsspp.ppssppgold" to "PPSSPP Gold (PSP)",
        "com.retroarch" to "RetroArch",
        "com.retroarch.aarch64" to "RetroArch 64",
        "org.dolphinemu.dolphinemu" to "Dolphin (GC/Wii)",
        "com.epsxe.ePSXe" to "ePSXe (PS1)",
        "com.explusalpha.Snes9xPlus" to "Snes9x EX+",
        "com.explusalpha.GbaEmu" to "My Boy / GBA.emu",
        "com.explusalpha.NesEmu" to "NES.emu",
        "com.dsemu.drastic" to "DraStic (NDS)",
        "xyz.aethersx2.android" to "AetherSX2 (PS2)",
        "org.duckstation.android" to "DuckStation (PS1)"
    )

    private val lightListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            event?.values?.firstOrNull()?.let { _ambientLux.value = it }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshControllers()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshControllers()
        override fun onInputDeviceChanged(deviceId: Int) = refreshControllers()
    }

    init {
        inspectCameras()
        refreshControllers()
    }

    private fun inspectCameras() {
        try {
            val manager = cameraManager ?: return
            for (id in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    hasBackCamera = true
                    if (hasFlash && flashCameraId == null) {
                        flashCameraId = id
                    }
                } else if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    hasFrontCamera = true
                } else if (hasFlash && flashCameraId == null) {
                    flashCameraId = id
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect camera characteristics", e)
        }
    }

    fun startListeners() {
        if (!lightListenerRegistered && lightSensor != null) {
            lightListenerRegistered = sensorManager?.registerListener(
                lightListener,
                lightSensor,
                SensorManager.SENSOR_DELAY_NORMAL
            ) ?: false
        }
        if (!inputListenerRegistered) {
            inputManager?.registerInputDeviceListener(inputListener, null)
            inputListenerRegistered = true
        }
        refreshControllers()
    }

    fun stopListeners() {
        if (lightListenerRegistered) {
            sensorManager?.unregisterListener(lightListener)
            lightListenerRegistered = false
        }
        if (inputListenerRegistered) {
            inputManager?.unregisterInputDeviceListener(inputListener)
            inputListenerRegistered = false
        }
    }

    fun readTelemetry(cameraEstimatedBrightness: Float = 0.5f): DeviceTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        return DeviceTelemetry(
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            hasHardwareGyro = gyroSensor != null,
            hasLightSensor = lightSensor != null,
            hasFlashlight = flashCameraId != null,
            hasFrontCamera = hasFrontCamera,
            hasBackCamera = hasBackCamera,
            ambientLux = _ambientLux.value,
            estimatedBrightness = cameraEstimatedBrightness,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        )
    }

    fun setTorch(enabled: Boolean): Boolean {
        val id = flashCameraId ?: return false
        return try {
            cameraManager?.setTorchMode(id, enabled)
            _torchEnabled.value = enabled
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to toggle flashlight torch", e)
            false
        }
    }

    fun refreshControllers() {
        val detected = mutableListOf<ConnectedController>()
        for (deviceId in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(deviceId) ?: continue
            val src = dev.sources
            val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            val isMouse = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isKeyboard = (src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC

            val type = when {
                isGamepad -> "Gamepad"
                isMouse -> "Mouse"
                isKeyboard -> "Teclado"
                else -> continue
            }

            // Skip virtual/internal android keys unless gamepad/mouse
            val isExternal = dev.isExternal || isGamepad || isMouse
            if (!isExternal && type == "Teclado") continue

            detected.add(
                ConnectedController(
                    id = deviceId,
                    name = dev.name ?: type,
                    type = type,
                    isExternal = isExternal
                )
            )
        }
        _controllers.value = detected
    }

    fun loadInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PackageManager.ResolveInfoFlags.of(0L)
        } else {
            @Suppress("DEPRECATION")
            null
        }
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && flags != null) {
                pm.queryIntentActivities(intent, flags)
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "queryIntentActivities failed", e)
            emptyList()
        }

        val myPkg = context.packageName
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == myPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val isEmu = knownEmulators.containsKey(pkg) ||
                    label.contains("emu", ignoreCase = true) ||
                    label.contains("ppsspp", ignoreCase = true) ||
                    label.contains("retroarch", ignoreCase = true)
                val appInfo = info.activityInfo?.applicationInfo
                val category = classifyApp(pkg, label, appInfo, isEmu)
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = category,
                    isEmulator = isEmu
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun loadAppIcon(packageName: String): Drawable? {
        return runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed launching $packageName", e)
            false
        }
    }

    private fun classifyApp(
        pkg: String,
        label: String,
        appInfo: ApplicationInfo?,
        isEmulator: Boolean
    ): AppCategory {
        if (isEmulator) return AppCategory.EMULATORS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
            }
        }
        val lower = "$pkg $label".lowercase()
        return when {
            lower.contains("game") || lower.contains("minecraft") || lower.contains("roblox") ||
                lower.contains("freefire") || lower.contains("cod") || lower.contains("pubg") ->
                AppCategory.GAMES
            lower.contains("youtube") || lower.contains("spotify") || lower.contains("music") ||
                lower.contains("netflix") || lower.contains("twitch") || lower.contains("vlc") ||
                lower.contains("video") || lower.contains("gallery") || lower.contains("camera") ->
                AppCategory.MEDIA
            else -> AppCategory.TOOLS
        }
    }

    fun vibrateLight() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(22L)
            }
        }
    }
}
