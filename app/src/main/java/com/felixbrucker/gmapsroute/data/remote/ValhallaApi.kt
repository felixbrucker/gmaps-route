package com.felixbrucker.gmapsroute.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class ValhallaLocation(
    @Json(name = "lat")
    val lat: Double,
    @Json(name = "lon")
    val lon: Double,
    @Json(name = "type")
    val type: String = "break",
)

@JsonClass(generateAdapter = true)
data class ValhallaOptimizedRouteRequest(
    @Json(name = "locations")
    val locations: List<ValhallaLocation>,
    @Json(name = "costing")
    val costing: String = "pedestrian",
)

@JsonClass(generateAdapter = true)
data class ValhallaResponse(
    @Json(name = "trip")
    val trip: ValhallaTrip?,
)

@JsonClass(generateAdapter = true)
data class ValhallaTrip(
    @Json(name = "locations")
    val locations: List<ValhallaTripLocation>?,
    @Json(name = "legs")
    val legs: List<ValhallaLeg>?,
    @Json(name = "summary")
    val summary: ValhallaSummary?,
    @Json(name = "status")
    val status: Int?,
    @Json(name = "status_message")
    val statusMessage: String?,
)

@JsonClass(generateAdapter = true)
data class ValhallaTripLocation(
    @Json(name = "type")
    val type: String?,
    @Json(name = "lat")
    val lat: Double?,
    @Json(name = "lon")
    val lon: Double?,
    @Json(name = "original_index")
    val originalIndex: Int?,
)

@JsonClass(generateAdapter = true)
data class ValhallaLeg(
    @Json(name = "summary")
    val summary: ValhallaLegSummary?,
    @Json(name = "shape")
    val shape: String?,
)

@JsonClass(generateAdapter = true)
data class ValhallaLegSummary(
    @Json(name = "time")
    val time: Double?,
    @Json(name = "length")
    val length: Double?, // kilometers
)

@JsonClass(generateAdapter = true)
data class ValhallaSummary(
    @Json(name = "time")
    val time: Double?,
    @Json(name = "length")
    val length: Double?,
)

interface ValhallaApi {
    @POST("optimized_route")
    suspend fun getOptimizedRoute(
        @Body request: ValhallaOptimizedRouteRequest,
    ): ValhallaResponse
}
