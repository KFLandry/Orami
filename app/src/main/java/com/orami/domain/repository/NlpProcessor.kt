package com.orami.domain.repository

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
     * Extrait un intent structuré à partir du texte brut de l'utilisateur.
     *
     * @param text Texte transcrit par le STT
     * @param context Contexte optionnel de la conversation (intent précédent)
     *                pour permettre l'affinage (REFINE) et la résolution contextuelle.
     * @return NavigationIntent avec action, query, placeType, qualifier et confiance
     */
    suspend fun extractIntent(
        text: String,
        context: NavigationIntent? = null
    ): NavigationIntent
}
