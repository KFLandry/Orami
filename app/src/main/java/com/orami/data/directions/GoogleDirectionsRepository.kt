package com.orami.data.directions

import android.content.Context
import android.util.Log
import com.orami.domain.model.RouteEstimate
import com.orami.domain.model.TravelMode
import com.orami.domain.repository.DirectionsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "OramiDirections"
private const val DIRECTIONS_BASE_URL = "https://maps.googleapis.com/maps/api/directions/json"

/**
 * Implémentation de [DirectionsRepository] via Google Directions API (REST).
 *
 * Utilise HttpURLConnection pour éviter d'ajouter une dépendance HTTP.
 * La clé API est lue depuis le Manifest (même clé que Places).
 */
@Singleton
class GoogleDirectionsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : DirectionsRepository {

    private val apiKey: String by lazy {
        context.packageManager
            .getApplicationInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_META_DATA
            )
            .metaData
            ?.getString("com.google.android.geo.API_KEY") ?: ""
    }

    override suspend fun getRouteEstimate(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: TravelMode,
        departureTimeEpoch: Long?
    ): RouteEstimate = withContext(Dispatchers.IO) {
        val url = buildUrl(originLat, originLng, destLat, destLng, mode, departureTimeEpoch)
        Log.d(TAG, "Directions request: mode=${mode.apiValue} $url")

        val json = fetchJson(url)
        parseRouteEstimate(json, mode)
    }

    override suspend fun getAllRouteEstimates(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        departureTimeEpoch: Long?
    ): List<RouteEstimate> = withContext(Dispatchers.IO) {
        TravelMode.entries.map { mode ->
            async {
                try {
                    getRouteEstimate(originLat, originLng, destLat, destLng, mode, departureTimeEpoch)
                } catch (e: Exception) {
                    Log.w(TAG, "Estimation indisponible pour ${mode.apiValue}: ${e.message}")
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Construction de l'URL
    // ─────────────────────────────────────────────────────────────────────────

    private fun buildUrl(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: TravelMode,
        departureTimeEpoch: Long?
    ): String {
        val sb = StringBuilder(DIRECTIONS_BASE_URL)
        sb.append("?origin=$originLat,$originLng")
        sb.append("&destination=$destLat,$destLng")
        sb.append("&mode=${mode.apiValue}")
        sb.append("&language=fr")
        sb.append("&key=$apiKey")
        if (departureTimeEpoch != null) {
            sb.append("&departure_time=$departureTimeEpoch")
        }
        return sb.toString()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Appel HTTP
    // ─────────────────────────────────────────────────────────────────────────

    private fun fetchJson(urlString: String): JSONObject {
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000

        try {
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw DirectionsException("HTTP $responseCode")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Parsing de la réponse
    // ─────────────────────────────────────────────────────────────────────────

    private fun parseRouteEstimate(json: JSONObject, mode: TravelMode): RouteEstimate {
        val status = json.optString("status", "UNKNOWN")
        if (status != "OK") {
            throw DirectionsException("Directions API status=$status")
        }

        val routes = json.getJSONArray("routes")
        if (routes.length() == 0) {
            throw DirectionsException("Aucun itinéraire trouvé")
        }

        val route = routes.getJSONObject(0)
        val leg = route.getJSONArray("legs").getJSONObject(0)

        val duration = leg.getJSONObject("duration")
        val distance = leg.getJSONObject("distance")

        val summary = route.optString("summary", null)

        return RouteEstimate(
            mode = mode,
            durationSeconds = duration.getLong("value"),
            distanceMeters = distance.getInt("value"),
            summary = summary?.takeIf { it.isNotBlank() }
        )
    }
}

class DirectionsException(message: String) : Exception(message)

