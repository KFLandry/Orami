package com.orami.domain.model

/**
 * États de la machine à états conversationnelle.
 *
 * Transitions principales :
 * IDLE → LISTENING → EXTRACTING → SEARCHING → PROPOSING → NAVIGATING
 * Branches : EXTRACTING → CLARIFYING (confiance < 0.5)
 *            PROPOSING → REFINING (affinage utilisateur)
 *            Tout état → ERROR
 *            "annule"/"stop" → IDLE (depuis tout état)
 */
enum class ConversationState {
    /** En attente — aucune interaction en cours */
    IDLE,
    /** Écoute active — STT en cours */
    LISTENING,
    /** Analyse de l'intent — NLP en cours de traitement */
    EXTRACTING,
    /** Appel Maps API en cours */
    SEARCHING,
    /** Présentation des résultats à l'utilisateur */
    PROPOSING,
    /** Demande de précision (confiance insuffisante) */
    CLARIFYING,
    /** Affinage de la recherche suite à une modification utilisateur */
    REFINING,
    /** Navigation lancée vers Google Maps */
    NAVIGATING,
    /** Erreur récupérable (STT fail, réseau, etc.) */
    ERROR
}
