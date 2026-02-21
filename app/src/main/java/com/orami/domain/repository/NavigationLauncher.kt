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
     * Lance la navigation vers la destination donnée.
     *
     * @param destination Lieu résolu avec coordonnées GPS
     */
    fun launch(destination: Destination)
}
