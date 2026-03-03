package com.orami.domain.repository

import com.orami.domain.model.RouteEstimate
import com.orami.domain.model.TravelMode

/**
 * Port d'abstraction pour le calcul d'itinéraires (Google Directions API).
 *
 * Responsabilité : estimations de durée/distance pour un trajet donné.
 * Distinct de [PlacesRepository] qui gère la recherche de lieux.
 *
 * Implémentation : GoogleDirectionsRepository (HTTP REST)
 */
interface DirectionsRepository {

    /**
     * Calcule l'estimation de trajet pour un mode donné.
     *
     * @param originLat         Latitude d'origine
     * @param originLng         Longitude d'origine
     * @param destLat           Latitude de destination
     * @param destLng           Longitude de destination
     * @param mode              Mode de transport
     * @param departureTimeEpoch Heure de départ en epoch seconds — null = maintenant
     * @return Estimation (durée, distance, résumé)
     */
    suspend fun getRouteEstimate(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: TravelMode,
        departureTimeEpoch: Long? = null
    ): RouteEstimate

    /**
     * Calcule les estimations pour tous les modes de transport disponibles.
     * Utile pour comparer et suggérer le plus rapide.
     *
     * @return Liste d'estimations, une par mode ayant retourné un résultat.
     *         Peut contenir moins de 4 éléments si un mode n'est pas disponible.
     */
    suspend fun getAllRouteEstimates(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        departureTimeEpoch: Long? = null
    ): List<RouteEstimate>
}

