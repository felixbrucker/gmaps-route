package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.felixbrucker.gmapsroute.domain.GeoUtils
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute
import com.felixbrucker.gmapsroute.domain.model.OptimizedStop
import com.felixbrucker.gmapsroute.domain.model.RouteLeg

@Composable
fun OptimizedRouteScreen(
    route: OptimizedRoute,
    snackbarHostState: SnackbarHostState,
    onBackClicked: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onSaveClicked: () -> Unit,
    onStartClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EditableRouteTopBar(
                title = route.title,
                onTitleChanged = onTitleChanged,
                onBackClicked = onBackClicked,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        OptimizedRouteScreenContent(
            route = route,
            onSaveClicked = onSaveClicked,
            onStartClicked = onStartClicked,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun OptimizedRouteScreenContent(
    route: OptimizedRoute,
    onSaveClicked: () -> Unit,
    onStartClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pins = buildOptimizedPins(stops = route.stops)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RouteMapPreview(pins = pins, connectInOrder = true, onPinClick = {})
        RouteSummaryHeader(route = route)
        OptimizedStopsTimeline(
            stops = route.stops,
            legs = route.legs,
            modifier = Modifier.weight(1f),
        )
        RouteActionButtons(
            route = route,
            onSaveClicked = onSaveClicked,
            onStartClicked = onStartClicked,
        )
    }
}

@Composable
private fun RouteSummaryHeader(
    route: OptimizedRoute,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "${GeoUtils.formatDistance(route.totalDistanceMeters)} • ${GeoUtils.formatDuration(route.totalDurationSeconds)}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "${(route.stops.size - 1).coerceAtLeast(1)} stops",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OptimizedStopsTimeline(
    stops: List<OptimizedStop>,
    legs: List<RouteLeg>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        itemsIndexed(items = stops) { index, stop ->
            OptimizedStopCard(stop = stop, index = index)
            val leg = legs.getOrNull(index)
            if (leg != null) {
                DottedRouteConnector(leg = leg)
            }
        }
    }
}

@Composable
private fun OptimizedStopCard(
    stop: OptimizedStop,
    index: Int,
) {
    val containerColor = if (stop.isOriginOrReturn) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        OptimizedStopCardContent(stop = stop, index = index)
    }
}

@Composable
private fun OptimizedStopCardContent(
    stop: OptimizedStop,
    index: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StopBadge(label = if (stop.isOriginOrReturn) "S" else "$index")
        Text(
            text = stop.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (stop.isOriginOrReturn) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StopBadge(label: String) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DottedRouteConnector(leg: RouteLeg) {
    val lineColor = MaterialTheme.colorScheme.outline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .padding(start = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight(),
        ) {
            drawLine(
                color = lineColor,
                start = Offset(x = size.width / 2f, y = 0f),
                end = Offset(x = size.width / 2f, y = size.height),
                strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
            )
        }
        LegMetricsPill(leg = leg)
    }
}

@Composable
private fun LegMetricsPill(leg: RouteLeg) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = "${GeoUtils.formatDistance(leg.distanceMeters)} • ${GeoUtils.formatDuration(leg.durationSeconds)} walk",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RouteActionButtons(
    route: OptimizedRoute,
    onSaveClicked: () -> Unit,
    onStartClicked: () -> Unit,
) {
    val isAlreadySaved = route.routeId > 0L
    val canSave = !isAlreadySaved || route.isModified

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onSaveClicked,
            enabled = canSave,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
        ) {
            Text(text = if (isAlreadySaved && !route.isModified) "Saved" else "Save")
        }
        Button(
            onClick = onStartClicked,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
        ) {
            Text(text = "Start")
        }
    }
}

private fun buildOptimizedPins(stops: List<OptimizedStop>): List<MapPin> {
    val result = mutableListOf<MapPin>()
    val startsAtCurrentLocation = stops.firstOrNull()?.name == "Current Location"
    for ((index, stop) in stops.withIndex()) {
        val isCurrentLocation = startsAtCurrentLocation &&
            (index == 0 || index == stops.lastIndex && stop.isOriginOrReturn)
        if (isCurrentLocation) {
            result.add(
                MapPin(
                    label = "",
                    location = LatLng(latitude = stop.latitude, longitude = stop.longitude),
                    isSelected = true,
                    isUserLocation = true,
                    placeId = null,
                ),
            )
        } else {
            result.add(
                MapPin(
                    label = if (stop.isOriginOrReturn) "S" else "$index",
                    location = LatLng(latitude = stop.latitude, longitude = stop.longitude),
                    isSelected = true,
                    isUserLocation = false,
                    placeId = null,
                ),
            )
        }
    }
    return result
}
