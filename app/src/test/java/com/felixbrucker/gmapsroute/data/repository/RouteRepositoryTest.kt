package com.felixbrucker.gmapsroute.data.repository

import com.felixbrucker.gmapsroute.data.local.db.RouteDao
import com.felixbrucker.gmapsroute.data.parser.GoogleMapsListParser
import com.felixbrucker.gmapsroute.data.remote.ValhallaApi
import com.felixbrucker.gmapsroute.data.remote.ValhallaOptimizedRouteRequest
import com.felixbrucker.gmapsroute.data.remote.ValhallaResponse
import com.felixbrucker.gmapsroute.data.remote.ValhallaSummary
import com.felixbrucker.gmapsroute.data.remote.ValhallaTrip
import com.felixbrucker.gmapsroute.data.remote.ValhallaTripLocation
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.felixbrucker.gmapsroute.domain.model.SavedPlace
import io.mockk.capture
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteRepositoryTest {

    @Test
    fun `first selected place is start and optional return when live location is disabled`() = runTest {
        val api = mockk<ValhallaApi>()
        val requestSlot = slot<ValhallaOptimizedRouteRequest>()
        coEvery { api.getOptimizedRoute(capture(requestSlot)) } returns ValhallaResponse(
            trip = ValhallaTrip(
                locations = listOf(
                    ValhallaTripLocation(type = null, lat = 1.0, lon = 2.0, originalIndex = 0),
                    ValhallaTripLocation(type = null, lat = 3.0, lon = 4.0, originalIndex = 1),
                    ValhallaTripLocation(type = null, lat = 1.0, lon = 2.0, originalIndex = 2),
                ),
                legs = emptyList(),
                summary = ValhallaSummary(time = 0.0, length = 0.0),
                status = 0,
                statusMessage = null,
            ),
        )
        val repository = RouteRepository(
            listParser = mockk<GoogleMapsListParser>(),
            valhallaApi = api,
            routeDao = mockk<RouteDao>(),
        )
        val selectedPlaces = listOf(
            place(id = "first", name = "First", latitude = 1.0, longitude = 2.0),
            place(id = "second", name = "Second", latitude = 3.0, longitude = 4.0),
        )

        val route = repository.calculateOptimalRoute(
            title = "Route",
            userLocation = null,
            selectedPlaces = selectedPlaces.drop(1),
            startPlace = selectedPlaces.first(),
            useLiveLocationAsStartEnd = false,
            returnToStart = true,
        )

        assertEquals(
            listOf(LatLng(1.0, 2.0), LatLng(3.0, 4.0), LatLng(1.0, 2.0)),
            requestSlot.captured.locations.map { LatLng(it.lat, it.lon) },
        )
        assertEquals(listOf("First", "Second", "Return to Start"), route.stops.map { it.name })
        assertTrue(route.stops.first().isOriginOrReturn)
        assertTrue(route.stops.last().isOriginOrReturn)
        assertFalse(route.stops[1].isOriginOrReturn)
    }

    @Test
    fun `refreshing place distances retains list order and identifiers`() {
        val repository = RouteRepository(
            listParser = mockk<GoogleMapsListParser>(),
            valhallaApi = mockk<ValhallaApi>(),
            routeDao = mockk<RouteDao>(),
        )
        val places = listOf(
            place(id = "far", name = "Far", latitude = 1.0, longitude = 1.0),
            place(id = "near", name = "Near", latitude = 0.0, longitude = 0.0),
        )

        val updated = repository.updatePlaceDistances(
            places = places,
            userLocation = LatLng(0.0, 0.0),
            maxDistanceMeters = 500.0,
        )

        assertEquals(listOf("far", "near"), updated.map { it.id })
        assertFalse(updated.first().isSelected)
        assertTrue(updated.last().isSelected)
    }

    private fun place(id: String, name: String, latitude: Double, longitude: Double) = SavedPlace(
        id = id,
        name = name,
        latitude = latitude,
        longitude = longitude,
        distanceFromUserMeters = Double.NaN,
        isSelected = true,
    )
}
