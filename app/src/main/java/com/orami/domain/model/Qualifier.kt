package com.orami.domain.model

/**
 * Qualificateurs de recherche pour affiner les résultats.
 */
enum class Qualifier {
    /** Le plus proche géographiquement */
    NEARBY,
    /** Le mieux noté */
    BEST_RATED,
    /** Le moins cher */
    CHEAPEST,
    /** Le plus populaire */
    MOST_POPULAR,
    /** Ouvert en ce moment */
    OPEN_NOW,
    /** Sélection par position ordinale ("le premier", "le deuxième") */
    ORDINAL
}
