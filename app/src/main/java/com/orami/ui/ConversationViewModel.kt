package com.orami.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orami.data.voice.VoiceException
import com.orami.domain.model.ConversationSession
import com.orami.domain.model.ConversationState
import com.orami.domain.model.ConversationTurn
import com.orami.domain.model.ConversationUiState
import com.orami.domain.model.Destination
import com.orami.domain.model.IntentAction
import com.orami.domain.model.NavigationIntent
import com.orami.domain.model.Role
import com.orami.domain.model.TravelMode
import com.orami.domain.model.UserPreferences
import com.orami.domain.model.toUiState
import com.orami.domain.repository.DirectionsRepository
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
    private val directionsRepository: DirectionsRepository,
    private val locationProvider: LocationProvider,
    private val navigationLauncher: NavigationLauncher,
    private val formatResponse: FormatResponseUseCase,
    private val userPreferences: UserPreferences
) : ViewModel() {

    // ─────────────────────────────────────────────────────────────────────────
    // Source de vérité : ConversationSession
    // ─────────────────────────────────────────────────────────────────────────

    private var session = ConversationSession()

    /** Champs volatiles (pas dans la session métier) */
    private var partialText: String = ""
    private var lastUserText: String = ""
    private var lastBotResponse: String = ""
    private var errorMessage: String? = null

    private val _uiState = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    private var listenJob: Job? = null

    /** Projette la session + champs volatiles → UI state */
    private fun emitUiState() {
        _uiState.value = session.toUiState(
            partialText     = partialText,
            lastUserText    = lastUserText,
            lastBotResponse = lastBotResponse,
            errorMessage    = errorMessage
        )
    }

    /** Met à jour la session et projette automatiquement vers l'UI */
    private fun updateSession(transform: ConversationSession.() -> ConversationSession) {
        session = session.transform()
        emitUiState()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Reset automatique
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Vérifie si la session doit être réinitialisée avant une nouvelle interaction.
     * Appelé au début de chaque écoute.
     */
    private fun ensureFreshSession() {
        if (session.shouldReset()) {
            Log.d(TAG, "Session reset (terminal=${session.isTerminal}, " +
                    "expired=${session.isExpired()}, tooLong=${session.isTooLong})")
            session = ConversationSession()
            partialText = ""
            lastUserText = ""
            lastBotResponse = ""
            errorMessage = null
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Écoute vocale
    // ─────────────────────────────────────────────────────────────────────────

    fun onMicClick() {
        val current = session.state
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
            ensureFreshSession()

            var lastText = ""

            voiceProcessor.listen()
                .onStart {
                    errorMessage = null
                    partialText = ""
                    updateSession { transitionTo(ConversationState.LISTENING) }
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
                    errorMessage = msg
                    updateSession { transitionTo(ConversationState.ERROR) }
                    voiceProcessor.speak(msg)
                }
                .collect { text ->
                    lastText = text
                    partialText = text
                    emitUiState()
                }

            if (lastText.isNotBlank()) {
                Log.d(TAG, "Utilisateur : '$lastText'")
                lastUserText = lastText
                partialText = ""
                updateSession {
                    addTurn(ConversationTurn(role = Role.USER, rawText = lastText))
                        .transitionTo(ConversationState.EXTRACTING)
                }
                processIntent(lastText)
            } else if (session.state != ConversationState.ERROR) {
                updateSession { transitionTo(ConversationState.IDLE) }
            }
        }
    }

    private fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        voiceProcessor.stop()
        updateSession { transitionTo(ConversationState.IDLE) }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Pipeline principal
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun processIntent(text: String) {
        // Le NLP reçoit le contexte vivant de la session
        val intent = nlpProcessor.extractIntent(
            text            = text,
            previousIntent  = session.currentIntent.takeIf { session.hasActiveContext },
            proposedResults = session.results
        )

        Log.d(TAG, "Intent: action=${intent.action} query=${intent.query} " +
                "travelMode=${intent.travelMode} selectedIndex=${intent.selectedIndex} " +
                "confidence=${"%.2f".format(intent.confidence)}")

        updateSession { withIntent(intent) }

        when (intent.action) {
            IntentAction.SEARCH   -> handleSearch(intent)
            IntentAction.NAVIGATE -> handleNavigate(intent)
            IntentAction.REFINE   -> handleRefine(intent)
            IntentAction.CONFIRM  -> handleConfirm(intent)
            IntentAction.CANCEL   -> handleCancel()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SEARCH : requête informationnelle (durée/distance, sans navigation)
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleSearch(intent: NavigationIntent) {
        val query = intent.query ?: intent.placeType
        if (query == null) {
            speak(formatResponse.askForPlace(), ConversationState.CLARIFYING)
            return
        }

        // Le mode de transport est toujours présent grâce aux défauts
        // appliqués dans RegexNlpProcessor.applyDefaults().
        // Fallback défensif vers userPreferences.defaultTravelMode.
        val travelMode = intent.travelMode ?: userPreferences.defaultTravelMode

        updateSession { transitionTo(ConversationState.SEARCHING) }

        try {
            val (lat, lng) = locationProvider.getCurrentLocation()

            val results = if (intent.placeType != null) {
                placesRepository.searchNearby(query = intent.placeType, lat = lat, lng = lng)
            } else {
                placesRepository.textSearch(query = query, lat = lat, lng = lng)
            }

            if (results.isEmpty()) {
                speak(formatResponse.noResults(query), ConversationState.IDLE)
                return
            }

            val destination = results.first()
            updateSession { withResults(results).withDestination(destination) }

            val allEstimates = directionsRepository.getAllRouteEstimates(
                originLat = lat, originLng = lng,
                destLat = destination.lat, destLng = destination.lng
            )

            val requestedEstimate = allEstimates.find { it.mode == travelMode }
            val fastestEstimate = allEstimates.minByOrNull { it.durationSeconds }

            if (requestedEstimate == null) {
                speak(formatResponse.routeInfoUnavailable(travelMode, destination), ConversationState.PROPOSING)
                return
            }

            val response = formatResponse.routeInfoResult(
                destination = destination,
                requested = requestedEstimate,
                fastest = fastestEstimate?.takeIf { it.mode != requestedEstimate.mode }
            )

            speak(response, ConversationState.PROPOSING)

        } catch (e: Exception) {
            Log.e(TAG, "Erreur route info", e)
            val msg = if (isNetworkError(e)) formatResponse.networkError()
                      else formatResponse.genericError()
            speak(msg, ConversationState.ERROR)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // NAVIGATE : lancer une navigation (flow existant)
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleNavigate(intent: NavigationIntent) {
        searchPlaces(intent)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Recherche Places
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun searchPlaces(intent: NavigationIntent) {
        val query = intent.query ?: intent.placeType
        if (query == null) {
            speak(formatResponse.askForPlace(), ConversationState.CLARIFYING)
            return
        }

        updateSession { transitionTo(ConversationState.SEARCHING) }

        try {
            val (lat, lng) = locationProvider.getCurrentLocation()
            Log.d(TAG, "Position : lat=$lat lng=$lng")

            val results = if (intent.placeType != null) {
                placesRepository.searchNearby(query = intent.placeType, lat = lat, lng = lng)
            } else {
                placesRepository.textSearch(query = query, lat = lat, lng = lng)
            }

            Log.d(TAG, "Places : ${results.size} résultats pour '$query'")
            updateSession { withResults(results) }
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
        val response = if (results.size == 1) formatResponse.singleResult(results.first())
                       else formatResponse.multipleResults(results)
        speak(response, ConversationState.PROPOSING)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONFIRM : sélection d'un résultat → navigation
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleConfirm(intent: NavigationIntent) {
        val results = session.results

        if (results.isEmpty()) {
            speak(formatResponse.noDestinationSelected(), ConversationState.IDLE)
            return
        }

        val index = intent.selectedIndex
        if (index == null) {
            speak(formatResponse.askToChoose(), ConversationState.PROPOSING)
            return
        }

        if (index !in results.indices) {
            speak(formatResponse.ordinalOutOfRange(results.size), ConversationState.PROPOSING)
            return
        }

        // Résoudre le mode : intent courant > intent session > défaut utilisateur
        val travelMode = intent.travelMode
            ?: session.currentIntent?.travelMode
            ?: userPreferences.defaultTravelMode

        launchNavigation(results[index], isOrdinal = (index != 0), travelMode = travelMode)
    }

    private suspend fun launchNavigation(
        destination: Destination,
        isOrdinal: Boolean,
        travelMode: TravelMode
    ) {
        val response = if (isOrdinal) formatResponse.ordinalSelected(destination)
                       else formatResponse.navigationStarted(destination)

        speak(response, ConversationState.NAVIGATING)

        val (originLat, originLng) = locationProvider.getCurrentLocation()
        navigationLauncher.launch(destination, originLat, originLng, travelMode)
        Log.d(TAG, "Navigation lancée → ${destination.name} mode=${travelMode.apiValue} " +
                "depuis ($originLat,$originLng)")

        // État terminal → la session sera reset au prochain onMicClick
        updateSession {
            withDestination(destination).transitionTo(ConversationState.NAVIGATING)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // REFINE : affinage de la recherche
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleRefine(intent: NavigationIntent) {
        val query = intent.query ?: intent.placeType
            ?: session.currentIntent?.query
            ?: session.currentIntent?.placeType

        if (query == null) {
            speak(formatResponse.askForPlace(), ConversationState.CLARIFYING)
            return
        }

        updateSession { transitionTo(ConversationState.REFINING) }
        speak(formatResponse.refining(query), ConversationState.REFINING)
        searchPlaces(intent)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CANCEL : annulation → reset immédiat
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun handleCancel() {
        speak(formatResponse.cancelled(), ConversationState.IDLE)
        // Reset immédiat (IDLE = terminal, sera nettoyé au prochain onMicClick)
        session = session.reset()
        emitUiState()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun speak(text: String, nextState: ConversationState) {
        lastBotResponse = text
        updateSession {
            addTurn(ConversationTurn(role = Role.SYSTEM, rawText = text))
                .transitionTo(nextState)
        }
        voiceProcessor.speak(text)
        Log.d(TAG, "TTS : '$text'")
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
