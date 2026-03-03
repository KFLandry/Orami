package com.orami.domain.model

/**
 * Mode de transport pour la navigation et les requêtes d'itinéraire.
 *
 * @param apiValue Valeur utilisée par Google Directions API et Maps URLs
 * @param navMode  Suffixe du scheme `google.navigation:` (&mode=X)
 */
enum class TravelMode(val apiValue: String, val navMode: String) {
    DRIVING("driving", "d"),
    WALKING("walking", "w"),
    BICYCLING("bicycling", "b"),
    TRANSIT("transit", "r");
}

