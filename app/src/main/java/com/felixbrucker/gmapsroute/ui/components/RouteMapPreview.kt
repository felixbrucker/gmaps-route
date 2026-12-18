package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.felixbrucker.gmapsroute.domain.model.LatLng
import kotlinx.serialization.json.JsonPrimitive
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.util.DpPadding
import org.maplibre.compose.expressions.dsl.asNumber
import org.maplibre.compose.expressions.dsl.asString
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.FeaturesClickHandler
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.LocationIndicatorDefaults
import org.maplibre.compose.layers.LocationIndicatorLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class MapPin(
    val label: String,
    val location: LatLng,
    val isSelected: Boolean,
    val isUserLocation: Boolean,
    val placeId: String? = null,
)

@Composable
fun RouteMapPreview(
    pins: List<MapPin>,
    connectInOrder: Boolean,
    onPinClick: (MapPin) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            OpenFreeMapBox(pins = pins, connectInOrder = connectInOrder, onPinClick = onPinClick)
            MapLegendRow(
                connectInOrder = connectInOrder,
                hasUserLocation = pins.any { it.isUserLocation },
            )
        }
    }
}

@Composable
private fun OpenFreeMapBox(
    pins: List<MapPin>,
    connectInOrder: Boolean,
    onPinClick: (MapPin) -> Unit,
) {
    val pinsGeoJson = remember(pins) { buildPinsGeoJson(pins) }
    val routeGeoJson = remember(pins, connectInOrder) {
        if (connectInOrder) buildRouteLinesGeoJson(pins) else EMPTY_FEATURE_COLLECTION
    }
    val arrowsGeoJson = remember(pins, connectInOrder) {
        if (connectInOrder) buildDirectionArrowsGeoJson(pins) else EMPTY_FEATURE_COLLECTION
    }

    val userPin = remember(pins) { pins.find { it.isUserLocation } }
    val userPosition = remember(userPin) {
        userPin?.location?.let { Position(longitude = it.longitude, latitude = it.latitude) }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val skippedColor = MaterialTheme.colorScheme.outline
    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(OPEN_FREE_MAP_LIBERTY_STYLE),
    ) {
        val routeSource = rememberGeoJsonSource(data = GeoJsonData.JsonString(routeGeoJson))
        val arrowsSource = rememberGeoJsonSource(data = GeoJsonData.JsonString(arrowsGeoJson))
        val selectedSource = rememberGeoJsonSource(data = GeoJsonData.JsonString(pinsGeoJson.selectedJson))
        val skippedSource = rememberGeoJsonSource(data = GeoJsonData.JsonString(pinsGeoJson.skippedJson))

        val handlePinClick: FeaturesClickHandler = remember(pins, onPinClick) {
            { features ->
                val feature = features.firstOrNull()
                val jsonObject = feature?.properties
                val placeId = jsonObject?.get("placeId")?.let { (it as? JsonPrimitive)?.content }
                val clickedPin = placeId?.let { id -> pins.find { it.placeId == id } }
                if (clickedPin != null && !clickedPin.isUserLocation) {
                    onPinClick(clickedPin)
                    ClickResult.Consume
                } else {
                    ClickResult.Pass
                }
            }
        }

        LineLayer(
            id = "walking-route-line",
            source = routeSource,
            color = const(primaryColor),
            width = const(4.dp),
        )
        SymbolLayer(
            id = "walking-route-arrows",
            source = arrowsSource,
            textField = const("▲"),
            textFont = const(listOf("Noto Sans Bold")),
            textColor = const(primaryColor),
            textSize = const(24.sp),
            textRotate = feature["bearing"].asNumber(),
            textAllowOverlap = const(true),
        )
        CircleLayer(
            id = "skipped-pins",
            source = skippedSource,
            color = const(skippedColor),
            radius = const(7.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(1.5.dp),
            onClick = handlePinClick,
            hitPadding = 12.dp,
        )
        CircleLayer(
            id = "selected-pins",
            source = selectedSource,
            color = const(primaryColor),
            radius = const(7.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(1.5.dp),
            onClick = handlePinClick,
            hitPadding = 12.dp,
        )
        LocationIndicatorLayer(
            id = "user-location-indicator",
            location = userPosition,
            topImage = LocationIndicatorDefaults.topImage(color = USER_BLUE),
            bearingImage = LocationIndicatorDefaults.bearingImage(color = USER_BLUE),
            accuracyRadiusColor = USER_BLUE.copy(alpha = 0.15f),
            accuracyRadiusBorderColor = USER_BLUE,
            bearingAccuracyColor = const(USER_BLUE.copy(alpha = 0.35f)),
        )
        SymbolLayer(
            id = "selected-pin-labels",
            source = selectedSource,
            textField = feature["label"].asString(),
            textFont = const(listOf("Noto Sans Regular")),
            textColor = const(Color.Black),
            textSize = const(11.sp),
            textAllowOverlap = const(true),
        )
    }

    LaunchedEffect(pins) {
        if (pins.isNotEmpty()) {
            mapState.animateCameraToBounds(
                boundingBox = computeBoundingBox(pins),
                fit = CameraFit(fitPadding = DpPadding(left = 32.dp, top = 32.dp, right = 32.dp, bottom = 32.dp)),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        MaplibreMap(
            state = mapState,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun MapLegendRow(
    connectInOrder: Boolean,
    hasUserLocation: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendDot(color = USER_BLUE, label = if (hasUserLocation) "You" else "Start/end")
        LegendDot(
            color = MaterialTheme.colorScheme.primary,
            label = if (connectInOrder) "Walking route" else "Selected",
        )
        if (!connectInOrder) {
            LegendDot(color = MaterialTheme.colorScheme.outline, label = "Skipped")
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = color, shape = CircleShape),
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

private data class CategorizedPinsGeoJson(
    val selectedJson: String,
    val skippedJson: String,
)

private fun computeBoundingBox(pins: List<MapPin>): BoundingBox {
    if (pins.isEmpty()) {
        return BoundingBox(west = 0.0, south = 0.0, east = 0.0, north = 0.0)
    }
    val selectedPins = pins.filter { it.isSelected || it.isUserLocation }
    val targetPins = selectedPins.ifEmpty { pins }
    var minLat = targetPins.minOf { it.location.latitude }
    var maxLat = targetPins.maxOf { it.location.latitude }
    var minLng = targetPins.minOf { it.location.longitude }
    var maxLng = targetPins.maxOf { it.location.longitude }

    val minSpan = 0.01
    val latSpan = maxLat - minLat
    if (latSpan < minSpan) {
        val center = (minLat + maxLat) / 2.0
        minLat = center - minSpan / 2.0
        maxLat = center + minSpan / 2.0
    }
    val lngSpan = maxLng - minLng
    if (lngSpan < minSpan) {
        val center = (minLng + maxLng) / 2.0
        minLng = center - minSpan / 2.0
        maxLng = center + minSpan / 2.0
    }

    return BoundingBox(west = minLng, south = minLat, east = maxLng, north = maxLat)
}

private fun buildPinsGeoJson(pins: List<MapPin>): CategorizedPinsGeoJson {
    val selectedFeatures = JSONArray()
    val skippedFeatures = JSONArray()

    for (pin in pins) {
        if (pin.isUserLocation) continue
        val properties = JSONObject().put("label", pin.label)
        if (pin.placeId != null) {
            properties.put("placeId", pin.placeId)
        }
        val feature = pointFeature(
            lat = pin.location.latitude,
            lng = pin.location.longitude,
            properties = properties,
        )
        if (pin.isSelected) {
            selectedFeatures.put(feature)
        } else {
            skippedFeatures.put(feature)
        }
    }
    return CategorizedPinsGeoJson(
        selectedJson = featureCollectionString(selectedFeatures),
        skippedJson = featureCollectionString(skippedFeatures),
    )
}

private fun buildRouteLinesGeoJson(pins: List<MapPin>): String {
    if (pins.size < 2) return EMPTY_FEATURE_COLLECTION
    val coords = JSONArray()
    for (pin in pins) {
        coords.put(JSONArray().put(pin.location.longitude).put(pin.location.latitude))
    }
    val lineFeature = JSONObject()
        .put("type", "Feature")
        .put(
            "geometry",
            JSONObject()
                .put("type", "LineString")
                .put("coordinates", coords),
        )
        .put("properties", JSONObject())
    return featureCollectionString(JSONArray().put(lineFeature))
}

private fun buildDirectionArrowsGeoJson(pins: List<MapPin>): String {
    if (pins.size < 2) return EMPTY_FEATURE_COLLECTION
    val features = JSONArray()
    for (index in 1..<pins.size) {
        val start = pins[index - 1].location
        val end = pins[index].location
        val midLat = (start.latitude + end.latitude) / 2.0
        val midLng = (start.longitude + end.longitude) / 2.0
        val bearing = computeBearingDegrees(start = start, end = end)
        features.put(
            pointFeature(
                lat = midLat,
                lng = midLng,
                properties = JSONObject().put("bearing", bearing),
            ),
        )
    }
    return featureCollectionString(features)
}

private fun computeBearingDegrees(start: LatLng, end: LatLng): Double {
    val lat1 = Math.toRadians(start.latitude)
    val lat2 = Math.toRadians(end.latitude)
    val deltaLng = Math.toRadians(end.longitude - start.longitude)
    val y = sin(deltaLng) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLng)
    return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
}

private fun pointFeature(
    lat: Double,
    lng: Double,
    properties: JSONObject,
): JSONObject {
    return JSONObject()
        .put("type", "Feature")
        .put(
            "geometry",
            JSONObject()
                .put("type", "Point")
                .put("coordinates", JSONArray().put(lng).put(lat)),
        )
        .put("properties", properties)
}

private fun featureCollectionString(features: JSONArray): String {
    return JSONObject()
        .put("type", "FeatureCollection")
        .put("features", features)
        .toString()
}

private const val OPEN_FREE_MAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val EMPTY_FEATURE_COLLECTION = """{"type":"FeatureCollection","features":[]}"""
private val USER_BLUE = Color(0xFF1A73E8)
