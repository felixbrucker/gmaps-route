package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.felixbrucker.gmapsroute.domain.GeoUtils
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.felixbrucker.gmapsroute.domain.model.SavedPlace
import com.felixbrucker.gmapsroute.ui.LocationStatus
import com.felixbrucker.gmapsroute.ui.RouteUiState

@Composable
fun PlanningScreen(
    state: RouteUiState,
    snackbarHostState: SnackbarHostState,
    onBackClicked: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onRetryLocation: () -> Unit,
    onUseLastKnownLocation: () -> Unit,
    onTogglePlace: (String) -> Unit,
    onToggleReturnToCurrentPosition: (Boolean) -> Unit,
    onCalculateClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EditableRouteTopBar(
                title = state.routeDraft.title,
                onTitleChanged = onTitleChanged,
                onBackClicked = onBackClicked,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        PlanningScreenContent(
            state = state,
            onRetryLocation = onRetryLocation,
            onUseLastKnownLocation = onUseLastKnownLocation,
            onTogglePlace = onTogglePlace,
            onToggleReturnToCurrentPosition = onToggleReturnToCurrentPosition,
            onCalculateClicked = onCalculateClicked,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun PlanningScreenContent(
    state: RouteUiState,
    onRetryLocation: () -> Unit,
    onUseLastKnownLocation: () -> Unit,
    onTogglePlace: (String) -> Unit,
    onToggleReturnToCurrentPosition: (Boolean) -> Unit,
    onCalculateClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLocation = (state.locationStatus as? LocationStatus.Ready)?.location
    val selectedCount = state.routeDraft.places.count { it.isSelected }
    val pins = buildPlanningPins(userLocation = activeLocation, places = state.routeDraft.places)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LocationStatusBanner(
            status = state.locationStatus,
            onRetryLocation = onRetryLocation,
            onUseLastKnownLocation = onUseLastKnownLocation,
        )
        RouteMapPreview(
            pins = pins,
            connectInOrder = false,
            onPinClick = { pin ->
                if (pin.placeId != null) {
                    onTogglePlace(pin.placeId)
                }
            },
        )
        PlanningPlacesList(
            places = state.routeDraft.places,
            onTogglePlace = onTogglePlace,
            modifier = Modifier.weight(1f),
        )
        ReturnToStartToggleRow(
            returnToCurrentPosition = state.routeDraft.returnToCurrentPosition,
            onToggle = onToggleReturnToCurrentPosition,
        )
        CalculateRouteButton(
            selectedCount = selectedCount,
            hasLocation = activeLocation != null,
            isLoading = state.isLoading,
            onCalculateClicked = onCalculateClicked,
        )
    }
}

@Composable
private fun LocationStatusBanner(
    status: LocationStatus,
    onRetryLocation: () -> Unit,
    onUseLastKnownLocation: () -> Unit,
) {
    when (status) {
        is LocationStatus.LastKnownPrompt -> LocationBannerCard(
            message = "Current GPS location is unavailable.",
            onRetryLocation = onRetryLocation,
            showUseLastKnown = true,
            onUseLastKnownLocation = onUseLastKnownLocation,
        )
        LocationStatus.Unavailable -> LocationBannerCard(
            message = "Location is unavailable. Enable GPS and retry.",
            onRetryLocation = onRetryLocation,
            showUseLastKnown = false,
            onUseLastKnownLocation = onUseLastKnownLocation,
        )
        LocationStatus.Loading, is LocationStatus.Ready -> Unit
    }
}

@Composable
private fun LocationBannerCard(
    message: String,
    onRetryLocation: () -> Unit,
    showUseLastKnown: Boolean,
    onUseLastKnownLocation: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        LocationBannerActions(
            message = message,
            onRetryLocation = onRetryLocation,
            showUseLastKnown = showUseLastKnown,
            onUseLastKnownLocation = onUseLastKnownLocation,
        )
    }
}

@Composable
private fun LocationBannerActions(
    message: String,
    onRetryLocation: () -> Unit,
    showUseLastKnown: Boolean,
    onUseLastKnownLocation: () -> Unit,
) {
    Column(modifier = Modifier.padding(12.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onRetryLocation) {
                Text(text = "Retry")
            }
            if (showUseLastKnown) {
                TextButton(onClick = onUseLastKnownLocation) {
                    Text(text = "Use Last Known")
                }
            }
        }
    }
}

@Composable
private fun PlanningPlacesList(
    places: List<SavedPlace>,
    onTogglePlace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (places.isEmpty()) {
        EmptyPlacesHint(modifier = modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items = places, key = { it.id }) { place ->
            SavedPlaceRow(place = place, onTogglePlace = onTogglePlace)
        }
    }
}

@Composable
private fun EmptyPlacesHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Share a Saved Places list from Google Maps or tap New Route.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SavedPlaceRow(
    place: SavedPlace,
    onTogglePlace: (String) -> Unit,
) {
    val containerColor = if (place.isSelected) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTogglePlace(place.id) },
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        SavedPlaceRowContent(place = place, onTogglePlace = onTogglePlace)
    }
}

@Composable
private fun SavedPlaceRowContent(
    place: SavedPlace,
    onTogglePlace: (String) -> Unit,
) {
    val subtitle = if (place.distanceFromUserMeters.isNaN()) {
        "Distance pending location"
    } else {
        "${GeoUtils.formatDistance(place.distanceFromUserMeters)} away"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = place.isSelected,
            onCheckedChange = { onTogglePlace(place.id) },
        )
        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReturnToStartToggleRow(
    returnToCurrentPosition: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!returnToCurrentPosition) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Return to current position",
            style = MaterialTheme.typography.bodyMedium,
        )
        Switch(
            checked = returnToCurrentPosition,
            onCheckedChange = onToggle,
        )
    }
}

@Composable
private fun CalculateRouteButton(
    selectedCount: Int,
    hasLocation: Boolean,
    isLoading: Boolean,
    onCalculateClicked: () -> Unit,
) {
    Button(
        onClick = onCalculateClicked,
        enabled = selectedCount >= 1 && hasLocation && !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        Text(text = "Calculate Optimal Route ($selectedCount)")
    }
}

private fun buildPlanningPins(
    userLocation: LatLng?,
    places: List<SavedPlace>,
): List<MapPin> {
    return buildList {
        if (userLocation != null) {
            add(
                MapPin(
                    label = "",
                    location = userLocation,
                    isSelected = true,
                    isUserLocation = true,
                    placeId = null,
                ),
            )
        }
        for ((index, place) in places.withIndex()) {
            add(
                MapPin(
                    label = if (place.isSelected) "${index + 1}" else "",
                    location = LatLng(latitude = place.latitude, longitude = place.longitude),
                    isSelected = place.isSelected,
                    isUserLocation = false,
                    placeId = place.id,
                ),
            )
        }
    }
}
