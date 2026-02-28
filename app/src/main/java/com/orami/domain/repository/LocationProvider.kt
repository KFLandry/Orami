package com.orami.domain.repository

/**
 * Port d'abstraction pour la position GPS courante.
 *
 * Implémentation : [FusedLocationProvider]
 * Fallback : 11 rue Abélard, Lille (50.6292, 3.0573) si position indisponible
 */
interface LocationProvider {

    /**
     * Retourne la position courante sous forme (latitude, longitude).
     * Ne lève jamais d'exception — retourne le fallback en cas d'échec.
     */
    suspend fun getCurrentLocation(): Pair<Double, Double>
}

