package com.orami.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.orami.domain.repository.LocationProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "OramiLocation"

// Fallback : 11 rue Abélard, 59000 Lille (GP1S désactivé par les admins)
private const val FALLBACK_LAT = 50.6141
private const val FALLBACK_LNG = 3.0682

@Singleton
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fusedClient: FusedLocationProviderClient
) : LocationProvider {

    /**
     * Retourne la position courante en priorité BALANCED_POWER_ACCURACY.
     * - Tente d'abord [getLastKnownLocation] (rapide, ~0ms)
     * - Si null, déclenche une requête fraîche (jusqu'à 5s)
     * - Si impossible (permission manquante, GPS off), retourne le fallback Lille
     */
    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): Pair<Double, Double> {
        return try {
            val last = getLastKnownLocation()
            if (last != null) {
                Log.d(TAG, "Last known location : ${last.latitude}, ${last.longitude}")
                Pair(last.latitude, last.longitude)
            } else {
                val fresh = requestFreshLocation()
                Log.d(TAG, "Fresh location : ${fresh.latitude}, ${fresh.longitude}")
                Pair(fresh.latitude, fresh.longitude)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Position indisponible, fallback Lille (11 rue Abélard) : ${e.message}")
            Pair(FALLBACK_LAT, FALLBACK_LNG)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLastKnownLocation(): Location? =
        suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { e -> cont.resumeWithException(e) }
        }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshLocation(): Location =
        suspendCancellableCoroutine { cont ->
            val request = LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY, 5_000L
            ).setMaxUpdates(1).build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation
                    if (loc != null) {
                        cont.resume(loc)
                    } else {
                        cont.resumeWithException(Exception("Location result vide"))
                    }
                    fusedClient.removeLocationUpdates(this)
                }
            }

            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())

            cont.invokeOnCancellation {
                fusedClient.removeLocationUpdates(callback)
            }
        }
}

