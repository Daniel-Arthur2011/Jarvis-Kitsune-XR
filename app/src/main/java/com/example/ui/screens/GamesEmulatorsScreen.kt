package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DeviceHardwareManager
import com.example.data.AppCategory
import com.example.data.ConnectedController
import com.example.data.FloatingWindowKind
import com.example.data.InstalledAppInfo
import com.example.data.KitsuneSettings
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KitsuneTopBar
import com.example.ui.components.NeonPanel
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun GamesEmulatorsScreen(
    emulatorsOnly: Boolean,
    apps: List<InstalledAppInfo>,
    settings: KitsuneSettings,
    controllers: List<ConnectedController>,
    lastCapturedKey: String?,
    hardware: DeviceHardwareManager,
    onLaunchApp: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRefreshControllers: () -> Unit,
    onUpdateMapping: (String, String) -> Unit,
    onOpenVirtualPad: () -> Unit,
    onBack: () -> Unit
) {
    var awaitingAction by remember { mutableStateOf<String?>(null) }

    val matchingApps = remember(apps, emulatorsOnly) {
        if (emulatorsOnly) {
            apps.filter { it.isEmulator || it.category == AppCategory.EMULATORS }
        } else {
            apps.filter { it.category == AppCategory.GAMES || it.isEmulator }
        }
    }

    val knownCatalog = remember(hardware, apps) {
        hardware.knownEmulators.entries.map { (pkg, title) ->
            Triple(pkg, title, apps.any { it.packageName == pkg })
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = if (emulatorsOnly) "Emuladores" else "Jogos & Controles",
            subtitle = "${controllers.size} controle(s) conectado(s)",
            onBack = onBack,
            accentColor = if (emulatorsOnly) TechOrange else NeonRed,
            trailing = {
                IconButton(onClick = onRefreshControllers) {
                    Icon(Icons.Default.Refresh, contentDescription = "Detectar controles", tint = ElectricBlue)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                DisclaimerBanner(
                    text = "O Kitsune XR não embute emuladores de terceiros. Ele detecta e abre apps externos instalados (ex.: PPSSPP, RetroArch) e oferece suporte real a gamepads Bluetooth/USB OTG.",
                    isWarning = false
                )
            }

            // Connected Controllers Card
            item {
                NeonPanel(borderColor = ElectricBlue.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Gamepad, contentDescription = null, tint = ElectricBlue)
                            Text("CONTROLES DETECTADOS", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                        }
                        Button(
                            onClick = onOpenVirtualPad,
                            colors = ButtonDefaults.buttonColors(containerColor = TechOrange.copy(alpha = 0.25f)),
                            border = BorderStroke(1.dp, TechOrange),
                            modifier = Modifier.testTag("open_virtual_pad_button")
                        ) {
                            Text("Pad Virtual", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (controllers.isEmpty()) {
                        Text(
                            "Nenhum gamepad Bluetooth, USB OTG, teclado ou mouse externo detectado no momento.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    } else {
                        controllers.forEach { ctrl ->
                            Text(
                                text = "• [${ctrl.type}] ${ctrl.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = CyberEmerald
                            )
                        }
                    }
                    if (!lastCapturedKey.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Última tecla capturada: $lastCapturedKey", style = MaterialTheme.typography.labelMedium, color = TechOrange)
                    }
                }
            }

            // Button Remapping Panel
            item {
                NeonPanel(borderColor = NeonRed.copy(alpha = 0.45f)) {
                    Text("MAPEAMENTO DE BOTÕES", style = MaterialTheme.typography.labelLarge, color = NeonRed)
                    Spacer(Modifier.height(6.dp))
                    settings.buttonMappings.forEach { (action, key) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(action, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Surface(
                                onClick = {
                                    if (awaitingAction == action && !lastCapturedKey.isNullOrBlank()) {
                                        onUpdateMapping(action, lastCapturedKey)
                                        awaitingAction = null
                                    } else {
                                        awaitingAction = action
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (awaitingAction == action) NeonRed.copy(alpha = 0.35f) else ObsidianSurface,
                                border = BorderStroke(1.dp, if (awaitingAction == action) NeonRed else HairlineSubtle)
                            ) {
                                Text(
                                    text = if (awaitingAction == action) "Pressione tecla + toque" else key,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                NeonSectionHeader(
                    title = if (emulatorsOnly) "Emuladores Instalados" else "Jogos e Emuladores Instalados",
                    accent = TechOrange
                )
            }

            if (matchingApps.isEmpty()) {
                item {
                    NeonPanel(borderColor = HairlineSubtle) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                if (emulatorsOnly) Icons.Default.VideogameAsset else Icons.Default.SportsEsports,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Nenhum jogo ou emulador instalado foi detectado automaticamente. Instale PPSSPP, RetroArch ou seus jogos Android e toque em atualizar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(matchingApps, key = { it.packageName }) { app ->
                    AppRowCard(
                        app = app,
                        isFavorite = settings.favoritePackages.contains(app.packageName),
                        hardware = hardware,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onToggleFavorite = { onToggleFavorite(app.packageName) }
                    )
                }
            }

            if (emulatorsOnly) {
                item {
                    NeonSectionHeader(title = "Compatibilidade Conhecida", accent = ElectricBlue)
                }
                items(knownCatalog) { (pkg, title, installed) ->
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (installed) CyberEmerald.copy(alpha = 0.6f) else HairlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(pkg, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            if (installed) {
                                Button(
                                    onClick = { onLaunchApp(pkg) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald)
                                ) {
                                    Text("Abrir", color = VoidBlack)
                                }
                            } else {
                                Text("Não instalado", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
