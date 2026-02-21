package com.orami.domain.model

import java.time.Instant

/**
 * Un tour (échange) dans la conversation.
 *
 * Chaque tour représente soit un message utilisateur (transcription STT),
 * soit une réponse système (texte reformulé prononcé en TTS).
 */
data class ConversationTurn(
    /** Qui a produit ce message */
    val role: Role,
    /** Texte brut du message */
    val rawText: String,
    /** Horodatage du tour */
    val timestamp: Instant = Instant.now()
)
