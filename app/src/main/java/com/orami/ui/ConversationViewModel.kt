package com.orami.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orami.data.voice.VoiceException
import com.orami.domain.model.ConversationState
import com.orami.domain.model.ConversationUiState
import com.orami.domain.model.Destination
import com.orami.domain.model.IntentAction
import com.orami.domain.model.NavigationIntent
import com.orami.domain.repository.LocationProvider
import com.orami.domain.repository.NavigationLauncher
import com.orami.domain.repository.NlpProcessor
import com.orami.domain.repository.PlacesRepository
import com.orami.domain.repository.VoiceProcessor
import com.orami.domain.usecase.FormatResponseUseCase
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
    private val voiceProcessor: VoiceProcessor,
    private val nlpProcessor: NlpProcessor,
    private val placesRepository: PlacesRepository,
    private val locationProvider: LocationProvider,
    private val navigationLauncher: NavigationLauncher,
    private val formatResponse: FormatResponseUseCase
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
                        state        = ConversationState.LISTENING,
                        partialText  = "",
                        errorMessage = null
                    )
                }
                .catch { e ->
                    Log.e(TAG, "Erreur écoute", e)
                    val msg = when {
                        e is VoiceException && e.message?.contains("timeout", ignoreCase = true) == true ->
                            formatResponse.sttTimeout()
                        e is VoiceException ->
                            formatResponse.sttNoMatch()
                        else ->
                            formatResponse.genericError()
                    }
                    _uiState.value = _uiState.value.copy(
                        state        = ConversationState.ERROR,
                        errorMessage = msg
                    )
                    voiceProcessor.speak(msg)
                }
                .collect { text ->
                    lastText = text
                    _uiState.value = _uiState.value.copy(partialText = text)
                }

            if (lastText.isNotBlank()) {
                Log.d(TAG, "Utilisateur : '$lastText'")
                _uiState.value = _uiState.value.copy(
                    state        = ConversationState.EXTRACTING,
                    lastUserText = lastText
                )
                processIntent(lastText)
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

    // ─────────────────────────────────────────────────────────────────────────
    // Pipeline principal : état UI → court-circuit OU NLP normal
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun processIntent(text: String) {
        val intent = nlpProcessor.extractIntent(
            text = text,
            previousIntent = _uiState.value.lastIntent,
            proposedResults = _uiState.value.results
        )

        Log.d(TAG, "Intent: action=${intent.action} query=${intent.query} " +
                "selectedIndex=${intent.selectedIndex} confidence=${"%.2f".format(intent.confidence)}")

        _uiState.value = _uiState.value.copy(lastIntent = intent)

        when (intent.action) {
            IntentAction.SEARCH, IntentAction.NAVIGATE -> searchPlaces(intent)
            IntentAction.REFINE   -> handleRefine(intent)
            IntentAction.CONFIRM  -> handleConfirm(intent)
            IntentAction.CANCEL   -> handleCancel()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Recherche Places (GPS réel)
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun searchPlaces(intent: NavigationIntent) {
        val query = intent.query ?: intent.placeType
        if (query == null) {
            speak(formatResponse.askForPlace(), ConversationState.CLARIFYING)
            return
        }

        _uiState.value = _uiState.value.copy(state = ConversationState.SEARCHING)

        try {
            val (lat, lng) = locationProvider.getCurrentLocation()
            Log.d(TAG, "Position : lat=$lat lng=$lng")

            val results = if (intent.placeType != null) {
                placesRepository.searchNearby(query = intent.placeType, lat = lat, lng = lng)
            } else {
                placesRepository.textSearch(query = query, lat = lat, lng = lng)
            }

            Log.d(TAG, "Places : ${results.size} résultats pour '$query'")
            handlePlacesResults(results, query)

        } catch (e: Exception) {
            Log.e(TAG, "Erreur Places API", e)
            val msg = if (isNetworkError(e)) formatResponse.networkError()
                      else formatResponse.genericError()
            speak(msg, ConversationState.ERROR)
        }
    }

    private suspend fun handlePlacesResults(results: List<Destination>, query: String) {
        if (results.isEmpty()) {
            speak(formatResponse.noResults(query), ConversationState.IDLE)
            return
        }
        _uiState.value = _uiState.value.copy(
            state   = ConversationState.PROPOSING,
            results = results
        )
        val response = if (results.size == 1) formatResponse.singleResult(results.first())
                       else formatResponse.multipleResults(results)
        speak(response, ConversationState.PROPOSING)
    }

    private suspend fun handleConfirm(intent: NavigationIntent) {
        val results = _uiState.value.results

        if (results.isEmpty()) {
            speak(formatResponse.noDestinationSelected(), ConversationState.IDLE)
            return
        }

        val index = intent.selectedIndex
        if (index == null) {
            // NLP n'a pas pu résoudre → demander de préciser
            speak(formatResponse.askToChoose(), ConversationState.PROPOSING)
            return
        }

        if (index !in results.indices) {
            speak(formatResponse.ordinalOutOfRange(results.size), ConversationState.PROPOSING)
            return
        }

        launchNavigation(results[index], isOrdinal = (intent.selectedIndex != 0)
        )
    }

    private suspend fun launchNavigation(destination: Destination, isOrdinal: Boolean) {
        val response = if (isOrdinal) formatResponse.ordinalSelected(destination)
                       else formatResponse.navigationStarted(destination)

        speak(response, ConversationState.NAVIGATING)

        val (originLat, originLng) = locationProvider.getCurrentLocation()
        navigationLauncher.launch(destination, originLat, originLng)
        Log.d(TAG, "Navigation lancée → ${destination.name} depuis ($originLat,$originLng)")

        _uiState.value = _uiState.value.copy(
            results    = emptyList(),
            lastIntent = null
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Affinage (REFINE)
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleRefine(intent: NavigationIntent) {
        val query = intent.query ?: intent.placeType
            ?: _uiState.value.lastIntent?.query
            ?: _uiState.value.lastIntent?.placeType

        if (query == null) {
            speak(formatResponse.askForPlace(), ConversationState.CLARIFYING)
            return
        }

        _uiState.value = _uiState.value.copy(state = ConversationState.REFINING)
        speak(formatResponse.refining(query), ConversationState.REFINING)
        searchPlaces(intent)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Annulation
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleCancel() {
        _uiState.value = _uiState.value.copy(
            results    = emptyList(),
            lastIntent = null
        )
        speak(formatResponse.cancelled(), ConversationState.IDLE)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun speak(text: String, nextState: ConversationState) {
        _uiState.value = _uiState.value.copy(lastBotResponse = text)
        voiceProcessor.speak(text)
        Log.d(TAG, "TTS : '$text'")
        _uiState.value = _uiState.value.copy(state = nextState)
    }

    private fun isNetworkError(e: Exception): Boolean =
        e is java.net.UnknownHostException ||
        e is java.net.SocketTimeoutException ||
        e is java.io.IOException

    override fun onCleared() {
        super.onCleared()
        listenJob?.cancel()
        voiceProcessor.stop()
    }
}
