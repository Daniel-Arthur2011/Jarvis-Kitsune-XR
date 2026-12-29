package com.example.jarvis

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class LocalCommandResult(
    val reply: String,
    val action: JarvisAction = JarvisAction.NONE
)

sealed interface JarvisAction {
    data object NONE : JarvisAction
    data class OpenDestination(val route: String) : JarvisAction
    data class ToggleTorch(val enabled: Boolean) : JarvisAction
    data class SetEcoMode(val enabled: Boolean) : JarvisAction
    data class SetHandTracking(val enabled: Boolean) : JarvisAction
    data class OpenInstalledApp(val query: String) : JarvisAction
    data object RecalibrateGyro : JarvisAction
    data object OpenFloatingControls : JarvisAction
}

class JarvisRepository {

    private val systemPrompt = content {
        text(
            "Você é JARVIS, o assistente inteligente integrado ao Kitsune XR no Android. " +
                "Responda sempre em português brasileiro de forma direta, futurista, útil e concisa " +
                "(ideal para leitura em HUD de realidade mista e síntese de voz)."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    /**
     * Local offline command parser — works instantaneously without internet or Gemini.
     * Returns null when the input is an open-ended question suitable for Gemini AI.
     */
    fun matchLocalCommand(rawText: String, ramSummary: String, batterySummary: String): LocalCommandResult? {
        val text = rawText.trim().lowercase()
        return when {
            text.contains("vr") || text.contains("óculos") || text.contains("split") ->
                LocalCommandResult("Ativando modo VR Box em tela dividida.", JarvisAction.OpenDestination("vr_box"))
            text.contains("combate") || text.contains("batalha") || text.contains("hud tático") ->
                LocalCommandResult("Iniciando Modo Combate. HUD tático vermelho online.", JarvisAction.OpenDestination("combat"))
            text.contains("hand") || text.contains("mão") || text.contains("gesto") ->
                LocalCommandResult("Abrindo módulo de rastreamento de mãos.", JarvisAction.OpenDestination("hand_tracking"))
            text.contains("navegador") || text.contains("browser") || text.contains("internet") ->
                LocalCommandResult("Abrindo navegador integrado do Kitsune XR.", JarvisAction.OpenDestination("browser"))
            text.contains("emulador") || text.contains("ppsspp") || text.contains("psp") ->
                LocalCommandResult("Abrindo central de emuladores.", JarvisAction.OpenDestination("emulators"))
            text.contains("jogo") || text.contains("games") ->
                LocalCommandResult("Abrindo área de jogos e controles.", JarvisAction.OpenDestination("games"))
            text.contains("favorito") ->
                LocalCommandResult("Exibindo seus favoritos.", JarvisAction.OpenDestination("favorites"))
            text.contains("configura") || text.contains("ajuste") ->
                LocalCommandResult("Abrindo configurações completas.", JarvisAction.OpenDestination("settings"))
            text.contains("parede") || text.contains("obstáculo") ->
                LocalCommandResult("Abrindo sensor experimental de parede.", JarvisAction.OpenDestination("wall_sensor"))
            text.contains("câmera") || text.contains("passthrough") ->
                LocalCommandResult("Abrindo visualização passthrough da câmera.", JarvisAction.OpenDestination("camera"))
            text.contains("início") || text.contains("menu principal") || text.contains("home") ->
                LocalCommandResult("Retornando ao menu principal do Kitsune XR.", JarvisAction.OpenDestination("home"))
            text.contains("ligar lanterna") || text.contains("acender lanterna") || text == "lanterna on" || text == "lanterna" ->
                LocalCommandResult("Tentando ativar a lanterna do dispositivo.", JarvisAction.ToggleTorch(true))
            text.contains("desligar lanterna") || text.contains("apagar lanterna") || text == "lanterna off" ->
                LocalCommandResult("Desativando lanterna.", JarvisAction.ToggleTorch(false))
            text.contains("modo econômico") || text.contains("economizar bateria") -> {
                val off = text.contains("desativ") || text.contains("deslig")
                LocalCommandResult(
                    if (off) "Modo econômico desativado." else "Modo econômico ativado (10 FPS otimizado para 4 GB RAM).",
                    JarvisAction.SetEcoMode(!off)
                )
            }
            text.contains("calibrar") || text.contains("recalibrar") || text.contains("giroscópio") ->
                LocalCommandResult("Fake Gyro recalibrado para o eixo central.", JarvisAction.RecalibrateGyro)
            text.contains("janela") || text.contains("flutuante") ->
                LocalCommandResult("Abrindo painel flutuante de controles.", JarvisAction.OpenFloatingControls)
            text.contains("abrir app") || text.contains("aplicativos") -> {
                val query = text.replace("abrir app", "").replace("aplicativos", "").trim()
                if (query.isBlank()) {
                    LocalCommandResult("Abrindo launcher de aplicativos instalados.", JarvisAction.OpenDestination("apps"))
                } else {
                    LocalCommandResult("Procurando aplicativo '$query'...", JarvisAction.OpenInstalledApp(query))
                }
            }
            text.startsWith("abrir ") -> {
                val query = text.removePrefix("abrir ").trim()
                LocalCommandResult("Procurando '$query' nos aplicativos instalados...", JarvisAction.OpenInstalledApp(query))
            }
            text.contains("memória") || text.contains("ram") || text.contains("status") || text.contains("sistema") ->
                LocalCommandResult("Status Kitsune XR: $ramSummary • $batterySummary.")
            text.contains("bateria") ->
                LocalCommandResult("Telemetria de energia: $batterySummary.")
            text.contains("ajuda") || text.contains("comandos") ->
                LocalCommandResult(
                    "Comandos locais: abrir VR, modo combate, hand tracking, navegador, emuladores, jogos, câmera, sensor de parede, ligar/desligar lanterna, recalibrar giroscópio, status ou abrir [nome do app]. Perguntas abertas usam Gemini via Firebase AI Logic."
                )
            else -> null
        }
    }

    suspend fun streamGeminiReply(
        prompt: String,
        historyPairs: List<Pair<Boolean, String>>,
        onChunk: (String) -> Unit
    ): String {
        val history = historyPairs.takeLast(10).map { (isUser, text) ->
            content(if (isUser) "user" else "model") { text(text) }
        }
        return runWithFallback { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
