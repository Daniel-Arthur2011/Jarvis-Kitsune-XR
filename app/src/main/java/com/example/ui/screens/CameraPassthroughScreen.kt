package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.KitsuneVisionAnalyzer
import com.example.data.CameraPriorityMode
import com.example.data.DeviceTelemetry
import com.example.data.KitsuneSettings
import com.example.data.VisionFrameState
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KitsuneTopBar
import com.example.ui.components.NeonPanel
import com.example.ui.components.NeonSliderRow
import com.example.ui.components.NeonSwitchRow
import com.example.ui.components.SharedCameraPreview
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun CameraPassthroughScreen(
    settings: KitsuneSettings,
    telemetry: DeviceTelemetry,
    visionState: VisionFrameState,
    cameraPriority: CameraPriorityMode,
    torchEnabled: Boolean,
    analyzer: KitsuneVisionAnalyzer,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onUpdateSettings: ((KitsuneSettings) -> KitsuneSettings) -> Unit,
    onSetPriority: (CameraPriorityMode) -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleTorch: () -> Unit,
    onRecalibrateGyro: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = "Passthrough & Fake Gyro",
            subtitle = visionState.statusMessage,
            onBack = onBack,
            accentColor = ElectricBlue,
            trailing = {
                IconButton(onClick = onToggleTorch, modifier = Modifier.testTag("camera_torch_button")) {
                    Icon(
                        if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = stringResource(R.string.cd_flashlight),
                        tint = if (torchEnabled) TechOrange else TextPrimary
                    )
                }
                IconButton(onClick = onSwitchCamera, modifier = Modifier.testTag("camera_switch_button")) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = stringResource(R.string.cd_switch_camera), tint = ElectricBlue)
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.2.dp, ElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            SharedCameraPreview(
                analyzer = analyzer,
                useFrontCamera = settings.cameraUseFront,
                brightness = settings.cameraBrightness,
                contrast = settings.cameraContrast,
                hasCameraPermission = hasCameraPermission,
                modifier = Modifier.fillMaxSize()
            )
            if (hasCameraPermission) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = "Yaw ${"%.1f".format(visionState.fakeGyroYaw)}° • Pitch ${"%.1f".format(visionState.fakeGyroPitch)}° • Lum ${(visionState.luminance * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Button(
                    onClick = onRequestCameraPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text("Autorizar Câmera")
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DisclaimerBanner(
                text = stringResource(R.string.disclaimer_fake_gyro)
            )

            NeonPanel(borderColor = ElectricBlue.copy(alpha = 0.5f)) {
                Text("PRIORIDADE DA CÂMERA ÚNICA", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(CameraPriorityMode.entries) { mode ->
                        val selected = mode == cameraPriority
                        Surface(
                            onClick = { onSetPriority(mode) },
                            color = if (selected) ElectricBlue.copy(alpha = 0.25f) else ObsidianSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) ElectricBlue else TextSecondary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            NeonPanel(borderColor = TechOrange.copy(alpha = 0.5f)) {
                NeonSliderRow(
                    label = "Brilho Passthrough",
                    value = settings.cameraBrightness,
                    valueLabel = "${(settings.cameraBrightness * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(cameraBrightness = v) } },
                    range = -0.45f..0.45f,
                    accent = TechOrange
                )
                NeonSliderRow(
                    label = "Contraste Passthrough",
                    value = settings.cameraContrast,
                    valueLabel = "${"%.2f".format(settings.cameraContrast)}x",
                    onValueChange = { v -> onUpdateSettings { it.copy(cameraContrast = v) } },
                    range = 0.6f..1.8f,
                    accent = ElectricBlue
                )
                NeonSwitchRow(
                    title = "Fake Gyroscope (Fluxo Óptico)",
                    subtitle = if (telemetry.hasHardwareGyro) "Giroscópio físico detectado; modo óptico opcional" else "Dispositivo sem giroscópio físico",
                    checked = settings.fakeGyroEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(fakeGyroEnabled = on) } }
                )
                NeonSliderRow(
                    label = "Sensibilidade de movimento",
                    value = settings.motionSensitivity,
                    valueLabel = "${(settings.motionSensitivity * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(motionSensitivity = v) } },
                    accent = NeonRed
                )
                NeonSliderRow(
                    label = "Redução de tremores (suavização)",
                    value = settings.motionSmoothing,
                    valueLabel = "${(settings.motionSmoothing * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(motionSmoothing = v) } },
                    accent = ElectricBlue
                )
                Button(
                    onClick = onRecalibrateGyro,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue.copy(alpha = 0.25f)),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = ElectricBlue)
                    Text("  Recalibrar Eixo Central", color = TextPrimary)
                }
            }

            NeonPanel(borderColor = NeonRed.copy(alpha = 0.45f)) {
                val luxText = telemetry.ambientLux?.let { "${"%.1f".format(it)} lux (sensor físico)" }
                    ?: "Sem sensor lux — estimativa câmera: ${(visionState.luminance * 100).toInt()}%"
                Text("SENSOR DE ESCURIDÃO & LANTERNA", style = MaterialTheme.typography.labelLarge, color = TechOrange)
                Spacer(Modifier.height(4.dp))
                Text(luxText, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                NeonSwitchRow(
                    title = "Ativar lanterna automaticamente no escuro",
                    subtitle = if (telemetry.hasFlashlight) "Flash traseiro disponível" else "Sem hardware de flash detectado",
                    checked = settings.autoFlashOnDarkness,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(autoFlashOnDarkness = on) } }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
