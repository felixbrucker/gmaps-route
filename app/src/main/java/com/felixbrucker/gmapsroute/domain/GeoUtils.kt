package com.felixbrucker.gmapsroute.domain

import com.felixbrucker.gmapsroute.domain.model.LatLng
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(origin: LatLng, target: LatLng): Double {
        val lat1 = Math.toRadians(origin.latitude)
        val lat2 = Math.toRadians(target.latitude)
        val deltaLat = Math.toRadians(target.latitude - origin.latitude)
        val deltaLng = Math.toRadians(target.longitude - origin.longitude)

        val a = sin(deltaLat / 2.0).pow(2) +
            cos(lat1) * cos(lat2) * sin(deltaLng / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000.0) {
            "${meters.roundToInt()} m"
        } else {
            String.format(Locale.getDefault(), "%.1f km", meters / 1000.0)
        }
    }

    fun formatDuration(seconds: Double): String {
        val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) {
            "${hours}h ${minutes}m"
        } else {
            "$minutes min"
        }
    }
}
