package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.JarvisMessage
import com.example.data.KitsuneSettings
import com.example.ui.components.KitsuneTopBar
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun JarvisScreen(
    settings: KitsuneSettings,
    messages: List<JarvisMessage>,
    streamingText: String?,
    isLoading: Boolean,
    isListening: Boolean,
    voiceStatus: String,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleListening: () -> Unit,
    onSendMessage: (String) -> Unit,
    onToggleTts: () -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickCommands = listOf(
        "Status",
        "Abrir VR",
        "Modo Combate",
        "Ligar lanterna",
        "Emuladores",
        "Recalibrar giroscópio",
        "Ajuda"
    )

    LaunchedEffect(messages.size, streamingText) {
        val lastIdx = (messages.size + if (streamingText != null) 1 else 0) - 1
        if (lastIdx >= 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .imePadding()
    ) {
        KitsuneTopBar(
            title = "JARVIS IA",
            subtitle = if (settings.jarvisGeminiEnabled) "Comandos locais + Gemini (Firebase AI)" else "Somente comandos locais",
            onBack = onBack,
            accentColor = ElectricBlue,
            trailing = {
                IconButton(onClick = onToggleTts, modifier = Modifier.testTag("jarvis_tts_button")) {
                    Icon(
                        if (settings.jarvisTtsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Alternar voz",
                        tint = if (settings.jarvisTtsEnabled) ElectricBlue else TextMuted
                    )
                }
                IconButton(onClick = onClearHistory) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Limpar histórico", tint = TextSecondary)
                }
            }
        )

        // Futuristic Animated Voice Orb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                JarvisOrb(isActive = isListening || isLoading || streamingText != null)
                Column {
                    Text(
                        text = when {
                            isListening -> "ESCUTANDO COMANDO..."
                            isLoading -> "CONSULTANDO GEMINI..."
                            streamingText != null -> "RESPONDENDO..."
                            else -> "JARVIS ONLINE"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isListening) NeonRed else ElectricBlue
                    )
                    Text(
                        text = voiceStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Quick Local Command Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickCommands) { cmd ->
                Surface(
                    onClick = { onSendMessage(cmd) },
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = cmd,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Chat History
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                JarvisBubble(msg)
            }
            if (isLoading && streamingText == null) {
                item {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ElectricBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Processando resposta...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
            if (streamingText != null) {
                item {
                    JarvisBubble(
                        JarvisMessage(
                            id = "stream",
                            isUser = false,
                            text = streamingText,
                            source = "GEMINI",
                            timestampMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }

        // Bottom Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSurface.copy(alpha = 0.96f))
                .border(BorderStroke(1.dp, HairlineSubtle))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    if (hasMicPermission) onToggleListening() else onRequestMicPermission()
                },
                shape = CircleShape,
                color = if (isListening) NeonRed else ElectricBlue.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, if (isListening) NeonRed else ElectricBlue),
                modifier = Modifier.size(48.dp).testTag("jarvis_mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.cd_voice_command),
                        tint = TextPrimary
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Comando ou pergunta...", color = TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = HairlineSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("jarvis_input")
            )

            Surface(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendMessage(inputText)
                        inputText = ""
                    }
                },
                shape = CircleShape,
                color = NeonRed,
                modifier = Modifier.size(48.dp).testTag("jarvis_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send_message),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun JarvisOrb(isActive: Boolean) {
    val transition = rememberInfiniteTransition(label = "jarvis_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 600 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    Canvas(modifier = Modifier.size(56.dp)) {
        val r = size.minDimension / 2f
        val accent = if (isActive) NeonRed else ElectricBlue
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.65f * pulse), Color.Transparent)
            ),
            radius = r * pulse
        )
        drawCircle(
            color = accent.copy(alpha = 0.9f),
            radius = r * 0.68f,
            style = Stroke(width = 3f)
        )
        drawCircle(
            color = TechOrange.copy(alpha = 0.7f),
            radius = r * 0.42f * pulse,
            style = Stroke(width = 2f)
        )
        drawCircle(
            color = TextPrimary,
            radius = r * 0.14f
        )
    }
}

@Composable
private fun JarvisBubble(msg: JarvisMessage) {
    val align = if (msg.isUser) Alignment.End else Alignment.Start
    val accent = when {
        msg.isUser -> TechOrange
        msg.source == "GEMINI" -> ElectricBlue
        msg.source == "ERRO" -> NeonRed
        else -> CyberEmerald
    }
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Surface(
            color = if (msg.isUser) TechOrange.copy(alpha = 0.16f) else GlassPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.48f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (!msg.isUser) {
                    Text(
                        text = msg.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
            }
        }
    }
}
