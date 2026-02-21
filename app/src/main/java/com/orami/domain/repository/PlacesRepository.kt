package com.orami.domain.repository

import com.orami.domain.model.Destination

/**
 * Port d'abstraction pour la recherche de lieux (Google Places API).
 *
 * Implémentation : GooglePlacesRepository (Places SDK)
 */
interface PlacesRepository {

    /**
     * Recherche les lieux à proximité par type.
     *
     * @param query Type de lieu ou requête textuelle (ex: "restaurant")
     * @param lat Latitude de la position courante
     * @param lng Longitude de la position courante
     * @param radius Rayon de recherche en mètres (défaut: 5000)
     * @return Liste de destinations triées par pertinence
     */
    suspend fun searchNearby(
        query: String,
        lat: Double,
        lng: Double,
        radius: Int = 5000
    ): List<Destination>

    /**
     * Recherche textuelle libre (pour affinage / REFINE).
     *
     * @param query Requête textuelle (ex: "restaurant italien")
     * @param lat Latitude de la position courante (pour biais de proximité)
     * @param lng Longitude de la position courante
     * @return Liste de destinations triées par pertinence
     */
    suspend fun textSearch(
        query: String,
        lat: Double,
        lng: Double
    ): List<Destination>
}
