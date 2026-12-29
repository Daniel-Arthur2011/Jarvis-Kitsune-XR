package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.core.KitsuneVisionAnalyzer
import com.example.data.DeviceTelemetry
import com.example.data.KitsuneDestination
import com.example.data.KitsuneSettings
import com.example.data.VisionFrameState
import com.example.ui.components.HandOverlayCanvas
import com.example.ui.components.KitsuneDrawableImage
import com.example.ui.components.SharedCameraPreview
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanelElevated
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

/**
 * Horizontal split-screen VR Box mode (duplicated viewport — explicitly not true stereoscopic 3D).
 * Implements the special ~1 second press-and-release gesture to enter/exit true fullscreen immersive mode.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VrBoxScreen(
    settings: KitsuneSettings,
    telemetry: DeviceTelemetry,
    visionState: VisionFrameState,
    analyzer: KitsuneVisionAnalyzer,
    hasCameraPermission: Boolean,
    onUpdateSettings: ((KitsuneSettings) -> KitsuneSettings) -> Unit,
    onRecalibrateGyro: () -> Unit,
    onNavigate: (KitsuneDestination) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var isImmersive by remember { mutableStateOf(false) }
    var showAdjustPanel by remember { mutableStateOf(false) }
    var usePassthroughBg by remember { mutableStateOf(false) }
    var pressDownAtMs by remember { mutableLongStateOf(0L) }

    // Lock to landscape inside VR Box mode & restore on exit
    DisposableEffect(activity) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = prevOrientation
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Apply immersive fullscreen toggle cleanly
    DisposableEffect(isImmersive, activity) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isImmersive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            // Special 1-second press-and-release gesture toggling immersive fullscreen
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pressDownAtMs = System.currentTimeMillis()
                        false
                    }
                    MotionEvent.ACTION_UP -> {
                        val heldMs = System.currentTimeMillis() - pressDownAtMs
                        pressDownAtMs = 0L
                        if (heldMs in 750L..3500L) {
                            isImmersive = !isImmersive
                            onNotify(
                                if (isImmersive) "Modo imersivo ativado (segure 1s para sair)."
                                else "Modo imersivo encerrado."
                            )
                            true
                        } else {
                            false
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        pressDownAtMs = 0L
                        false
                    }
                    else -> false
                }
            }
    ) {
        // Optional single shared CameraX analyzer behind split eyes (only active if passthrough toggled or fake gyro enabled)
        if (hasCameraPermission && (usePassthroughBg || settings.fakeGyroEnabled || settings.handTrackingEnabled)) {
            SharedCameraPreview(
                analyzer = analyzer,
                useFrontCamera = settings.cameraUseFront,
                brightness = settings.cameraBrightness,
                contrast = settings.cameraContrast,
                hasCameraPermission = hasCameraPermission,
                showPreview = usePassthroughBg,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Split Left & Right VR Box Eye Panels
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT EYE
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                VrEyeViewport(
                    eyeLabel = "ESQ",
                    settings = settings,
                    telemetry = telemetry,
                    visionState = visionState,
                    usePassthroughBg = usePassthroughBg,
                    isImmersive = isImmersive,
                    onNavigate = onNavigate,
                    modifier = Modifier.offset(x = -(settings.vrIpdDp / 2f).dp)
                )
            }

            // Center Divider
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(NeonRed.copy(alpha = if (isImmersive) 0.25f else 0.65f))
            )

            // RIGHT EYE (Duplicated view — honest non-stereoscopic rendering)
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                VrEyeViewport(
                    eyeLabel = "DIR",
                    settings = settings,
                    telemetry = telemetry,
                    visionState = visionState,
                    usePassthroughBg = usePassthroughBg,
                    isImmersive = isImmersive,
                    onNavigate = onNavigate,
                    modifier = Modifier.offset(x = (settings.vrIpdDp / 2f).dp)
                )
            }
        }

        // Hand Mesh Overlay rendered ABOVE virtual VR UI
        if (settings.handTrackingEnabled && visionState.handDetected) {
            HandOverlayCanvas(
                visionState = visionState,
                opacity = settings.handOpacity,
                glowIntensity = settings.neonGlowIntensity
            )
        }

        // Non-immersive chrome & quick controls
        AnimatedVisibility(
            visible = !isImmersive,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface.copy(alpha = 0.86f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("vr_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
                        }
                        Column {
                            Text("VR BOX • TELA DIVIDIDA", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Text(
                                text = "Duplicação VR Box (sem estéreo real) • Segure 1s p/ tela cheia",
                                style = MaterialTheme.typography.labelSmall,
                                color = TechOrange
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { usePassthroughBg = !usePassthroughBg },
                            color = if (usePassthroughBg) ElectricBlue.copy(alpha = 0.25f) else ObsidianSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = if (usePassthroughBg) "CAM ON" else "CAM OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        IconButton(onClick = onRecalibrateGyro) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Calibrar Fake Gyro", tint = ElectricBlue)
                        }
                        IconButton(onClick = { showAdjustPanel = !showAdjustPanel }) {
                            Icon(Icons.Default.Tune, contentDescription = "Ajustes VR", tint = NeonRed)
                        }
                        IconButton(onClick = { isImmersive = true }, modifier = Modifier.testTag("vr_immersive_button")) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Tela cheia imersiva", tint = TextPrimary)
                        }
                    }
                }
            }
        }

        // Minimal exit pill in immersive mode
        AnimatedVisibility(
            visible = isImmersive,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            IconButton(
                onClick = { isImmersive = false },
                modifier = Modifier.background(ObsidianSurface.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                Icon(Icons.Default.FullscreenExit, contentDescription = "Sair do imersivo", tint = TextPrimary.copy(alpha = 0.8f))
            }
        }

        // VR Adjustments Panel
        AnimatedVisibility(
            visible = showAdjustPanel && !isImmersive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        ) {
            Surface(
                color = GlassPanelElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(14.dp).width(480.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AJUSTES VR BOX", style = MaterialTheme.typography.labelLarge, color = TechOrange)
                        Text("Fake Gyro: ${"%.1f".format(visionState.fakeGyroYaw)}° / ${"%.1f".format(visionState.fakeGyroPitch)}°", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        CompactVrSlider("Distância IPD", settings.vrIpdDp, 0f..40f, Modifier.weight(1f)) { v ->
                            onUpdateSettings { it.copy(vrIpdDp = v) }
                        }
                        CompactVrSlider("Escala", settings.vrScale, 0.72f..1.05f, Modifier.weight(1f)) { v ->
                            onUpdateSettings { it.copy(vrScale = v) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        CompactVrSlider("Curvatura", settings.vrCurvature, 0f..0.45f, Modifier.weight(1f)) { v ->
                            onUpdateSettings { it.copy(vrCurvature = v) }
                        }
                        CompactVrSlider("Posição Y", settings.vrOffsetY, -40f..40f, Modifier.weight(1f)) { v ->
                            onUpdateSettings { it.copy(vrOffsetY = v) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VrEyeViewport(
    eyeLabel: String,
    settings: KitsuneSettings,
    telemetry: DeviceTelemetry,
    visionState: VisionFrameState,
    usePassthroughBg: Boolean,
    isImmersive: Boolean,
    onNavigate: (KitsuneDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerDp = (10f + settings.vrCurvature * 90f).dp
    val parallaxX = if (settings.fakeGyroEnabled) (visionState.fakeGyroYaw * 1.4f).roundToInt() else 0
    val parallaxY = if (settings.fakeGyroEnabled) (visionState.fakeGyroPitch * 1.4f).roundToInt() else 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = if (isImmersive) 6.dp else 44.dp, horizontal = 4.dp)
            .scale(settings.vrScale)
            .clip(RoundedCornerShape(cornerDp))
            .border(
                BorderStroke(
                    width = (1f + settings.vrCurvature * 2.5f).dp,
                    color = NeonRed.copy(alpha = 0.55f)
                ),
                RoundedCornerShape(cornerDp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!usePassthroughBg) {
            KitsuneDrawableImage(
                resId = R.drawable.img_vr_horizon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(modifier = Modifier.fillMaxSize().background(VoidBlack.copy(alpha = 0.36f)))
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(parallaxX, parallaxY + settings.vrOffsetY.roundToInt()) }
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "KITSUNE XR • $eyeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlue
            )
            Text(
                text = "AMBIENTE ESPACIAL",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "RAM ${telemetry.ramUsedMb}/${telemetry.ramTotalMb}MB • BAT ${telemetry.batteryPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VrQuickButton("JARVIS", ElectricBlue) { onNavigate(KitsuneDestination.JARVIS) }
                VrQuickButton("COMBATE", NeonRed) { onNavigate(KitsuneDestination.COMBAT) }
                VrQuickButton("WEB", TechOrange) { onNavigate(KitsuneDestination.BROWSER) }
            }
            if (!isImmersive) {
                Text(
                    text = if (telemetry.hasHardwareGyro) "Gyro físico ativo" else "Fake Gyro opt. (sujeito a deriva)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun VrQuickButton(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.25f)),
        border = BorderStroke(1.dp, color.copy(alpha = 0.8f)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.height(36.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}

@Composable
private fun CompactVrSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit
) {
    Column(modifier = modifier) {
        Text("$label: ${"%.2f".format(value)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NeonRed, activeTrackColor = NeonRed)
        )
    }
}
