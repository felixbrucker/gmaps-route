package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
    onMovePlace: (String, String) -> Unit,
    onToggleUseLiveLocationAsStartEnd: (Boolean) -> Unit,
    onToggleReturnToStart: (Boolean) -> Unit,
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
            onMovePlace = onMovePlace,
            onToggleUseLiveLocationAsStartEnd = onToggleUseLiveLocationAsStartEnd,
            onToggleReturnToStart = onToggleReturnToStart,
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
    onMovePlace: (String, String) -> Unit,
    onToggleUseLiveLocationAsStartEnd: (Boolean) -> Unit,
    onToggleReturnToStart: (Boolean) -> Unit,
    onCalculateClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLocation = (state.locationStatus as? LocationStatus.Ready)?.location
    val selectedPlaces = state.routeDraft.places.filter { it.isSelected }
    val firstSelectedPlaceId = selectedPlaces.firstOrNull()?.id
    val destinationCount = if (state.routeDraft.useLiveLocationAsStartEnd) {
        selectedPlaces.size
    } else {
        selectedPlaces.count { it.id != firstSelectedPlaceId }
    }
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
            onMovePlace = onMovePlace,
            startPlaceId = if (state.routeDraft.useLiveLocationAsStartEnd) null else firstSelectedPlaceId,
            modifier = Modifier.weight(1f),
        )
        UseLiveLocationAsStartEndToggleRow(
            useLiveLocationAsStartEnd = state.routeDraft.useLiveLocationAsStartEnd,
            onToggle = onToggleUseLiveLocationAsStartEnd,
        )
        ReturnToStartToggleRow(
            returnToStart = state.routeDraft.returnToStart,
            onToggle = onToggleReturnToStart,
        )
        CalculateRouteButton(
            selectedCount = destinationCount,
            canUseStart = !state.routeDraft.useLiveLocationAsStartEnd || activeLocation != null,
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
    onMovePlace: (String, String) -> Unit,
    startPlaceId: String?,
    modifier: Modifier = Modifier,
) {
    if (places.isEmpty()) {
        EmptyPlacesHint(modifier = modifier)
        return
    }
    val listState = rememberLazyListState()
    val draggedPlaceId = remember { mutableStateOf<String?>(null) }
    val draggedItemTop = remember { mutableFloatStateOf(0f) }
    val currentPlaces = rememberUpdatedState(places)
    val currentOnMovePlace = rememberUpdatedState(onMovePlace)
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items = places, key = { it.id }) { place ->
            val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == place.id }
            val dragOffset = if (draggedPlaceId.value == place.id && itemInfo != null) {
                draggedItemTop.floatValue - itemInfo.offset
            } else {
                0f
            }
            SavedPlaceRow(
                place = place,
                onTogglePlace = onTogglePlace,
                isStartEnd = place.id == startPlaceId,
                dragOffset = dragOffset,
                onDragStart = {
                    draggedPlaceId.value = place.id
                    draggedItemTop.floatValue = itemInfo?.offset?.toFloat() ?: 0f
                },
                onDrag = { deltaY ->
                    draggedItemTop.floatValue += deltaY
                    moveDraggedPlace(
                        draggedPlaceId = draggedPlaceId.value,
                        draggedItemTop = draggedItemTop.floatValue,
                        listState = listState,
                        places = currentPlaces.value,
                        onMovePlace = currentOnMovePlace.value,
                    )
                },
                onDragEnd = { draggedPlaceId.value = null },
            )
        }
    }
}

private fun moveDraggedPlace(
    draggedPlaceId: String?,
    draggedItemTop: Float,
    listState: LazyListState,
    places: List<SavedPlace>,
    onMovePlace: (String, String) -> Unit,
) {
    val draggedItem = listState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.key == draggedPlaceId } ?: return
    val draggedCenter = draggedItemTop + draggedItem.size / 2f
    val target = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
        draggedCenter >= item.offset && draggedCenter <= item.offset + item.size
    } ?: return
    val draggedId = draggedPlaceId ?: return
    val targetId = target.key as? String ?: return
    if (places.indexOfFirst { it.id == draggedId } != places.indexOfFirst { it.id == targetId }) {
        onMovePlace(draggedId, targetId)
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
    isStartEnd: Boolean,
    dragOffset: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val containerColor = if (place.isSelected) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = dragOffset }
            .clickable { onTogglePlace(place.id) },
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        SavedPlaceRowContent(
            place = place,
            onTogglePlace = onTogglePlace,
            isStartEnd = isStartEnd,
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
        )
    }
}

@Composable
private fun SavedPlaceRowContent(
    place: SavedPlace,
    onTogglePlace: (String) -> Unit,
    isStartEnd: Boolean,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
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
            if (isStartEnd) {
                Text(
                    text = "Start/end",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        DragHandle(
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
        )
    }
}

@Composable
private fun DragHandle(
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val currentOnDragStart = rememberUpdatedState(onDragStart)
    val currentOnDrag = rememberUpdatedState(onDrag)
    val currentOnDragEnd = rememberUpdatedState(onDragEnd)
    Icon(
        imageVector = Icons.Default.DragHandle,
        contentDescription = "Reorder place",
        modifier = Modifier.pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { currentOnDragStart.value() },
                onDragEnd = { currentOnDragEnd.value() },
                onDragCancel = { currentOnDragEnd.value() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    currentOnDrag.value(dragAmount.y)
                },
            )
        },
    )
}

@Composable
private fun UseLiveLocationAsStartEndToggleRow(
    useLiveLocationAsStartEnd: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    ToggleRow(
        label = "Use live location as start/end",
        checked = useLiveLocationAsStartEnd,
        onToggle = onToggle,
    )
}

@Composable
private fun ReturnToStartToggleRow(
    returnToStart: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    ToggleRow(
        label = "Return to start",
        checked = returnToStart,
        onToggle = onToggle,
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
        )
    }
}

@Composable
private fun CalculateRouteButton(
    selectedCount: Int,
    canUseStart: Boolean,
    isLoading: Boolean,
    onCalculateClicked: () -> Unit,
) {
    Button(
        onClick = onCalculateClicked,
        enabled = selectedCount >= 1 && canUseStart && !isLoading,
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
