package com.orami.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Port d'abstraction pour le traitement vocal (STT + TTS).
 *
 * V1 : AndroidVoiceProcessor (SpeechRecognizer + TextToSpeech)
 * V2 : GeminiVoiceProcessor (streaming bidirectionnel)
 *
 * Le changement d'implémentation se fait uniquement via le binding DI
 * dans VoiceModule — zéro impact sur les UseCases.
 */
interface VoiceProcessor {

    /**
     * Démarre l'écoute STT et retourne un Flow de résultats partiels/finaux.
     * Le Flow émet des résultats intermédiaires puis le résultat final.
     * Se termine automatiquement après silence ou timeout.
     */
    fun listen(): Flow<String>

    /**
     * Prononce le texte donné via TTS.
     * Suspend jusqu'à la fin de la synthèse vocale.
     *
     * @param text Texte à prononcer en français
     */
    suspend fun speak(text: String)

    /**
     * Arrête toute opération en cours (écoute ou synthèse).
     */
    fun stop()
}
