package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Widgets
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.FloatingWindowKind
import com.example.data.KitsuneDestination
import com.example.data.KitsuneSettings
import com.example.ui.components.AnimatedScanPulseBar
import com.example.ui.components.FloatingTriggerButton
import com.example.ui.components.KitsuneDrawableImage
import com.example.ui.components.NeonSectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private data class MenuTileItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val destination: KitsuneDestination,
    val testTag: String
)

@Composable
fun HomeScreen(
    settings: KitsuneSettings,
    telemetry: DeviceTelemetry,
    torchEnabled: Boolean,
    controllersCount: Int,
    onNavigate: (KitsuneDestination) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleEcoMode: () -> Unit,
    onOpenFloatingWindow: (FloatingWindowKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val menuItems = listOf(
        MenuTileItem("VR MODE", "Tela dividida VR Box", Icons.Default.ViewInAr, NeonRed, KitsuneDestination.VR_BOX, "menu_vr_mode"),
        MenuTileItem("HAND TRACKING", "21 pontos + gestos", Icons.Default.PanTool, TechOrange, KitsuneDestination.HAND_TRACKING, "menu_hand_tracking"),
        MenuTileItem("ASSISTENTE JARVIS", "Voz + Gemini IA", Icons.Default.AutoAwesome, ElectricBlue, KitsuneDestination.JARVIS, "menu_jarvis"),
        MenuTileItem("NAVEGADOR", "WebView com abas", Icons.Default.Language, ElectricBlue, KitsuneDestination.BROWSER, "menu_browser"),
        MenuTileItem("APLICATIVOS", "Launcher Android", Icons.Default.Apps, TechOrange, KitsuneDestination.APPS, "menu_apps"),
        MenuTileItem("JOGOS", "Controles + atalhos", Icons.Default.SportsEsports, NeonRed, KitsuneDestination.GAMES, "menu_games"),
        MenuTileItem("EMULADORES", "PPSSPP / RetroArch", Icons.Default.VideogameAsset, TechOrange, KitsuneDestination.EMULATORS, "menu_emulators"),
        MenuTileItem("FAVORITOS", "Acesso rápido", Icons.Default.Star, ElectricBlue, KitsuneDestination.FAVORITES, "menu_favorites"),
        MenuTileItem("MODO COMBATE", "HUD tático vermelho", Icons.Default.Security, NeonRed, KitsuneDestination.COMBAT, "menu_combat"),
        MenuTileItem("PASSTHROUGH", "Câmera + lanterna", Icons.Default.CameraAlt, ElectricBlue, KitsuneDestination.CAMERA, "menu_camera"),
        MenuTileItem("SENSOR PAREDE", "Obstáculos (exp.)", Icons.Default.Radar, TechOrange, KitsuneDestination.WALL_SENSOR, "menu_wall_sensor"),
        MenuTileItem("CONFIGURAÇÕES", "Sistema + ZIP", Icons.Default.Settings, TextSecondary, KitsuneDestination.SETTINGS, "menu_settings")
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Futuristic Header with Kitsune XR Emblem + Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, NeonRed.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    ) {
                        KitsuneDrawableImage(
                            resId = R.drawable.ic_kitsune_emblem,
                            contentDescription = stringResource(R.string.cd_kitsune_logo),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = "KITSUNE XR",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = if (settings.ecoModeEnabled) "MODO ECONÔMICO • 4GB RAM" else "SISTEMA ESPACIAL ATIVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = TechOrange
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier.testTag("home_torch_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = stringResource(R.string.cd_flashlight),
                            tint = if (torchEnabled) TechOrange else TextSecondary
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(KitsuneDestination.SETTINGS) },
                        modifier = Modifier.testTag("home_settings_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurações",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        // Hero Banner with PLAY Action
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.2.dp, NeonRed.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            ) {
                KitsuneDrawableImage(
                    resId = R.drawable.img_kitsune_hero,
                    contentDescription = "Kitsune XR Interface",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    VoidBlack.copy(alpha = 0.90f),
                                    VoidBlack.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "NÚCLEO XR v1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                        Text(
                            text = "REALIDADE\nMISTA MÓVEL",
                            style = MaterialTheme.typography.displayMedium,
                            color = TextPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onNavigate(KitsuneDestination.VR_BOX) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonRed,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("play_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PLAY", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            onClick = { onNavigate(KitsuneDestination.JARVIS) },
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("hero_jarvis_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Text("JARVIS", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }
                AnimatedScanPulseBar(
                    color = NeonRed,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Live Telemetry Strip
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    TelemetryPill(
                        icon = Icons.Default.Memory,
                        label = "RAM ${telemetry.ramUsedMb}/${telemetry.ramTotalMb}MB",
                        accent = if (settings.ecoModeEnabled) CyberEmerald else TechOrange
                    )
                }
                item {
                    TelemetryPill(
                        icon = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        label = "${telemetry.batteryPercent}%",
                        accent = TechOrange
                    )
                }
                item {
                    TelemetryPill(
                        icon = Icons.Default.Radar,
                        label = if (telemetry.hasHardwareGyro) "Gyro Físico" else "Fake Gyro Opt.",
                        accent = if (telemetry.hasHardwareGyro) CyberEmerald else ElectricBlue
                    )
                }
                item {
                    TelemetryPill(
                        icon = Icons.Default.SportsEsports,
                        label = "Controles: $controllersCount",
                        accent = NeonRed
                    )
                }
                item {
                    Surface(
                        onClick = onToggleEcoMode,
                        color = if (settings.ecoModeEnabled) CyberEmerald.copy(alpha = 0.16f) else ObsidianSurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (settings.ecoModeEnabled) CyberEmerald else TextMuted)
                    ) {
                        Text(
                            text = if (settings.ecoModeEnabled) "ECO ON" else "ECO OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Complete Main Menu Grid (2 columns, spacious & touch/gesture friendly)
        item {
            NeonSectionHeader(title = "Módulos Kitsune XR", accent = NeonRed)
        }

        val rows = menuItems.chunked(2)
        items(rows.size) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { item ->
                    KitsuneMenuCard(
                        item = item,
                        onClick = { onNavigate(item.destination) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Floating Windows Quick Dock Launchers
        item {
            Spacer(Modifier.height(4.dp))
            NeonSectionHeader(title = "Janelas Flutuantes", accent = ElectricBlue)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    FloatingTriggerButton(
                        label = "TELEMETRIA",
                        icon = Icons.Default.Memory,
                        onClick = { onOpenFloatingWindow(FloatingWindowKind.MINI_TELEMETRY) },
                        accent = TechOrange,
                        testTag = "float_telemetry_button"
                    )
                }
                item {
                    FloatingTriggerButton(
                        label = "CONTROLES",
                        icon = Icons.Default.Widgets,
                        onClick = { onOpenFloatingWindow(FloatingWindowKind.QUICK_CONTROLS) },
                        accent = NeonRed,
                        testTag = "float_controls_button"
                    )
                }
                item {
                    FloatingTriggerButton(
                        label = "GAMEPAD",
                        icon = Icons.Default.SportsEsports,
                        onClick = { onOpenFloatingWindow(FloatingWindowKind.VIRTUAL_PAD) },
                        accent = ElectricBlue,
                        testTag = "float_pad_button"
                    )
                }
                item {
                    FloatingTriggerButton(
                        label = "NOTAS XR",
                        icon = Icons.Default.AutoAwesome,
                        onClick = { onOpenFloatingWindow(FloatingWindowKind.MINI_NOTES) },
                        accent = ElectricBlue,
                        testTag = "float_notes_button"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun KitsuneMenuCard(
    item: MenuTileItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(GlassPanel, ObsidianSurface.copy(alpha = 0.92f))
                ),
                shape
            )
            .border(BorderStroke(1.dp, item.accent.copy(alpha = 0.45f)), shape)
            .testTag(item.testTag)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(item.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(item.accent.copy(alpha = 0.8f))
                )
            }
            Column {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
