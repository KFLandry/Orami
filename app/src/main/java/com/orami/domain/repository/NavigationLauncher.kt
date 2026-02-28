package com.orami.domain.repository

import com.orami.domain.model.Destination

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
     */
    fun launch(destination: Destination, originLat: Double, originLng: Double)
}
