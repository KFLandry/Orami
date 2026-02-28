package com.orami.domain.repository

import com.orami.domain.model.Destination
import com.orami.domain.model.NavigationIntent

/**
 * Port d'abstraction pour l'extraction d'intent (NLP).
 *
 * V1 : RegexNlpProcessor (keywords + regex, hors-ligne)
 * V2 : GeminiNlpProcessor (Nano on-device / Cloud fallback)
 *
 * Le changement d'implémentation se fait uniquement via le binding DI
 * dans NlpModule — zéro impact sur les UseCases.
 */
interface NlpProcessor {

    /**
     * @param text          texte brut utilisateur
     * @param previousIntent intent précédent (contexte du tour précédent)
     * @param proposedResults résultats actuellement proposés à l'utilisateur
     */
    suspend fun extractIntent(
        text: String,
        previousIntent: NavigationIntent? = null,
        proposedResults: List<Destination> = emptyList()
    ): NavigationIntent
}
