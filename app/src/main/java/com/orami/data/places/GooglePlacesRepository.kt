package com.orami.data.places

import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.api.net.SearchByTextRequest
import com.orami.domain.model.Destination
import com.orami.domain.repository.PlacesRepository
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "OramiPlaces"

/** Champs Places renvoyés par l'API — facturation au champ, on reste minimaliste */
private val PLACE_FIELDS = listOf(
    Place.Field.ID,
    Place.Field.DISPLAY_NAME,
    Place.Field.FORMATTED_ADDRESS,
    Place.Field.LOCATION,
    Place.Field.RATING
)

@Singleton
class GooglePlacesRepository @Inject constructor(
    private val placesClient: PlacesClient
) : PlacesRepository {

    /**
     * Recherche les lieux à proximité d'une position GPS par type ou requête texte.
     * Utilise SearchByText (Places API New) avec un biais de cercle.
     */
    override suspend fun searchNearby(
        query: String,
        lat: Double,
        lng: Double,
        radius: Int
    ): List<Destination> {
        Log.d(TAG, "searchNearby: query='$query' lat=$lat lng=$lng radius=$radius")

        val center   = LatLng(lat, lng)
        val circle   = CircularBounds.newInstance(center, radius.toDouble())

        val request = SearchByTextRequest.builder(query, PLACE_FIELDS)
            .setMaxResultCount(5)
            .setLocationBias(circle)
            .build()

        return executeSearchByText(request)
    }

    /**
     * Recherche textuelle libre, utilisée pour l'affinage (REFINE) ou les noms propres.
     * Pas de contrainte de rayon — le biais de localisation reste optionnel.
     */
    override suspend fun textSearch(
        query: String,
        lat: Double,
        lng: Double
    ): List<Destination> {
        Log.d(TAG, "textSearch: query='$query' lat=$lat lng=$lng")

        val center = LatLng(lat, lng)
        val circle = CircularBounds.newInstance(center, 50_000.0) // 50 km de biais

        val request = SearchByTextRequest.builder(query, PLACE_FIELDS)
            .setMaxResultCount(5)
            .setLocationBias(circle)
            .build()

        return executeSearchByText(request)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Interne
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun executeSearchByText(
        request: SearchByTextRequest
    ): List<Destination> = suspendCancellableCoroutine { cont ->
        placesClient.searchByText(request)
            .addOnSuccessListener { response ->
                val destinations = response.places.mapNotNull { it.toDestination() }
                Log.d(TAG, "Résultats : ${destinations.size} lieux trouvés")
                cont.resume(destinations)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Erreur Places API", e)
                cont.resumeWithException(e)
            }
    }

    /** Convertit un [Place] SDK en [Destination] domaine. */
    private fun Place.toDestination(): Destination? {
        val id      = id               ?: return null
        val name    = displayName      ?: return null
        val address = formattedAddress ?: return null
        val loc     = location         ?: return null
        return Destination(
            placeId  = id,
            name     = name,
            address  = address,
            lat      = loc.latitude,
            lng      = loc.longitude,
            rating   = rating
        )
    }
}




