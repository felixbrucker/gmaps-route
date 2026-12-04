package com.felixbrucker.gmapsroute.data.repository

import com.felixbrucker.gmapsroute.data.local.db.RouteDao
import com.felixbrucker.gmapsroute.data.local.db.RouteEntity
import com.felixbrucker.gmapsroute.data.local.db.RouteStopEntity
import com.felixbrucker.gmapsroute.data.local.db.RouteWithStops
import com.felixbrucker.gmapsroute.data.parser.GoogleMapsListParser
import com.felixbrucker.gmapsroute.data.parser.ParsedPlace
import com.felixbrucker.gmapsroute.data.remote.ValhallaApi
import com.felixbrucker.gmapsroute.data.remote.ValhallaLocation
import com.felixbrucker.gmapsroute.data.remote.ValhallaOptimizedRouteRequest
import com.felixbrucker.gmapsroute.domain.GeoUtils
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute
import com.felixbrucker.gmapsroute.domain.model.OptimizedStop
import com.felixbrucker.gmapsroute.domain.model.RouteLeg
import com.felixbrucker.gmapsroute.domain.model.SavedPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RouteRepository @Inject constructor(
    private val listParser: GoogleMapsListParser,
    private val valhallaApi: ValhallaApi,
    private val routeDao: RouteDao,
) {
    fun observeSavedRoutes(): Flow<List<OptimizedRoute>> {
        return routeDao.observeAllRoutesWithStops().map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun importSharedList(
        sharedText: String,
        userLocation: LatLng?,
        maxDistanceMeters: Double,
    ): Pair<String, List<SavedPlace>> = withContext(Dispatchers.IO) {
        val parsed = listParser.parseSharedText(sharedText)
        val places = buildSortedPlaces(
            rawPlaces = parsed.places,
            userLocation = userLocation,
            maxDistanceMeters = maxDistanceMeters,
        )
        parsed.title to places
    }

    fun buildSortedPlaces(
        rawPlaces: List<ParsedPlace>,
        userLocation: LatLng?,
        maxDistanceMeters: Double,
    ): List<SavedPlace> {
        val mapped = rawPlaces.map { place ->
            val distance = if (userLocation != null) {
                GeoUtils.haversineMeters(userLocation, place.location)
            } else {
                Double.NaN
            }
            SavedPlace(
                id = UUID.randomUUID().toString(),
                name = place.name,
                latitude = place.location.latitude,
                longitude = place.location.longitude,
                distanceFromUserMeters = distance,
                isSelected = userLocation != null && distance <= maxDistanceMeters,
            )
        }
        return if (userLocation != null) {
            mapped.sortedBy { it.distanceFromUserMeters }
        } else {
            mapped
        }
    }

    suspend fun calculateOptimalRoute(
        title: String,
        userLocation: LatLng,
        selectedPlaces: List<SavedPlace>,
        returnToCurrentPosition: Boolean,
    ): OptimizedRoute = withContext(Dispatchers.IO) {
        require(selectedPlaces.isNotEmpty()) { "Select at least one destination." }

        val locations = buildList {
            add(ValhallaLocation(lat = userLocation.latitude, lon = userLocation.longitude, type = "break"))
            for (place in selectedPlaces) {
                add(ValhallaLocation(lat = place.latitude, lon = place.longitude, type = "break"))
            }
            if (returnToCurrentPosition) {
                add(ValhallaLocation(lat = userLocation.latitude, lon = userLocation.longitude, type = "break"))
            }
        }

        val placeMap = mutableMapOf<Int, Pair<String, LatLng>>()
        placeMap[0] = Pair("Current Location", userLocation)
        for ((idx, place) in selectedPlaces.withIndex()) {
            placeMap[idx + 1] = Pair(place.name, LatLng(latitude = place.latitude, longitude = place.longitude))
        }
        if (returnToCurrentPosition) {
            val returnIndex = selectedPlaces.size + 1
            placeMap[returnIndex] = Pair("Return to Start", userLocation)
        }

        val request = ValhallaOptimizedRouteRequest(
            locations = locations,
            costing = "pedestrian",
        )
        val response = valhallaApi.getOptimizedRoute(request)
        val trip = response.trip ?: throw IllegalStateException("Valhalla returned no trip data.")

        if (trip.status != null && trip.status != 0) {
            throw IllegalStateException(trip.statusMessage ?: "Route optimization failed.")
        }

        val tripLocations = trip.locations ?: emptyList()
        val tripLegs = trip.legs ?: emptyList()

        val stops = mutableListOf<OptimizedStop>()
        val legs = mutableListOf<RouteLeg>()

        var totalDistance = 0.0
        var totalDuration = 0.0

        for ((orderIndex, tripLoc) in tripLocations.withIndex()) {
            val originalIndex = tripLoc.originalIndex ?: orderIndex
            val (name, coords) = placeMap[originalIndex] ?: Pair("Stop $orderIndex", LatLng(latitude = tripLoc.lat ?: userLocation.latitude, longitude = tripLoc.lon ?: userLocation.longitude))

            val stopName = if (returnToCurrentPosition && orderIndex == tripLocations.lastIndex) {
                "Return to Start"
            } else if (orderIndex == 0) {
                "Current Location"
            } else {
                name
            }

            stops.add(
                OptimizedStop(
                    orderIndex = orderIndex,
                    name = stopName,
                    latitude = tripLoc.lat ?: coords.latitude,
                    longitude = tripLoc.lon ?: coords.longitude,
                    isOriginOrReturn = if (returnToCurrentPosition) {
                        orderIndex == 0 || orderIndex == tripLocations.lastIndex
                    } else {
                        orderIndex == 0
                    },
                ),
            )

            if (orderIndex > 0) {
                val leg = tripLegs.getOrNull(orderIndex - 1)
                val legDistanceKm = leg?.summary?.length ?: 0.0
                val legDistanceMeters = legDistanceKm * 1000.0
                val legDurationSeconds = leg?.summary?.time ?: 0.0

                totalDistance += legDistanceMeters
                totalDuration += legDurationSeconds

                val prevStop = stops[orderIndex - 1]
                legs.add(
                    RouteLeg(
                        fromName = prevStop.name,
                        toName = stopName,
                        fromLatLng = LatLng(latitude = prevStop.latitude, longitude = prevStop.longitude),
                        toLatLng = LatLng(latitude = tripLoc.lat ?: coords.latitude, longitude = tripLoc.lon ?: coords.longitude),
                        distanceMeters = legDistanceMeters,
                        durationSeconds = legDurationSeconds,
                    ),
                )
            }
        }

        OptimizedRoute(
            routeId = 0L,
            title = title,
            stops = stops,
            legs = legs,
            totalDistanceMeters = trip.summary?.length?.let { it * 1000.0 } ?: totalDistance,
            totalDurationSeconds = trip.summary?.time ?: totalDuration,
            activeStopIndex = 1,
        )
    }

    suspend fun saveRoute(route: OptimizedRoute): OptimizedRoute = withContext(Dispatchers.IO) {
        val routeId = route.routeId
        val targetId = if (routeId > 0L) {
            routeDao.updateRoute(route.toEntity())
            routeId
        } else {
            val insertedRouteId = routeDao.insertRoute(route.toEntity())
            val stopEntities = route.stops.mapIndexed { index, stop ->
                val leg = if (index > 0) route.legs.getOrNull(index - 1) else null
                RouteStopEntity(
                    routeId = insertedRouteId,
                    orderIndex = stop.orderIndex,
                    name = stop.name,
                    latitude = stop.latitude,
                    longitude = stop.longitude,
                    isOriginOrReturn = stop.isOriginOrReturn,
                    legDistanceFromPrevMeters = leg?.distanceMeters ?: 0.0,
                    legDurationFromPrevSeconds = leg?.durationSeconds ?: 0.0,
                )
            }
            routeDao.insertStops(stopEntities)
            insertedRouteId
        }

        return@withContext routeDao.getRouteWithStops(targetId)?.toDomain()
            ?: route.copy(routeId = targetId, isModified = false)
    }

    private fun OptimizedRoute.toEntity(): RouteEntity {
        val origin = stops.firstOrNull() ?: error("Route has no stops.")
        return RouteEntity(
            id = routeId,
            title = title,
            originLat = origin.latitude,
            originLng = origin.longitude,
            totalDistanceMeters = totalDistanceMeters,
            totalDurationSeconds = totalDurationSeconds,
            activeStopIndex = activeStopIndex,
            createdAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun deleteRoute(routeId: Long) {
        withContext(Dispatchers.IO) {
            routeDao.deleteRouteById(routeId)
        }
    }

    suspend fun getRouteById(routeId: Long): OptimizedRoute? = withContext(Dispatchers.IO) {
        routeDao.getRouteWithStops(routeId)?.toDomain()
    }

    suspend fun updateActiveStopIndex(routeId: Long, newIndex: Int) {
        withContext(Dispatchers.IO) {
            routeDao.updateActiveStopIndex(routeId = routeId, activeStopIndex = newIndex)
        }
    }

    private fun RouteWithStops.toDomain(): OptimizedRoute {
        val sortedStops = stops.sortedBy { it.orderIndex }
        val domainStops = sortedStops.map { entity ->
            OptimizedStop(
                orderIndex = entity.orderIndex,
                name = entity.name,
                latitude = entity.latitude,
                longitude = entity.longitude,
                isOriginOrReturn = entity.isOriginOrReturn,
            )
        }

        val legs = mutableListOf<RouteLeg>()
        for (index in 1..<sortedStops.size) {
            val prev = sortedStops[index - 1]
            val curr = sortedStops[index]
            legs.add(
                RouteLeg(
                    fromName = prev.name,
                    toName = curr.name,
                    fromLatLng = LatLng(latitude = prev.latitude, longitude = prev.longitude),
                    toLatLng = LatLng(latitude = curr.latitude, longitude = curr.longitude),
                    distanceMeters = curr.legDistanceFromPrevMeters,
                    durationSeconds = curr.legDurationFromPrevSeconds,
                ),
            )
        }

        return OptimizedRoute(
            routeId = route.id,
            title = route.title,
            stops = domainStops,
            legs = legs,
            totalDistanceMeters = route.totalDistanceMeters,
            totalDurationSeconds = route.totalDurationSeconds,
            activeStopIndex = route.activeStopIndex,
        )
    }
}
