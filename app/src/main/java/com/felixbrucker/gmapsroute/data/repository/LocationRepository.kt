package com.felixbrucker.gmapsroute.data.repository

import android.annotation.SuppressLint
import android.content.Context
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LocationResult {
    data class Live(val location: LatLng) : LocationResult
    data class LastKnownAvailable(val location: LatLng) : LocationResult
    data object Unavailable : LocationResult
}

@Singleton
class LocationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun fetchLocation(): LocationResult = withContext(Dispatchers.IO) {
        try {
            val tokenSource = CancellationTokenSource()
            val fresh = fusedClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                tokenSource.token,
            ).await()
            if (fresh != null) {
                return@withContext LocationResult.Live(
                    LatLng(latitude = fresh.latitude, longitude = fresh.longitude),
                )
            }
            val last = fusedClient.lastLocation.await()
            if (last != null) {
                LocationResult.LastKnownAvailable(
                    LatLng(latitude = last.latitude, longitude = last.longitude),
                )
            } else {
                LocationResult.Unavailable
            }
        } catch (ex: Exception) {
            Timber.tag(TAG).w(ex, "Failed to retrieve live GPS location")
            tryLastKnownOnly()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryLastKnownOnly(): LocationResult {
        return try {
            val last = fusedClient.lastLocation.await()
            if (last != null) {
                LocationResult.LastKnownAvailable(
                    LatLng(latitude = last.latitude, longitude = last.longitude),
                )
            } else {
                LocationResult.Unavailable
            }
        } catch (ex: Exception) {
            Timber.tag(TAG).w(ex, "Failed to retrieve last known GPS location")
            LocationResult.Unavailable
        }
    }

    private companion object {
        const val TAG = "LocationRepository"
    }
}
