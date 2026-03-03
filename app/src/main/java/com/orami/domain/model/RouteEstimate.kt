package com.orami.domain.model

/**
 * Estimation d'itinéraire pour un mode de transport donné.
 *
 * Retourné par le [DirectionsRepository] après appel à Google Directions API.
 */
data class RouteEstimate(
    /** Mode de transport utilisé pour cette estimation */
    val mode: TravelMode,
    /** Durée estimée du trajet en secondes */
    val durationSeconds: Long,
    /** Distance du trajet en mètres */
    val distanceMeters: Int,
    /** Résumé textuel de l'itinéraire (ex: "via A1") — null si indisponible */
    val summary: String? = null
) {
    /** Durée formatée lisible (ex: "35 min", "1h12") */
    val formattedDuration: String
        get() {
            val hours = durationSeconds / 3600
            val minutes = (durationSeconds % 3600) / 60
            return when {
                hours > 0 && minutes > 0 -> "${hours}h${"%02d".format(minutes)}"
                hours > 0                -> "${hours}h"
                else                     -> "$minutes min"
            }
        }

    /** Distance formatée lisible (ex: "800 mètres", "3.2 km") */
    val formattedDistance: String
        get() = when {
            distanceMeters < 1000 -> "$distanceMeters mètres"
            else                  -> "${"%.1f".format(distanceMeters / 1000.0)} km"
        }
}

