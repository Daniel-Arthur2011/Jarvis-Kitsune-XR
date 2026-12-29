package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.KitsuneVisionAnalyzer
import com.example.data.KitsuneSettings
import com.example.data.VisionFrameState
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KitsuneTopBar
import com.example.ui.components.NeonPanel
import com.example.ui.components.NeonSwitchRow
import com.example.ui.components.SharedCameraPreview
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WarningAmber

@Composable
fun WallSensorScreen(
    settings: KitsuneSettings,
    visionState: VisionFrameState,
    analyzer: KitsuneVisionAnalyzer,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onUpdateSettings: ((KitsuneSettings) -> KitsuneSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = "Sensor de Parede (Exp.)",
            subtitle = "Percepção monocular de bordas/expansão",
            onBack = onBack,
            accentColor = TechOrange
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.2.dp, TechOrange.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
        ) {
            SharedCameraPreview(
                analyzer = analyzer,
                useFrontCamera = false,
                brightness = settings.cameraBrightness,
                contrast = settings.cameraContrast,
                hasCameraPermission = hasCameraPermission,
                modifier = Modifier.fillMaxSize()
            )

            // 3x3 experimental obstacle grid overlay
            if (hasCameraPermission) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cw = size.width / 3f
                    val ch = size.height / 3f
                    for (zy in 0 until 3) {
                        for (zx in 0 until 3) {
                            val risk = visionState.obstacleZones.getOrElse(zy * 3 + zx) { 0f }
                            val color = when {
                                risk > 0.65f -> NeonRed
                                risk > 0.38f -> TechOrange
                                else -> ElectricBlue
                            }
                            drawRect(
                                color = color.copy(alpha = (risk * 0.42f).coerceIn(0.03f, 0.45f)),
                                topLeft = Offset(zx * cw, zy * ch),
                                size = Size(cw, ch)
                            )
                            drawRect(
                                color = color.copy(alpha = 0.4f),
                                topLeft = Offset(zx * cw, zy * ch),
                                size = Size(cw, ch),
                                style = Stroke(width = 1.5f)
                            )
                        }
                    }
                }

                val alertText = when {
                    visionState.obstacleMaxRisk > 0.68f -> "ALERTA EXPERIMENTAL: POSSÍVEL OBSTÁCULO PRÓXIMO"
                    visionState.obstacleMaxRisk > 0.40f -> "Atenção moderada — textura/movimento detectado"
                    else -> "Zona estável (estimativa visual de baixa confiança)"
                }
                val alertColor = when {
                    visionState.obstacleMaxRisk > 0.68f -> NeonRed
                    visionState.obstacleMaxRisk > 0.40f -> WarningAmber
                    else -> ElectricBlue
                }
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
                ) {
                    Text(
                        text = alertText,
                        style = MaterialTheme.typography.labelSmall,
                        color = alertColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
            DisclaimerBanner(text = stringResource(R.string.disclaimer_wall_sensor))

            NeonPanel(borderColor = TechOrange.copy(alpha = 0.55f)) {
                NeonSwitchRow(
                    title = "Manter Sensor de Parede ativo em segundo plano",
                    subtitle = "Desative para economizar CPU/bateria no Moto G04",
                    checked = settings.wallSensorEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(wallSensorEnabled = on) } }
                )
                Text(
                    text = "Confiança óptica atual: ${(visionState.obstacleConfidence * 100).toInt()}% (baixa em pouca luz ou paredes lisas)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Índice máximo de borda/expansão: ${(visionState.obstacleMaxRisk * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = TechOrange
                )
            }
        }
    }
}
