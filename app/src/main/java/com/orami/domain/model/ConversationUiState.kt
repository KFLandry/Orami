package com.orami.domain.model

/**
 * État observable de l'UI conversationnelle.
 *
 * Exposé par le ConversationViewModel via StateFlow,
 * consommé par les Composables (MainScreen, VoiceStateIndicator, ResultCard).
 */
data class ConversationUiState(
    /** État courant de la machine à états */
    val state: ConversationState = ConversationState.IDLE,
    /** Dernière requête textuelle de l'utilisateur (transcription STT) */
    val currentQuery: String? = null,
    /** Résultats de la recherche Places à afficher */
    val results: List<Destination> = emptyList(),
    /** Dernière réponse vocale du système (texte prononcé en TTS) */
    val spokenResponse: String? = null,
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
