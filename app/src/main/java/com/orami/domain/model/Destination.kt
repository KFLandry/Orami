package com.orami.domain.model

/**
 * Lieu résolu via Google Places API.
 *
 * Représente un résultat de recherche concret avec coordonnées GPS,
 * prêt à être utilisé pour lancer la navigation.
 */
data class Destination(
    /** Identifiant unique Google Places */
    val placeId: String,
    /** Nom affiché du lieu (ex : "Le Bistrot") */
    val name: String,
    /** Adresse formatée */
    val address: String,
    /** Latitude */
    val lat: Double,
    /** Longitude */
    val lng: Double,
    /** Note moyenne (ex: 4.5) — null si non disponible */
    val rating: Double? = null,
    /** Distance depuis la position de l'utilisateur en mètres — null si non calculée */
    val distance: Double? = null,
)
