package com.orami.domain.model

import java.time.Instant
import java.util.UUID

/**
 * Session conversationnelle complète — **source de vérité métier**.
 *
 * Agrège l'ensemble des tours de conversation, l'intent courant,
 * les résultats proposés et la destination résolue.
 * Représente le contexte vivant d'une interaction utilisateur
 * du début (IDLE) à la fin (NAVIGATING / CANCEL).
 *
 * Le [ConversationUiState] est une projection read-only dérivée de cette session.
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
    /** Résultats Places proposés à l'utilisateur */
    val results: List<Destination> = emptyList(),
    /** Destination résolue après recherche Places (null si pas encore trouvée) */
    val resolvedDestination: Destination? = null,
    /** Timestamp de création de la session */
    val startedAt: Instant = Instant.now(),
    /** Timestamp de la dernière activité (pour timeout) */
    val lastActivityAt: Instant = Instant.now()
) {

    companion object {
        /** Timeout d'inactivité — au-delà, la session est considérée expirée */
        const val TIMEOUT_MS = 60_000L
        /** Nombre max de tours avant reset automatique (anti-boucle) */
        const val MAX_TURNS = 10
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Cycle de vie
    // ─────────────────────────────────────────────────────────────────────────

    /** La session est dans un état terminal (plus rien à hériter) */
    val isTerminal: Boolean
        get() = state == ConversationState.IDLE
                || state == ConversationState.NAVIGATING

    /** Le contexte est encore pertinent pour héritage NLP */
    val hasActiveContext: Boolean
        get() = !isTerminal && currentIntent != null

    /** La session a dépassé le timeout d'inactivité */
    fun isExpired(now: Instant = Instant.now()): Boolean =
        java.time.Duration.between(lastActivityAt, now).toMillis() > TIMEOUT_MS

    /** Nombre de tours excessif → probable boucle */
    val isTooLong: Boolean get() = turns.size >= MAX_TURNS

    /** La session doit être réinitialisée (expirée, trop longue, ou terminale) */
    fun shouldReset(now: Instant = Instant.now()): Boolean =
        isTerminal || isExpired(now) || isTooLong

    // ─────────────────────────────────────────────────────────────────────────
    // Mutations immuables
    // ─────────────────────────────────────────────────────────────────────────

    /** Ajoute un tour à la conversation et met à jour le timestamp d'activité. */
    fun addTurn(turn: ConversationTurn): ConversationSession = copy(
        turns = turns + turn,
        lastActivityAt = Instant.now()
    )

    /** Met à jour l'intent courant (après extraction NLP ou affinage). */
    fun withIntent(intent: NavigationIntent): ConversationSession = copy(
        currentIntent = intent,
        lastActivityAt = Instant.now()
    )

    /** Met à jour les résultats Places proposés. */
    fun withResults(newResults: List<Destination>): ConversationSession = copy(
        results = newResults,
        lastActivityAt = Instant.now()
    )

    /** Met à jour la destination résolue (après recherche Places). */
    fun withDestination(destination: Destination): ConversationSession = copy(
        resolvedDestination = destination,
        lastActivityAt = Instant.now()
    )

    /** Transition vers un nouvel état. */
    fun transitionTo(newState: ConversationState): ConversationSession = copy(
        state = newState,
        lastActivityAt = Instant.now()
    )

    /** Réinitialise la session → nouvelle session vierge. */
    fun reset(): ConversationSession = ConversationSession()
}
