package com.orami.domain.model

/**
 * Actions possibles extraites de la requête utilisateur.
 */
enum class IntentAction {
    /** Recherche générique de lieu */
    SEARCH,
    /** Navigation directe vers un lieu */
    NAVIGATE,
    /** Confirmation d'une destination proposée */
    CONFIRM,
    /** Annulation de la conversation en cours */
    CANCEL,
    /** Affinage / modification de la recherche précédente */
    REFINE
}

