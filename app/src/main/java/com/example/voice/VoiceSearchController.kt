package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class VoiceSearchPhase {
    IDLE,
    STARTING,
    LISTENING,
    PROCESSING,
    ERROR,
}

data class VoiceSearchState(
    val phase: VoiceSearchPhase = VoiceSearchPhase.IDLE,
    val partialText: String = "",
    val audioLevel: Float = 0f,
    val errorMessage: String? = null,
    val canUseSystemFallback: Boolean = false,
) {
    val isActive: Boolean
        get() = phase != VoiceSearchPhase.IDLE
}

/**
 * Manages real Android on-device / system SpeechRecognizer sessions for TV remote
 * and device microphones, with clean lifecycle teardown and RecognizerIntent fallback.
 */
class VoiceSearchController(context: Context) {

    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(VoiceSearchState())
    val state: StateFlow<VoiceSearchState> = _state.asStateFlow()

    fun isDirectSpeechAvailable(): Boolean {
        return runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }
            .getOrDefault(false)
    }

    fun isSystemVoiceIntentAvailable(): Boolean {
        val intent = createSystemVoiceIntent(appContext.getString(R.string.voice_search_prompt))
        return runCatching {
            intent.resolveActivity(appContext.packageManager) != null
        }.getOrDefault(false)
    }

    fun createSystemVoiceIntent(prompt: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    fun startListening(
        prompt: String,
        onFinalResult: (String) -> Unit,
    ) {
        destroyRecognizer()

        val canFallback = isSystemVoiceIntentAvailable()
        if (!isDirectSpeechAvailable()) {
            _state.value = VoiceSearchState(
                phase = VoiceSearchPhase.ERROR,
                errorMessage = appContext.getString(R.string.voice_unavailable),
                canUseSystemFallback = canFallback,
            )
            return
        }

        _state.value = VoiceSearchState(
            phase = VoiceSearchPhase.STARTING,
            partialText = "",
            audioLevel = 0f,
            errorMessage = null,
            canUseSystemFallback = canFallback,
        )

        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }.getOrNull()

        if (recognizer == null) {
            _state.value = VoiceSearchState(
                phase = VoiceSearchPhase.ERROR,
                errorMessage = appContext.getString(R.string.voice_unavailable),
                canUseSystemFallback = canFallback,
            )
            return
        }

        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.update {
                    it.copy(
                        phase = VoiceSearchPhase.LISTENING,
                        errorMessage = null,
                    )
                }
            }

            override fun onBeginningOfSpeech() {
                _state.update {
                    it.copy(
                        phase = VoiceSearchPhase.LISTENING,
                        audioLevel = it.audioLevel.coerceAtLeast(0.25f),
                    )
                }
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _state.update { current ->
                    if (current.phase == VoiceSearchPhase.LISTENING) {
                        current.copy(audioLevel = normalized)
                    } else {
                        current
                    }
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _state.update { current ->
                    if (current.phase == VoiceSearchPhase.LISTENING) {
                        current.copy(phase = VoiceSearchPhase.PROCESSING, audioLevel = 0f)
                    } else {
                        current
                    }
                }
            }

            override fun onError(error: Int) {
                val fallbackPartial = _state.value.partialText.trim()
                destroyRecognizer()
                if (fallbackPartial.isNotEmpty() &&
                    (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_NO_MATCH)
                ) {
                    _state.value = VoiceSearchState()
                    onFinalResult(fallbackPartial)
                    return
                }
                _state.value = VoiceSearchState(
                    phase = VoiceSearchPhase.ERROR,
                    partialText = "",
                    audioLevel = 0f,
                    errorMessage = mapErrorMessage(error),
                    canUseSystemFallback = isSystemVoiceIntentAvailable(),
                )
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val bestQuery = matches
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                    ?: _state.value.partialText.trim()

                destroyRecognizer()
                if (bestQuery.isNotEmpty()) {
                    _state.value = VoiceSearchState()
                    onFinalResult(bestQuery)
                } else {
                    _state.value = VoiceSearchState(
                        phase = VoiceSearchPhase.ERROR,
                        errorMessage = appContext.getString(R.string.voice_error_no_match),
                        canUseSystemFallback = isSystemVoiceIntentAvailable(),
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _state.update { it.copy(partialText = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }

        runCatching {
            recognizer.startListening(listenIntent)
        }.onFailure {
            destroyRecognizer()
            _state.value = VoiceSearchState(
                phase = VoiceSearchPhase.ERROR,
                errorMessage = appContext.getString(R.string.voice_error_generic),
                canUseSystemFallback = canFallback,
            )
        }
    }

    fun submitCurrentPartial(onFinalResult: (String) -> Unit) {
        val spoken = _state.value.partialText.trim()
        cancel()
        if (spoken.isNotEmpty()) {
            onFinalResult(spoken)
        }
    }

    fun cancel() {
        destroyRecognizer()
        _state.value = VoiceSearchState()
    }

    fun release() {
        destroyRecognizer()
    }

    private fun destroyRecognizer() {
        speechRecognizer?.let { recognizer ->
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
        }
        speechRecognizer = null
    }

    private fun mapErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_NO_MATCH -> appContext.getString(R.string.voice_error_no_match)
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> appContext.getString(R.string.voice_error_timeout)
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            -> appContext.getString(R.string.voice_error_network)
            SpeechRecognizer.ERROR_AUDIO -> appContext.getString(R.string.voice_error_audio)
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> appContext.getString(R.string.voice_permission_denied)
            else -> appContext.getString(R.string.voice_error_generic)
        }
    }
}
