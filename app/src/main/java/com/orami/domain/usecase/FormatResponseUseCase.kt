package com.orami.domain.usecase

import com.orami.domain.model.Destination
import com.orami.domain.model.RouteEstimate
import com.orami.domain.model.TravelMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Génère les réponses vocales en français naturel selon le contexte.
 *
 * Centralise tous les templates de réponse pour :
 * - Garder le ViewModel sans logique de présentation
 * - Faciliter l'évolution vers un générateur Gemini (V2)
 * - Permettre les tests unitaires sur les formulations
 */
@Singleton
class FormatResponseUseCase @Inject constructor() {

    // ─────────────────────────────────────────────────────────────────────────
    // Résultats Places
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Formule la réponse quand un seul résultat est trouvé.
     * "J'ai trouvé Le Bistrot, au 12 rue de la Paix. Voulez-vous y aller ?"
     */
    fun singleResult(destination: Destination): String {
        val distance = destination.distance
            ?.let { formatDistance(it) }
            ?.let { ", à $it" } ?: ""
        return "J'ai trouvé ${destination.name}$distance. " +
               "${destination.address}. Voulez-vous y aller ?"
    }

    /**
     * Formule la réponse quand plusieurs résultats sont disponibles.
     * "J'ai trouvé 5 résultats. Les premiers sont : 1 : …, 2 : …, 3 : …
     *  Dites le numéro ou précisez votre choix."
     */
    fun multipleResults(results: List<Destination>): String {
        val top = results
            .mapIndexed { index, dest -> "${index + 1} : ${dest.name}" }
            .joinToString(", ")
        return "J'ai trouvé ${results.size} résultats. " +
               "Les premiers sont : $top. " +
               "Dites le numéro ou précisez votre choix."
    }

    /**
     * Formule la réponse quand aucun résultat n'est trouvé.
     */
    fun noResults(query: String): String =
        "Désolé, je n'ai trouvé aucun résultat pour $query près de vous. " +
        "Voulez-vous élargir la recherche ?"

    // ─────────────────────────────────────────────────────────────────────────
    // Navigation
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Confirmation avant lancement de Maps.
     */
    fun navigationStarted(destination: Destination): String =
        "C'est parti ! Navigation lancée vers ${destination.name}. " +
        "Bonne route !"

    /**
     * Aucune destination sélectionnée au moment de la confirmation.
     */
    fun noDestinationSelected(): String =
        "Il n'y a pas de destination sélectionnée. " +
        "Dites-moi où vous voulez aller."

    // ─────────────────────────────────────────────────────────────────────────
    // Clarification / Affinage
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Lieu non détecté dans la phrase → demande de précision.
     */
    fun askForPlace(): String =
        "Je n'ai pas compris le lieu. Où souhaitez-vous aller ?"

    /**
     * L'utilisateur a répondu en PROPOSING mais rien ne matche les résultats.
     */
    fun askToChoose(): String =
        "Je n'ai pas compris votre choix. Dites le nom ou le numéro du lieu qui vous intéresse."

    /**
     * Réponse pour une demande d'affinage.
     */
    fun refining(query: String): String =
        "Je relance la recherche pour $query."

    // ─────────────────────────────────────────────────────────────────────────
    // Annulation / Erreurs
    // ─────────────────────────────────────────────────────────────────────────

    fun cancelled(): String =
        "D'accord, annulation. Dites-moi quand vous êtes prêt."

    fun networkError(): String =
        "Impossible de contacter le serveur. Vérifiez votre connexion et réessayez."

    fun genericError(): String =
        "Désolé, une erreur est survenue. Veuillez réessayer."

    fun sttNoMatch(): String =
        "Je n'ai pas bien compris. Pouvez-vous répéter ?"

    fun sttTimeout(): String =
        "Je n'ai rien entendu. Appuyez sur le micro et réessayez."

    // ─────────────────────────────────────────────────────────────────────────
    // Sélection ordinale
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Confirmation de la sélection par numéro.
     */
    fun ordinalSelected(destination: Destination): String =
        "Vous avez choisi ${destination.name}. Navigation lancée. Bonne route !"

    fun ordinalOutOfRange(max: Int): String =
        "Il n'y a que $max résultats. Dites un numéro entre 1 et $max."

    // ─────────────────────────────────────────────────────────────────────────
    // Info trajet (SEARCH informationnelle)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Demande le mode de transport quand il manque pour une question info.
     */
    fun askForTravelMode(): String =
        "Par quel moyen de transport ? En voiture, à pied, en vélo ou en transport en commun ?"

    /**
     * Réponse quand l'estimation pour le mode demandé est indisponible.
     */
    fun routeInfoUnavailable(mode: TravelMode, destination: Destination): String =
        "Désolé, je n'ai pas pu calculer l'itinéraire ${formatModeName(mode)} " +
        "vers ${destination.name}. Essayez un autre mode de transport."

    /**
     * Réponse informationnelle complète : durée pour le mode demandé
     * + suggestion du mode le plus rapide si différent.
     *
     * Exemples :
     * - "Pour aller à Bastille à pied, comptez environ 35 min pour 2.8 km."
     * - "Pour aller à Bastille à pied, comptez environ 35 min pour 2.8 km.
     *    Pour info, en voiture ce serait 12 min."
     */
    fun routeInfoResult(
        destination: Destination,
        requested: RouteEstimate,
        fastest: RouteEstimate?
    ): String {
        val base = "Pour aller à ${destination.name} ${formatModeName(requested.mode)}, " +
                   "comptez environ ${requested.formattedDuration} pour ${requested.formattedDistance}."

        val suggestion = if (fastest != null) {
            " Pour info, ${formatModeName(fastest.mode)} ce serait ${fastest.formattedDuration}."
        } else ""

        return base + suggestion
    }

    /**
     * Formule le nom du mode en français naturel.
     */
    private fun formatModeName(mode: TravelMode): String = when (mode) {
        TravelMode.DRIVING   -> "en voiture"
        TravelMode.WALKING   -> "à pied"
        TravelMode.BICYCLING -> "en vélo"
        TravelMode.TRANSIT   -> "en transport en commun"
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun formatDistance(meters: Double): String = when {
        meters < 1000 -> "${meters.toInt()} mètres"
        else          -> "${"%.1f".format(meters / 1000)} kilomètres"
    }
}

