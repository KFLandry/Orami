package com.orami.domain.repository

import com.orami.domain.model.Destination
import com.orami.domain.model.TravelMode

/**
 * Port d'abstraction pour le lancement de la navigation.
 *
 * Implémentation : IntentNavigationLauncher
 *   - Intent google.navigation: si Google Maps installé
 *   - Fallback URL web maps.google.com sinon
 */
interface NavigationLauncher {

    /**
     * Lance la navigation directement (sans écran de confirmation Maps).
     *
     * @param destination  Lieu résolu avec coordonnées GPS
     * @param originLat    Latitude du point de départ (position GPS courante)
     * @param originLng    Longitude du point de départ (position GPS courante)
     * @param travelMode   Mode de transport (défaut: DRIVING)
     */
    fun launch(
        destination: Destination,
        originLat: Double,
        originLng: Double,
        travelMode: TravelMode = TravelMode.DRIVING
    )
}
