package com.orami.domain.model

/**
 * Intent de navigation extrait par le NLP à partir de la requête utilisateur.
 *
 * Exemples :
 * - "Emmène-moi au resto le plus proche"
 *   → NavigationIntent(NAVIGATE, "restaurant", "restaurant", NEARBY, 0.7f)
 * - "Non, plutôt un italien"
 *   → NavigationIntent(REFINE, "restaurant italien", "restaurant", NEARBY, 0.8f)
 */
data class NavigationIntent(
    /** Action déduite de la phrase (SEARCH, NAVIGATE, CONFIRM, CANCEL, REFINE) */
    val action: IntentAction,
    /** Requête brute / texte du lieu recherché */
    val query: String? = null,
    /** Type de lieu normalisé pour Places API (ex: "restaurant", "pharmacy") */
    val placeType: String? = null,
    /** Qualificateur de tri/filtre */
    val qualifier: Qualifier? = null,
    /** Score de confiance de l'extraction [0.0, 1.0] */
    val confidence: Float,
    /** Index 0-based du resultat selectionné dans la liste des résultats */
    val selectedIndex: Int? = null
)
