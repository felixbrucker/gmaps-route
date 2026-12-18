package com.felixbrucker.gmapsroute.domain.model

data class LatLng(
    val latitude: Double,
    val longitude: Double,
)

data class SavedPlace(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceFromUserMeters: Double,
    val isSelected: Boolean,
)

data class RouteDraft(
    val title: String = "",
    val useLiveLocationAsStartEnd: Boolean = true,
    val returnToStart: Boolean = false,
    val places: List<SavedPlace> = emptyList(),
)

data class RouteLeg(
    val fromName: String,
    val toName: String,
    val fromLatLng: LatLng,
    val toLatLng: LatLng,
    val distanceMeters: Double,
    val durationSeconds: Double,
)

data class OptimizedStop(
    val orderIndex: Int,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isOriginOrReturn: Boolean,
)

data class OptimizedRoute(
    val routeId: Long,
    val title: String,
    val stops: List<OptimizedStop>,
    val legs: List<RouteLeg>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val activeStopIndex: Int,
    val isModified: Boolean = false,
)
