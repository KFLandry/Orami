package com.orami.data.nlp

import com.orami.domain.model.Destination
import com.orami.domain.model.IntentAction
import com.orami.domain.model.NavigationIntent
import com.orami.domain.model.Qualifier
import com.orami.domain.repository.NlpProcessor
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implémentation V1 du [NlpProcessor] basée sur des patterns Regex.
 *
 * Pipeline de traitement :
 *   1. Normalisation du texte brut ([NormalizationUtils])
 *   2. Détection de l'action ([IntentAction])
 *   3. Extraction du lieu (catégorie générique ou nom propre)
 *   4. Extraction du qualificateur ([Qualifier])
 *   5. Calcul du score de confiance
 *
 * Tous les patterns sont centralisés dans [NlpPatterns].
 * Seuil de confiance ≥ 0.8 → résultat direct.
 * Seuil < 0.8 → future délégation au GeminiNlpProcessor (V2).
 *
 * @see NlpPatterns
 * @see NormalizationUtils
 */
@Singleton
class RegexNlpProcessor @Inject constructor() : NlpProcessor {

    /**
     * Extrait un [NavigationIntent] structuré depuis le texte brut STT.
     *
     * @param text    Texte transcrit par le STT (texte brut, casse préservée)
     * @param context Intent précédent pour la résolution contextuelle (REFINE)
     */
    override suspend fun extractIntent(
        text: String,
        previousIntent: NavigationIntent?,
        proposedResults: List<Destination>
    ): NavigationIntent {
        val normalized = NormalizationUtils.normalize(text)

        // ── Annulation (prioritaire, quel que soit l'état) ──────────────
        if (NlpPatterns.CANCEL.any { it.containsMatchIn(normalized) }) {
            return NavigationIntent(action = IntentAction.CANCEL, confidence = 100f)
        }

        // ── Résolution contextuelle quand on est en PROPOSING ───────────
        if (previousIntent?.action in setOf(IntentAction.SEARCH, IntentAction.NAVIGATE) && proposedResults.isNotEmpty()) {
            resolveFromProposedResults(normalized, proposedResults)?.let { return it }
        }

        return extractFromScratch(text, normalized, previousIntent)
    }


    /**
     * Quand l'utilisateur répond à une proposition de résultats.
     * Gère : nom exact, ordinal ("le deuxième"), confirmation simple ("oui").
     */
    private fun resolveFromProposedResults(
        normalized: String,
        results: List<Destination>
    ): NavigationIntent? {

        // 1. Match par nom d'un résultat proposé
        val nameIndex = results.indexOfFirst { dest ->
            NormalizationUtils.fuzzyContains(dest.name, normalized)
                    || NormalizationUtils.fuzzyContains(normalized, dest.name)
        }
        if (nameIndex != -1) {
            return NavigationIntent(
                action = IntentAction.CONFIRM,
                query = results[nameIndex].name,
                selectedIndex = nameIndex,
                confidence = 0.90f
            )
        }

        // 2. Match par ordinal ("le deuxième", "le dernier")
        for ((pattern, index) in NlpPatterns.ORDINAL_INDEX) {
            if (pattern.containsMatchIn(normalized)) {
                val resolved = if (index == -1) results.size - 1 else index
                if (resolved in results.indices) {
                    return NavigationIntent(
                        action = IntentAction.CONFIRM,
                        query = results.getOrNull(resolved)?.name,
                        selectedIndex = resolved,
                        confidence = 0.85f
                    )
                }
                // Ordinal hors limites → on laisse le ViewModel gérer l'erreur
                return NavigationIntent(
                    action = IntentAction.CONFIRM,
                    selectedIndex = resolved,
                    confidence = 0.85f
                )
            }
        }

        // 3. Confirmation simple ("oui", "ok", "vas-y") → premier résultat
        if (NlpPatterns.CONFIRM.any { it.containsMatchIn(normalized) }) {
            return NavigationIntent(
                action = IntentAction.CONFIRM,
                query = results.first().name,
                selectedIndex = 0,
                confidence = 0.80f
            )
        }

        // Pas de match contextuel → retourne null pour laisser l'extraction
        // classique tenter (peut-être une nouvelle recherche).
        return null
    }

    /**
     * Extraction classique sans contexte de résultats.
     * C'est ton extractIntent actuel pour SEARCH/NAVIGATE/REFINE.
     */
    private fun extractFromScratch(
        original: String,
        normalized: String,
        context: NavigationIntent?
    ): NavigationIntent {

        val action                   = detectAction(normalized)
        val (query, placeType)       = extractPlace(normalized, original)
        val qualifier                = extractQualifier(normalized)
        val ambiguous                = isAmbiguous(normalized)

        // En mode REFINE : hériter du placeType du contexte si non détecté
        val resolvedQuery     = query     ?: context?.query?.takeIf { action == IntentAction.REFINE }
        val resolvedPlaceType = placeType ?: context?.placeType?.takeIf { action == IntentAction.REFINE }
        val resolvedQualifier = qualifier ?: context?.qualifier?.takeIf { action == IntentAction.REFINE }

        val confidence = calculateConfidence(
            actionMatched  = action != null,
            placeExtracted = resolvedQuery != null || resolvedPlaceType != null,
            qualifierFound = resolvedQualifier != null,
            ambiguous      = ambiguous,
            placeLength    = resolvedQuery?.length ?: 0
        )

        return NavigationIntent(
            action     = action ?: IntentAction.SEARCH,
            query      = resolvedQuery,
            placeType  = resolvedPlaceType,
            qualifier  = resolvedQualifier,
            confidence = confidence
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Détection de l'action
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Retourne l'[IntentAction] la plus prioritaire détectée dans [normalized].
     * Priorité : CANCEL > CONFIRM > REFINE > NAVIGATE > SEARCH
     * (les actions de contrôle priment sur les actions de recherche)
     */
    private fun detectAction(normalized: String): IntentAction? = when {
        NlpPatterns.CANCEL.any   { it.containsMatchIn(normalized) } -> IntentAction.CANCEL
        NlpPatterns.CONFIRM.any  { it.containsMatchIn(normalized) } -> IntentAction.CONFIRM
        NlpPatterns.REFINE.any   { it.containsMatchIn(normalized) } -> IntentAction.REFINE
        NlpPatterns.NAVIGATE.any { it.containsMatchIn(normalized) } -> IntentAction.NAVIGATE
        NlpPatterns.SEARCH.any   { it.containsMatchIn(normalized) } -> IntentAction.SEARCH
        else                                                         -> null
    }

    /**
     * Retourne true si plusieurs types d'actions de recherche sont détectés
     * simultanément dans [normalized] (signal d'ambiguïté → pénalité confiance).
     */
    private fun isAmbiguous(normalized: String): Boolean {
        var count = 0
        if (NlpPatterns.SEARCH.any   { it.containsMatchIn(normalized) }) count++
        if (NlpPatterns.NAVIGATE.any { it.containsMatchIn(normalized) }) count++
        if (NlpPatterns.REFINE.any   { it.containsMatchIn(normalized) }) count++
        return count > 1
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Extraction du lieu
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Extrait le lieu sous la forme (query, placeType).
     *
     * Stratégie :
     *   1. Catégorie générique dans [NlpPatterns.PLACE_CATEGORIES] (texte normalisé)
     *      → query = mot-clé détecté, placeType = type Places API
     *   2. Nom propre dans [original] via [NlpPatterns.PROPER_NAME]
     *      → query = nom propre, placeType = null (inconnu)
     *   3. Aucun résultat → (null, null)
     */
    private fun extractPlace(normalized: String, original: String): Pair<String?, String?> {
        // 1. Catégorie générique
        for ((pattern, placeType) in NlpPatterns.PLACE_CATEGORIES) {
            val match = pattern.find(normalized) ?: continue
            return Pair(match.value, placeType)
        }

        // 2. Nom propre (texte original pour conserver les majuscules)
        NlpPatterns.PROPER_NAME.find(original)?.let { match ->
            val candidate = match.value.trim()
            if (candidate !in NlpPatterns.PROPER_NAME_BANWORDS && candidate.length >= 3) {
                return Pair(candidate, null)
            }
        }

        return Pair(null, null)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Extraction du qualificateur
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Retourne le premier [Qualifier] détecté dans [normalized],
     * selon l'ordre de priorité de [NlpPatterns.QUALIFIERS].
     */
    private fun extractQualifier(normalized: String): Qualifier? {
        for ((pattern, qualifier) in NlpPatterns.QUALIFIERS) {
            if (pattern.containsMatchIn(normalized)) return qualifier
        }
        return null
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Score de confiance
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Calcule un score de confiance entre 0.0 et 1.0.
     *
     * Contributions :
     * +0.4  action détectée
     * +0.3  lieu extrait
     * +0.2  qualificateur présent
     * −0.3  ambiguïté (plusieurs actions détectées)
     * −0.1  lieu extrait mais très court (< 3 chars, probablement bruit)
     *
     * Seuil de décision : ≥ 0.8 → résultat direct | < 0.8 → fallback IA (V2)
     */
    private fun calculateConfidence(
        actionMatched: Boolean,
        placeExtracted: Boolean,
        qualifierFound: Boolean,
        ambiguous: Boolean,
        placeLength: Int
    ): Float {
        var score = 0.0f
        if (actionMatched)                         score += 0.4f
        if (placeExtracted)                        score += 0.3f
        if (qualifierFound)                        score += 0.2f
        if (ambiguous)                             score -= 0.3f
        if (placeExtracted && placeLength < 3)     score -= 0.1f
        return score.coerceIn(0.0f, 1.0f)
    }
}

