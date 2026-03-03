package com.orami.data.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import com.orami.domain.model.Destination
import com.orami.domain.model.TravelMode
import com.orami.domain.repository.NavigationLauncher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "OramiNav"
private const val MAPS_PACKAGE = "com.google.android.apps.maps"

/**
 * Implémentation de [NavigationLauncher] via Android Intent.
 *
 * Stratégie (par ordre de priorité) :
 *   1. `google.navigation:q=lat,lng` → navigation GPS turn-by-turn directe
 *      (seul schéma officiel Android qui lance la nav sans écran de confirmation)
 *   2. Maps URLs `maps/dir/?api=1` avec origin + destination explicites
 *      → ouvre l'écran itinéraire Maps (si le schéma navigation: échoue)
 *   3. Fallback web identique au 2, sans cibler le package Maps
 *
 * Ref : https://developers.google.com/maps/documentation/urls/android-intents
 */
@Singleton
class IntentNavigationLauncher @Inject constructor(
    @ApplicationContext private val context: Context
) : NavigationLauncher {

    override fun launch(
        destination: Destination,
        originLat: Double,
        originLng: Double,
        travelMode: TravelMode
    ) {
        Log.d(TAG, "Launch navigation -> ${destination.name} " +
                   "from ($originLat,$originLng) to (${destination.lat},${destination.lng}) " +
                   "mode=${travelMode.apiValue}")

//        if (!tryGoogleNavigationIntent(destination, travelMode)) { Pour test sur ce pc car localisation disabled par admin
            if (!tryMapsDirectionsUrl(destination, originLat, originLng, travelMode)) {
                Log.w(TAG, "Google Maps indisponible, fallback web")
                openWebFallback(destination, originLat, originLng, travelMode)
            }
//        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Strategie 1 : google.navigation: (navigation turn-by-turn directe)
    // C'est le seul scheme Android qui lance la nav GPS immediatement.
    // L'origin est toujours la position GPS du device (pas configurable).
    // ─────────────────────────────────────────────────────────────────────────

    private fun tryGoogleNavigationIntent(
        destination: Destination,
        travelMode: TravelMode
    ): Boolean {
        val uri = "google.navigation:q=${destination.lat},${destination.lng}&mode=${travelMode.navMode}".toUri()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Log.d(TAG, "google.navigation lance : ${destination.name} mode=${travelMode.navMode}")
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "google.navigation echoue : ${e.message}")
            false
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Strategie 2 : Maps URLs API v1 (origin + destination explicites)
    // Ouvre l'ecran itineraire Maps (avec bouton "Demarrer").
    // ─────────────────────────────────────────────────────────────────────────

    private fun tryMapsDirectionsUrl(
        destination: Destination,
        originLat: Double,
        originLng: Double,
        travelMode: TravelMode
    ): Boolean {
        val uri = buildMapsDirectionsUri(destination, originLat, originLng, travelMode)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Log.d(TAG, "Maps Directions URL lance : ${destination.name}")
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Maps Directions URL echoue : ${e.message}")
            false
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Strategie 3 : Fallback web (aucun Google Maps installe)
    // ─────────────────────────────────────────────────────────────────────────

    private fun openWebFallback(
        destination: Destination,
        originLat: Double,
        originLng: Double,
        travelMode: TravelMode
    ) {
        val uri = buildMapsDirectionsUri(destination, originLat, originLng, travelMode)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
            Log.d(TAG, "Fallback web lance : $uri")
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "Impossible de lancer la navigation : aucun navigateur", e)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helper : construit l'URI Maps Directions (reutilise par strat 2 et 3)
    // ─────────────────────────────────────────────────────────────────────────

    private fun buildMapsDirectionsUri(
        destination: Destination,
        originLat: Double,
        originLng: Double,
        travelMode: TravelMode
    ): Uri = ("https://www.google.com/maps/dir/?api=1" +
            "&origin=$originLat,$originLng" +
            "&destination=${destination.lat},${destination.lng}" +
            "&travelmode=${travelMode.apiValue}" +
            "&dir_action=navigate").toUri()
}
