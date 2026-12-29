package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.KitsuneSettings
import com.example.data.VisualQuality
import com.example.data.ZipUpdateValidation
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.KitsuneTopBar
import com.example.ui.components.NeonPanel
import com.example.ui.components.NeonSectionHeader
import com.example.ui.components.NeonSliderRow
import com.example.ui.components.NeonSwitchRow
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
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    settings: KitsuneSettings,
    telemetry: DeviceTelemetry,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    zipValidation: ZipUpdateValidation?,
    onUpdateSettings: ((KitsuneSettings) -> KitsuneSettings) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onPickUpdateZip: (Uri) -> Unit,
    onClearZipValidation: () -> Unit,
    onBack: () -> Unit
) {
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onPickUpdateZip)
    }

    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = "Configurações",
            subtitle = "DataStore local • Otimizado para 4 GB RAM",
            onBack = onBack,
            accentColor = TechOrange
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Visual Quality & Eco Mode
            item { NeonSectionHeader("Desempenho & Qualidade Visual", CyberEmerald) }
            item {
                NeonPanel(borderColor = CyberEmerald.copy(alpha = 0.5f)) {
                    NeonSwitchRow(
                        title = "Modo Econômico (Moto G04)",
                        subtitle = "Limita visão a 10 FPS e reduz varreduras de telemetria",
                        checked = settings.ecoModeEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(ecoModeEnabled = on) } },
                        accent = CyberEmerald,
                        testTag = "settings_eco_switch"
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Perfil de taxa de quadros", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VisualQuality.entries.forEach { q ->
                            val selected = q == settings.visualQuality
                            Surface(
                                onClick = { onUpdateSettings { it.copy(visualQuality = q, ecoModeEnabled = q == VisualQuality.ECO) } },
                                color = if (selected) CyberEmerald.copy(alpha = 0.25f) else ObsidianSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) CyberEmerald else HairlineSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${q.targetFps} FPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    NeonSliderRow(
                        label = "Brilho neon",
                        value = settings.neonGlowIntensity,
                        valueLabel = "${(settings.neonGlowIntensity * 100).toInt()}%",
                        onValueChange = { v -> onUpdateSettings { it.copy(neonGlowIntensity = v) } },
                        accent = NeonRed
                    )
                }
            }

            // 2. Hand Tracking & Motion
            item { NeonSectionHeader("Hand Tracking & Movimento", NeonRed) }
            item {
                NeonPanel(borderColor = NeonRed.copy(alpha = 0.45f)) {
                    NeonSwitchRow(
                        title = "Hand Tracking ativo",
                        checked = settings.handTrackingEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(handTrackingEnabled = on) } }
                    )
                    NeonSliderRow(
                        label = "Sensibilidade das mãos",
                        value = settings.handSensitivity,
                        valueLabel = "${(settings.handSensitivity * 100).toInt()}%",
                        onValueChange = { v -> onUpdateSettings { it.copy(handSensitivity = v) } },
                        accent = TechOrange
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
                        label = "Sensibilidade Fake Gyro",
                        value = settings.motionSensitivity,
                        valueLabel = "${(settings.motionSensitivity * 100).toInt()}%",
                        onValueChange = { v -> onUpdateSettings { it.copy(motionSensitivity = v) } },
                        accent = ElectricBlue
                    )
                }
            }

            // 3. VR Box & Startup
            item { NeonSectionHeader("VR Box & Inicialização", TechOrange) }
            item {
                NeonPanel(borderColor = TechOrange.copy(alpha = 0.45f)) {
                    NeonSliderRow(
                        label = "Distância entre telas (IPD)",
                        value = settings.vrIpdDp,
                        valueLabel = "${settings.vrIpdDp.toInt()} dp",
                        onValueChange = { v -> onUpdateSettings { it.copy(vrIpdDp = v) } },
                        range = 0f..40f,
                        accent = TechOrange
                    )
                    NeonSliderRow(
                        label = "Escala VR",
                        value = settings.vrScale,
                        valueLabel = "${(settings.vrScale * 100).toInt()}%",
                        onValueChange = { v -> onUpdateSettings { it.copy(vrScale = v) } },
                        range = 0.72f..1.05f,
                        accent = NeonRed
                    )
                    NeonSwitchRow(
                        title = "Iniciar direto no modo VR Box",
                        checked = settings.launchIntoVrMode,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(launchIntoVrMode = on) } }
                    )
                }
            }

            // 4. Camera & JARVIS
            item { NeonSectionHeader("Câmera & Assistente JARVIS", ElectricBlue) }
            item {
                NeonPanel(borderColor = ElectricBlue.copy(alpha = 0.45f)) {
                    NeonSwitchRow(
                        title = "Usar câmera frontal por padrão",
                        checked = settings.cameraUseFront,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(cameraUseFront = on) } },
                        accent = ElectricBlue
                    )
                    NeonSwitchRow(
                        title = "Lanterna automática no escuro",
                        checked = settings.autoFlashOnDarkness,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(autoFlashOnDarkness = on) } },
                        accent = TechOrange
                    )
                    NeonSwitchRow(
                        title = "JARVIS Gemini via Firebase AI Logic",
                        subtitle = "Seguro sem chaves de API no código-fonte",
                        checked = settings.jarvisGeminiEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(jarvisGeminiEnabled = on) } },
                        accent = ElectricBlue
                    )
                    NeonSwitchRow(
                        title = "Respostas faladas (TextToSpeech pt-BR)",
                        checked = settings.jarvisTtsEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(jarvisTtsEnabled = on) } },
                        accent = ElectricBlue
                    )
                    Text("Idioma da interface: Português (Brasil) • pt-BR", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            // 5. Permissions
            item { NeonSectionHeader("Permissões do Android", WarningAmber) }
            item {
                NeonPanel(borderColor = WarningAmber.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Câmera (Passthrough / Visão)", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(if (hasCameraPermission) "Concedida" else "Pendente", color = if (hasCameraPermission) CyberEmerald else WarningAmber, style = MaterialTheme.typography.labelSmall)
                        }
                        if (!hasCameraPermission) {
                            Button(onClick = onRequestCameraPermission, colors = ButtonDefaults.buttonColors(containerColor = NeonRed)) {
                                Text("Permitir")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Microfone (JARVIS Voz)", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(if (hasMicPermission) "Concedida" else "Pendente", color = if (hasMicPermission) CyberEmerald else WarningAmber, style = MaterialTheme.typography.labelSmall)
                        }
                        if (!hasMicPermission) {
                            Button(onClick = onRequestMicPermission, colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)) {
                                Text("Permitir", color = VoidBlack)
                            }
                        }
                    }
                }
            }

            // 6. Safe ZIP Update Validator
            item { NeonSectionHeader("Atualização Segura por ZIP", TechOrange) }
            item {
                NeonPanel(borderColor = TechOrange.copy(alpha = 0.55f)) {
                    DisclaimerBanner(text = stringResource(R.string.disclaimer_zip_update), isWarning = false)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TechOrange),
                        modifier = Modifier.fillMaxWidth().testTag("pick_zip_button")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, tint = VoidBlack)
                        Text("  Selecionar pacote .ZIP", color = VoidBlack)
                    }

                    if (zipValidation != null) {
                        Spacer(Modifier.height(10.dp))
                        val border = if (zipValidation.isValid) CyberEmerald else WarningAmber
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(zipValidation.fileName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (zipValidation.isValid) "STATUS: VÁLIDO" else "STATUS: REJEITADO / ALERTAS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = border
                                )
                                zipValidation.versionName?.let {
                                    Text("Versão: $it (código ${zipValidation.versionCode ?: "-"})", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                Text("Arquivos: ${zipValidation.entryCount} • ${zipValidation.totalUncompressedBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(zipValidation.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                if (zipValidation.flaggedEntries.isNotEmpty()) {
                                    Text("Bloqueados: ${zipValidation.flaggedEntries.joinToString()}", style = MaterialTheme.typography.labelSmall, color = NeonRed)
                                }
                                Button(
                                    onClick = onClearZipValidation,
                                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianSurface),
                                    border = BorderStroke(1.dp, HairlineSubtle)
                                ) {
                                    Text("Limpar relatório", color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 7. Hardware & App Info
            item { NeonSectionHeader("Informações do Aparelho & App", ElectricBlue) }
            item {
                NeonPanel(borderColor = HairlineSubtle) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = ElectricBlue)
                        Text("Kitsune XR v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Aparelho: ${telemetry.deviceModel}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text("RAM: ${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text("Giroscópio físico: ${if (telemetry.hasHardwareGyro) "Sim" else "Não (usando Fake Gyro óptico)"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text("Sensor de luz: ${if (telemetry.hasLightSensor) "Sim" else "Não (usando câmera)"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text("Flash/Lanterna: ${if (telemetry.hasFlashlight) "Disponível" else "Indisponível"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text("Câmeras: Frontal=${if (telemetry.hasFrontCamera) "OK" else "Não"} • Traseira=${if (telemetry.hasBackCamera) "OK" else "Não"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}
