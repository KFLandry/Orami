package com.orami.domain.model

/**
 * Valeurs par défaut de l'application.
 *
 * Centralisé ici pour être facilement modifiable / injectable.
 * À terme, ces valeurs pourront venir de DataStore ou SharedPreferences.
 *
 * Principe : quand le NLP ne détecte ni mode de transport ni heure de départ
 * dans la requête utilisateur, ces défauts sont appliqués silencieusement.
 * L'utilisateur peut toujours les overrider explicitement ("en voiture", "à 8h").
 */
data class UserPreferences(
    /** Mode de transport utilisé quand l'utilisateur ne le précise pas */
    val defaultTravelMode: TravelMode = TravelMode.TRANSIT,

    /** Heure de départ par défaut — "maintenant" si non précisé */
    val defaultDepartureTime: String = "maintenant",

    /** Seuil de confiance en dessous duquel on demande une clarification */
    val confidenceThreshold: Float = 0.4f
)

