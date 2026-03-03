package com.orami.domain.model

/**
 * État observable de l'UI conversationnelle.
 *
 * **Projection read-only** dérivée de [ConversationSession].
 * Exposé par le ConversationViewModel via StateFlow,
 * consommé par les Composables (MainScreen, VoiceStateIndicator, ResultCard).
 *
 * Les champs « volatiles » (partialText, errorMessage) restent gérés
 * directement par le ViewModel car ils ne font pas partie du cycle métier.
 */
data class ConversationUiState(
    /** État courant de la machine à états */
    val state: ConversationState = ConversationState.IDLE,
    /** Résultats de la recherche Places à afficher */
    val results: List<Destination> = emptyList(),
    /** Texte partiel en cours de reconnaissance (STT intermédiaire) */
    val partialText: String = "",
    /** Dernier texte final reconnu de l'utilisateur */
    val lastUserText: String = "",
    /** Dernière réponse bot affichée */
    val lastBotResponse: String = "",
    /** Message d'erreur à afficher / prononcer */
    val errorMessage: String? = null,
    /** Dernier intent extrait par le NLP (debug / futur affichage UI) */
    val lastIntent: NavigationIntent? = null
)

/**
 * Projette une [ConversationSession] vers un [ConversationUiState].
 *
 * @param partialText    Texte STT partiel (géré par le ViewModel)
 * @param lastUserText   Dernier texte final de l'utilisateur
 * @param lastBotResponse Dernière réponse TTS du bot
 * @param errorMessage   Message d'erreur courant
 */
fun ConversationSession.toUiState(
    partialText: String = "",
    lastUserText: String = "",
    lastBotResponse: String = "",
    errorMessage: String? = null
): ConversationUiState = ConversationUiState(
    state           = this.state,
    results         = this.results,
    partialText     = partialText,
    lastUserText    = lastUserText,
    lastBotResponse = lastBotResponse,
    errorMessage    = errorMessage,
    lastIntent      = this.currentIntent
)

