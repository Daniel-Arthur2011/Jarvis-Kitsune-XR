package com.example.jarvis

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "JarvisVoiceManager"

class JarvisVoiceManager(
    private val context: Context,
    private val onRecognizedText: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _voiceStatus = MutableStateFlow("Pronto")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()

    init {
        tts = runCatching { TextToSpeech(context, this) }.getOrNull()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = Locale("pt", "BR")
            val result = tts?.setLanguage(locale)
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ttsReady) {
                ttsReady = tts?.setLanguage(Locale.getDefault()) != TextToSpeech.LANG_NOT_SUPPORTED
            }
            tts?.setSpeechRate(1.04f)
            tts?.setPitch(0.96f)
        } else {
            Log.w(TAG, "TTS initialization failed: $status")
        }
    }

    fun speak(text: String, enabled: Boolean) {
        if (!enabled || !ttsReady || text.isBlank()) return
        val clean = text.replace("*", "").replace("#", "").take(600)
        runCatching {
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun startListening(): Boolean {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceStatus.value = "Reconhecimento de voz indisponível neste aparelho."
            return false
        }
        return try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _isListening.value = true
                            _voiceStatus.value = "Ouvindo..."
                        }
                        override fun onBeginningOfSpeech() {
                            _voiceStatus.value = "Captando comando..."
                        }
                        override fun onRmsChanged(rmsdB: Float) = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() {
                            _isListening.value = false
                            _voiceStatus.value = "Processando..."
                        }
                        override fun onError(error: Int) {
                            _isListening.value = false
                            _voiceStatus.value = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi. Tente novamente."
                                SpeechRecognizer.ERROR_AUDIO -> "Erro de áudio."
                                SpeechRecognizer.ERROR_NETWORK -> "Sem rede para reconhecimento."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                                else -> "Pronto"
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            _isListening.value = false
                            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                            if (!text.isNullOrBlank()) {
                                _voiceStatus.value = "Comando recebido"
                                onRecognizedText(text)
                            } else {
                                _voiceStatus.value = "Sem fala detectada"
                            }
                        }
                        override fun onPartialResults(partialResults: Bundle?) = Unit
                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer?.startListening(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "SpeechRecognizer start failed", e)
            _isListening.value = false
            _voiceStatus.value = "Falha ao iniciar microfone."
            false
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        _isListening.value = false
        _voiceStatus.value = "Pronto"
    }

    fun release() {
        runCatching {
            recognizer?.destroy()
            recognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }
}
