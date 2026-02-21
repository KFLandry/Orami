package com.orami.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orami.data.voice.VoiceException
import com.orami.domain.model.ConversationState
import com.orami.domain.model.ConversationUiState
import com.orami.domain.repository.VoiceProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "OramiVM"

@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val voiceProcessor: VoiceProcessor
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    private var listenJob: Job? = null

    fun onMicClick() {
        val current = _uiState.value.state
        Log.d(TAG, "onMicClick: state=$current")
        if (current == ConversationState.LISTENING) {
            stopListening()
        } else {
            startListening()
        }
    }

    private fun startListening() {
        listenJob?.cancel()
        listenJob = viewModelScope.launch {
            var lastText = ""

            voiceProcessor.listen()
                .onStart {
                    _uiState.value = _uiState.value.copy(
                        state = ConversationState.LISTENING,
                        partialText = "",
                        errorMessage = null
                    )
                }
                .catch { e ->
                    Log.e(TAG, "Erreur écoute", e)
                    val msg = if (e is VoiceException) e.message else "Erreur inattendue"
                    _uiState.value = _uiState.value.copy(
                        state = ConversationState.ERROR,
                        errorMessage = msg
                    )
                }
                .collect { text ->
                    lastText = text
                    _uiState.value = _uiState.value.copy(partialText = text)
                }

            if (lastText.isNotBlank()) {
                Log.d(TAG, "Utilisateur : '$lastText'")
                _uiState.value = _uiState.value.copy(
                    state = ConversationState.EXTRACTING,
                    lastUserText = lastText
                )
                testTtsEcho(lastText)
            } else if (_uiState.value.state != ConversationState.ERROR) {
                _uiState.value = _uiState.value.copy(state = ConversationState.IDLE)
            }
        }
    }

    private fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        voiceProcessor.stop()
        _uiState.value = _uiState.value.copy(state = ConversationState.IDLE)
    }

    private suspend fun testTtsEcho(text: String) {
        val response = "J'ai compris : $text"
        _uiState.value = _uiState.value.copy(
            state = ConversationState.PROPOSING,
            lastBotResponse = response
        )
        voiceProcessor.speak(response)
        Log.d(TAG, "Réponse TTS : '$response'")
        _uiState.value = _uiState.value.copy(state = ConversationState.IDLE)
    }

    override fun onCleared() {
        super.onCleared()
        listenJob?.cancel()
        voiceProcessor.stop()
    }
}
