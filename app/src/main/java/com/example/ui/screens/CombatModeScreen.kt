package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.VisionFrameState
import com.example.ui.components.AnimatedScanPulseBar
import com.example.ui.components.KitsuneDrawableImage
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun CombatModeScreen(
    telemetry: DeviceTelemetry,
    visionState: VisionFrameState,
    torchEnabled: Boolean,
    onToggleTorch: () -> Unit,
    onRecalibrateGyro: () -> Unit,
    onExit: () -> Unit
) {
    var shieldLocked by remember { mutableStateOf(false) }
    var opticBoost by remember { mutableStateOf(false) }
    var scanAlert by remember { mutableStateOf("SISTEMA TÁTICO PRONTO") }

    val transition = rememberInfiniteTransition(label = "combat_reticle")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "rot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )

    val ramPct = if (telemetry.ramTotalMb > 0L) {
        (telemetry.ramUsedMb.toFloat() / telemetry.ramTotalMb.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val energyPct = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneDrawableImage(
            resId = R.drawable.img_combat_bg,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (opticBoost) Color(0x28FF1F3D) else Color(0x66050608)
                )
        )

        // Animated Central Targeting Reticle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.24f

            // Outer rotating dashed/segmented arcs
            rotate(degrees = rotation, pivot = center) {
                for (i in 0 until 4) {
                    drawArc(
                        color = (if (shieldLocked) TechOrange else NeonRed).copy(alpha = 0.85f),
                        startAngle = i * 90f + 12f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(center.x - baseR, center.y - baseR),
                        size = androidx.compose.ui.geometry.Size(baseR * 2f, baseR * 2f),
                        style = Stroke(width = 3.5f)
                    )
                }
            }

            // Inner counter-rotating ring
            rotate(degrees = -rotation * 1.4f, pivot = center) {
                val innerR = baseR * 0.62f * pulse
                drawCircle(
                    color = TechOrange.copy(alpha = 0.65f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }

            // Crosshair ticks
            val tick = 22f
            drawLine(NeonRed, Offset(center.x - baseR - tick, center.y), Offset(center.x - baseR * 0.4f, center.y), 2.5f)
            drawLine(NeonRed, Offset(center.x + baseR * 0.4f, center.y), Offset(center.x + baseR + tick, center.y), 2.5f)
            drawLine(NeonRed, Offset(center.x, center.y - baseR - tick), Offset(center.x, center.y - baseR * 0.4f), 2.5f)
            drawLine(NeonRed, Offset(center.x, center.y + baseR * 0.4f), Offset(center.x, center.y + baseR + tick), 2.5f)
            drawCircle(NeonRed, radius = 4f, center = center)
        }

        // Top HUD Header
        Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("MODO COMBATE", style = MaterialTheme.typography.headlineLarge, color = NeonRed)
                    Text(scanAlert, style = MaterialTheme.typography.labelSmall, color = TechOrange)
                }
                IconButton(
                    onClick = onExit,
                    modifier = Modifier
                        .background(ObsidianSurface.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .border(1.dp, NeonRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .testTag("combat_exit_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close), tint = TextPrimary)
                }
            }
            Spacer(Modifier.height(10.dp))
            AnimatedScanPulseBar(color = NeonRed)
        }

        // Side Energy & RAM Telemetry Gauges
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .background(ObsidianSurface.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                .border(1.dp, NeonRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("ENERGIA ${telemetry.batteryPercent}%", style = MaterialTheme.typography.labelSmall, color = TechOrange)
            LinearProgressIndicator(
                progress = { energyPct },
                color = TechOrange,
                trackColor = VoidBlack,
                modifier = Modifier.height(6.dp).fillMaxWidth(0.32f)
            )
            Text("CARGA RAM ${(ramPct * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = NeonRed)
            LinearProgressIndicator(
                progress = { ramPct },
                color = NeonRed,
                trackColor = VoidBlack,
                modifier = Modifier.height(6.dp).fillMaxWidth(0.32f)
            )
            Text("YAW ${"%.1f".format(visionState.fakeGyroYaw)}°", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }

        // Bottom Tactical Ability Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CombatAbilityButton(
                    label = "SCAN",
                    icon = Icons.Default.Radar,
                    active = false,
                    onClick = {
                        onRecalibrateGyro()
                        scanAlert = "VARREDURA EXECUTADA • EIXO CENTRAL TRAVADO"
                    },
                    modifier = Modifier.weight(1f)
                )
                CombatAbilityButton(
                    label = "FLASH",
                    icon = Icons.Default.FlashlightOn,
                    active = torchEnabled,
                    onClick = {
                        onToggleTorch()
                        scanAlert = if (!torchEnabled) "ESTROMBO/LANTERNA ATIVADA" else "LANTERNA DESATIVADA"
                    },
                    modifier = Modifier.weight(1f)
                )
                CombatAbilityButton(
                    label = "ÓPTICA",
                    icon = Icons.Default.Bolt,
                    active = opticBoost,
                    onClick = {
                        opticBoost = !opticBoost
                        scanAlert = if (opticBoost) "REALCE TÁTICO VERMELHO ON" else "REALCE TÁTICO OFF"
                    },
                    modifier = Modifier.weight(1f)
                )
                CombatAbilityButton(
                    label = "TRAVA",
                    icon = Icons.Default.Shield,
                    active = shieldLocked,
                    onClick = {
                        shieldLocked = !shieldLocked
                        scanAlert = if (shieldLocked) "MIRA TRAVADA (ESCUDO HUD)" else "MIRA LIBERADA"
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CombatAbilityButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) NeonRed.copy(alpha = 0.36f) else ObsidianSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, if (active) TechOrange else NeonRed.copy(alpha = 0.65f)),
        modifier = modifier.height(64.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = if (active) TechOrange else NeonRed, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }
    }
}
