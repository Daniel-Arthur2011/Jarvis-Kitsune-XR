package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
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
import com.example.data.KitsuneSettings
import com.example.data.VisionFrameState
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.HandOverlayCanvas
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
fun HandTrackingScreen(
    settings: KitsuneSettings,
    visionState: VisionFrameState,
    analyzer: KitsuneVisionAnalyzer,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onUpdateSettings: ((KitsuneSettings) -> KitsuneSettings) -> Unit,
    onSwitchCamera: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = "Hand Tracking",
            subtitle = "Malha 21 pontos • Quest-inspired vermelho neon",
            onBack = onBack,
            accentColor = TechOrange,
            trailing = {
                IconButton(onClick = onSwitchCamera) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = stringResource(R.string.cd_switch_camera), tint = ElectricBlue)
                }
            }
        )

        // Live CameraX + Virtual Cards UNDER Hand Mesh Overlay (hands ALWAYS above UI!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.2.dp, NeonRed.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            SharedCameraPreview(
                analyzer = analyzer,
                useFrontCamera = settings.cameraUseFront,
                brightness = settings.cameraBrightness,
                contrast = settings.cameraContrast,
                hasCameraPermission = hasCameraPermission,
                modifier = Modifier.fillMaxSize()
            )

            // Virtual HUD Layer (strictly BELOW HandOverlayCanvas)
            if (visionState.controlsVisibleByGesture) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = ObsidianSurface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("GESTO ATIVO", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            Text(visionState.gesture.label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    Surface(
                        color = ObsidianSurface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TechOrange.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("MÃO / FPS", style = MaterialTheme.typography.labelSmall, color = TechOrange)
                            Text("${visionState.handSide} • ${visionState.fps}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }

            // Hand Overlay strictly rendered ON TOP of virtual UI panels
            if (settings.handTrackingEnabled) {
                HandOverlayCanvas(
                    visionState = visionState,
                    opacity = settings.handOpacity,
                    glowIntensity = settings.neonGlowIntensity,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (!hasCameraPermission) {
                Button(
                    onClick = onRequestCameraPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                    modifier = Modifier.align(Alignment.Center).testTag("hand_permission_button")
                ) {
                    Text("Autorizar Câmera")
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DisclaimerBanner(
                text = "Motor óptico leve em CameraX (otimizado para Moto G04 / 4 GB RAM). O modelo MediaPipe Hand Landmarker (.task) não está embutido neste build. A detecção de mãos nunca abre o menu inicial automaticamente."
            )

            NeonPanel(borderColor = NeonRed.copy(alpha = 0.55f)) {
                NeonSwitchRow(
                    title = "Ativar Hand Tracking",
                    subtitle = "Cursor branco no dedo indicador e malha vermelha",
                    checked = settings.handTrackingEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(handTrackingEnabled = on) } }
                )
                NeonSliderRow(
                    label = "Sensibilidade",
                    value = settings.handSensitivity,
                    valueLabel = "${(settings.handSensitivity * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(handSensitivity = v) } },
                    accent = TechOrange
                )
                NeonSliderRow(
                    label = "Suavização",
                    value = settings.handSmoothing,
                    valueLabel = "${(settings.handSmoothing * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(handSmoothing = v) } },
                    accent = ElectricBlue
                )
                NeonSliderRow(
                    label = "Transparência das mãos",
                    value = settings.handOpacity,
                    valueLabel = "${(settings.handOpacity * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(handOpacity = v) } },
                    range = 0.2f..0.95f,
                    accent = NeonRed
                )
                NeonSliderRow(
                    label = "Intensidade do brilho neon",
                    value = settings.neonGlowIntensity,
                    valueLabel = "${(settings.neonGlowIntensity * 100).toInt()}%",
                    onValueChange = { v -> onUpdateSettings { it.copy(neonGlowIntensity = v) } },
                    accent = NeonRed
                )
            }

            NeonPanel(borderColor = ElectricBlue.copy(alpha = 0.45f)) {
                Text("MAPA DE GESTOS SUPORTADOS", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                Spacer(Modifier.height(6.dp))
                Text("• Pinça (polegar + indicador): clicar", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("• Pinça sustentada: arrastar janela", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("• Mão aberta: mostrar controles", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("• Punho fechado: ocultar controles", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("• Dois dedos: ação secundária", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("• Pinça na borda: redimensionar janela", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
