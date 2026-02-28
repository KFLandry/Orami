package com.orami.data.nlp

import java.text.Normalizer

/**
 * Utilitaires de normalisation du texte brut avant traitement NLP.
 *
 * Pipeline :
 *   1. Minuscules
 *   2. Suppression des accents (NFD → strip combining marks)
 *   3. Ponctuation → espace
 *   4. Suppression des caractères non alphanumériques résiduels
 *   5. Espaces multiples → espace unique
 */
object NormalizationUtils {

    /**
     * Normalise [text] pour la correspondance regex.
     * Le texte original doit être conservé séparément pour
     * l'extraction des noms propres (sensible à la casse).
     */
    fun normalize(text: String): String = text
        .lowercase()
        .removeAccents()
        .replace(Regex("[',;!?]"), " ")
        .replace(Regex("[^a-z0-9\\s\\-]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /**
     * Vérifie si [candidate] (normalisé) contient [query] (normalisé).
     * Comparaison sans accents, sans casse, tolérante aux variations.
     *
     * Exemples :
     *   fuzzyContains("le petit bistrot", "bistrot") → true
     *   fuzzyContains("mcdonald s", "mcdo") → true (prefix match)
     *   fuzzyContains("pharmacie du centre", "centre") → true
     */
    fun fuzzyContains(candidate: String, query: String): Boolean {
        val normCandidate = normalize(candidate)
        val normQuery = normalize(query)
        if (normQuery.length < 2) return false
        return normCandidate.contains(normQuery)
            || normCandidate.split(" ").any { word -> word.startsWith(normQuery) }
            || normQuery.split(" ").all { token -> normCandidate.contains(token) }
    }

    private fun String.removeAccents(): String {
        val nfd = Normalizer.normalize(this, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}

