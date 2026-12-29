package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.FloatingWindowKind
import com.example.data.FloatingWindowState
import com.example.data.VisionFrameState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanelElevated
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun FloatingWindowOverlay(
    windows: List<FloatingWindowState>,
    telemetry: DeviceTelemetry,
    visionState: VisionFrameState,
    torchEnabled: Boolean,
    notesText: String,
    onNotesChange: (String) -> Unit,
    onBringToFront: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    onResize: (String, Float, Float) -> Unit,
    onToggleMinimize: (String) -> Unit,
    onToggleMaximize: (String) -> Unit,
    onClose: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onRecalibrateGyro: () -> Unit,
    onOpenJarvis: () -> Unit,
    onOpenVr: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (windows.isEmpty()) return
    val density = LocalDensity.current

    Box(modifier = modifier.fillMaxSize()) {
        val visible = windows.filterNot { it.minimized }.sortedBy { it.zOrder }
        visible.forEach { win ->
            val accent = when (win.kind) {
                FloatingWindowKind.MINI_JARVIS -> ElectricBlue
                FloatingWindowKind.MINI_TELEMETRY -> TechOrange
                FloatingWindowKind.QUICK_CONTROLS -> NeonRed
                FloatingWindowKind.VIRTUAL_PAD -> TechOrange
                FloatingWindowKind.MINI_NOTES -> ElectricBlue
            }

            val boxModifier = if (win.maximized) {
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 68.dp)
            } else {
                Modifier
                    .offset {
                        IntOffset(
                            with(density) { win.offsetX.dp.toPx() }.roundToInt(),
                            with(density) { win.offsetY.dp.toPx() }.roundToInt()
                        )
                    }
                    .size(width = win.widthDp.dp, height = win.heightDp.dp)
            }

            Surface(
                modifier = boxModifier
                    .clickable { onBringToFront(win.id) },
                color = GlassPanelElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.75f)),
                tonalElevation = 8.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Draggable title bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSurface.copy(alpha = 0.95f))
                            .pointerInput(win.id, win.maximized) {
                                if (!win.maximized) {
                                    detectDragGestures(
                                        onDragStart = { onBringToFront(win.id) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            onMove(
                                                win.id,
                                                with(density) { dragAmount.x.toDp().value },
                                                with(density) { dragAmount.y.toDp().value }
                                            )
                                        }
                                    )
                                }
                            }
                            .padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.DragIndicator,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = win.kind.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onToggleMinimize(win.id) }) {
                            Icon(
                                Icons.Default.Minimize,
                                contentDescription = stringResource(R.string.cd_minimize),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onToggleMaximize(win.id) }) {
                            Icon(
                                Icons.Default.CropSquare,
                                contentDescription = stringResource(R.string.cd_maximize),
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { onClose(win.id) }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = NeonRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Window Body
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        when (win.kind) {
                            FloatingWindowKind.MINI_TELEMETRY -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("RAM: ${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text("Bateria: ${telemetry.batteryPercent}%", style = MaterialTheme.typography.labelMedium, color = TechOrange)
                                    Text("FPS Visão: ${visionState.fps}", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                    Text("Fake Gyro: Y ${"%.1f".format(visionState.fakeGyroYaw)}° P ${"%.1f".format(visionState.fakeGyroPitch)}°", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text("Luminosidade: ${(visionState.luminance * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(if (telemetry.hasHardwareGyro) "Giroscópio físico: OK" else "Giroscópio físico: Ausente", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            FloatingWindowKind.QUICK_CONTROLS -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onToggleTorch,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (torchEnabled) TechOrange else ObsidianSurface
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                if (torchEnabled) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Button(
                                            onClick = onRecalibrateGyro,
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue.copy(alpha = 0.25f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("CAL", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onOpenVr,
                                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed.copy(alpha = 0.35f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("VR", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Button(
                                            onClick = onOpenJarvis,
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue.copy(alpha = 0.35f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("IA", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            FloatingWindowKind.MINI_JARVIS -> {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        "JARVIS em modo HUD rápido.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                    Button(
                                        onClick = onOpenJarvis,
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Abrir Console JARVIS", color = ObsidianSurface)
                                    }
                                }
                            }
                            FloatingWindowKind.VIRTUAL_PAD -> {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("D-PAD", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            MiniKey("◀")
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                MiniKey("▲")
                                                MiniKey("▼")
                                            }
                                            MiniKey("▶")
                                        }
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MiniKey("Y", NeonRed)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniKey("X", ElectricBlue)
                                            MiniKey("B", TechOrange)
                                        }
                                        MiniKey("A", ElectricBlue)
                                    }
                                }
                            }
                            FloatingWindowKind.MINI_NOTES -> {
                                OutlinedTextField(
                                    value = notesText,
                                    onValueChange = onNotesChange,
                                    modifier = Modifier.fillMaxSize(),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                                )
                            }
                        }

                        // Resize handle at bottom-right
                        if (!win.maximized) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(28.dp)
                                    .pointerInput(win.id) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            onResize(
                                                win.id,
                                                with(density) { drag.x.toDp().value },
                                                with(density) { drag.y.toDp().value }
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Icon(
                                    Icons.Default.OpenInFull,
                                    contentDescription = "Redimensionar janela",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Minimized Window Dock
        val minimized = windows.filter { it.minimized }
        if (minimized.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                minimized.forEach { win ->
                    Surface(
                        onClick = { onToggleMinimize(win.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianSurface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = win.kind.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKey(label: String, tint: androidx.compose.ui.graphics.Color = TextSecondary) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSurface)
            .border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}
