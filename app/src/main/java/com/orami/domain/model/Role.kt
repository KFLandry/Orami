package com.orami.domain.model

/**
 * Rôle d'un tour de conversation.
 */
enum class Role {
    /** Message de l'utilisateur (transcription STT) */
    USER,
    /** Réponse du système (reformulation TTS) */
    SYSTEM
}
