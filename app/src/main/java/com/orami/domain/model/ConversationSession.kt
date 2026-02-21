package com.orami.domain.model

import java.time.Instant
import java.util.UUID

/**
 * Session conversationnelle complète.
 *
 * Agrège l'ensemble des tours de conversation, l'intent courant,
 * et la destination résolue. Représente le contexte vivant d'une
 * interaction utilisateur du début (IDLE) à la fin (NAVIGATING / CANCEL).
 */
data class ConversationSession(
    /** Identifiant unique de la session */
    val sessionId: UUID = UUID.randomUUID(),
    /** État courant de la machine à états */
    val state: ConversationState = ConversationState.IDLE,
    /** Historique ordonné des tours de conversation */
    val turns: List<ConversationTurn> = emptyList(),
    /** Intent actuellement en cours de résolution (null si pas encore extrait) */
    val currentIntent: NavigationIntent? = null,
    /** Destination résolue après recherche Places (null si pas encore trouvée) */
    val resolvedDestination: Destination? = null,
    /** Timestamp de création de la session */
    val startedAt: Instant = Instant.now(),
    /** Timestamp de la dernière activité (pour timeout) */
    val lastActivityAt: Instant = Instant.now()
) {
    /**
     * Ajoute un tour à la conversation et met à jour le timestamp d'activité.
     */
    fun addTurn(turn: ConversationTurn): ConversationSession = copy(
        turns = turns + turn,
        lastActivityAt = Instant.now()
    )

    /**
     * Met à jour l'intent courant (après extraction NLP ou affinage).
     */
    fun withIntent(intent: NavigationIntent): ConversationSession = copy(
        currentIntent = intent,
        lastActivityAt = Instant.now()
    )

    /**
     * Met à jour la destination résolue (après recherche Places).
     */
    fun withDestination(destination: Destination): ConversationSession = copy(
        resolvedDestination = destination,
        lastActivityAt = Instant.now()
    )

    /**
     * Transition vers un nouvel état.
     */
    fun transitionTo(newState: ConversationState): ConversationSession = copy(
        state = newState,
        lastActivityAt = Instant.now()
    )
}
