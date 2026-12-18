package com.felixbrucker.gmapsroute.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felixbrucker.gmapsroute.data.local.SettingsRepository
import com.felixbrucker.gmapsroute.data.local.UserSettings
import com.felixbrucker.gmapsroute.data.repository.LocationRepository
import com.felixbrucker.gmapsroute.data.repository.LocationResult
import com.felixbrucker.gmapsroute.data.repository.RouteRepository
import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute
import com.felixbrucker.gmapsroute.domain.model.RouteDraft
import com.felixbrucker.gmapsroute.notification.RouteNotificationManager
import com.felixbrucker.gmapsroute.ui.navigation.RouteDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Collections.emptyList
import javax.inject.Inject

sealed interface RouteNavEvent {
    data class Push(val destination: RouteDestination) : RouteNavEvent
    data object Pop : RouteNavEvent
    data object PopToRoot : RouteNavEvent
}

sealed interface LocationStatus {
    data object Loading : LocationStatus
    data class Ready(val location: LatLng, val isLastKnown: Boolean) : LocationStatus
    data class LastKnownPrompt(val lastKnown: LatLng) : LocationStatus
    data object Unavailable : LocationStatus
}

data class RouteUiState(
    val locationStatus: LocationStatus,
    val routeDraft: RouteDraft,
    val optimizedRoute: OptimizedRoute?,
    val savedRoutes: List<OptimizedRoute>,
    val settings: UserSettings,
    val isLoading: Boolean,
    val snackbarMessage: String?,
)

@HiltViewModel
class RouteViewModel @Inject constructor(
    private val routeRepository: RouteRepository,
    private val locationRepository: LocationRepository,
    private val settingsRepository: SettingsRepository,
    private val routeNotificationManager: RouteNotificationManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RouteUiState(
            locationStatus = LocationStatus.Loading,
            routeDraft = RouteDraft(),
            optimizedRoute = null,
            savedRoutes = emptyList(),
            settings = UserSettings(maxDistanceMeters = 5_000.0),
            isLoading = false,
            snackbarMessage = null,
        ),
    )
    val uiState: StateFlow<RouteUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<RouteNavEvent>(Channel.BUFFERED)
    val navigationEvents: Flow<RouteNavEvent> = _navigationEvents.receiveAsFlow()

    init {
        observeSettings()
        observeSavedRoutes()
        refreshLocation()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    private fun observeSavedRoutes() {
        viewModelScope.launch {
            routeRepository.observeSavedRoutes().collect { routes ->
                _uiState.update { state ->
                    val updatedOptimized = state.optimizedRoute?.let { current ->
                        routes.find { it.routeId == current.routeId } ?: current
                    }
                    state.copy(
                        savedRoutes = routes,
                        optimizedRoute = updatedOptimized,
                    )
                }
            }
        }
    }

    fun refreshLocation() {
        _uiState.update { it.copy(locationStatus = LocationStatus.Loading) }
        viewModelScope.launch {
            val newStatus = when (val result = locationRepository.fetchLocation()) {
                is LocationResult.Live -> LocationStatus.Ready(
                    location = result.location,
                    isLastKnown = false,
                )
                is LocationResult.LastKnownAvailable -> LocationStatus.LastKnownPrompt(
                    lastKnown = result.location,
                )
                LocationResult.Unavailable -> LocationStatus.Unavailable
            }
            applyLocationStatus(newStatus)
        }
    }

    fun onUseLastKnownLocation() {
        val prompt = _uiState.value.locationStatus as? LocationStatus.LastKnownPrompt ?: return
        applyLocationStatus(
            LocationStatus.Ready(location = prompt.lastKnown, isLastKnown = true),
        )
    }

    private fun applyLocationStatus(status: LocationStatus) {
        val activeLocation = (status as? LocationStatus.Ready)?.location
        _uiState.update { state ->
            val updatedPlaces = if (state.routeDraft.places.isNotEmpty() && activeLocation != null) {
                routeRepository.updatePlaceDistances(
                    places = state.routeDraft.places,
                    userLocation = activeLocation,
                    maxDistanceMeters = state.settings.maxDistanceMeters,
                )
            } else {
                state.routeDraft.places
            }
            state.copy(
                locationStatus = status,
                routeDraft = state.routeDraft.copy(places = updatedPlaces),
            )
        }
    }

    fun onSharedTextReceived(sharedText: String) {
        _navigationEvents.trySend(RouteNavEvent.Push(RouteDestination.Planning))
        _uiState.update {
            it.copy(
                isLoading = true,
                snackbarMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                var activeLocation = (_uiState.value.locationStatus as? LocationStatus.Ready)?.location
                if (activeLocation == null) {
                    when (val result = locationRepository.fetchLocation()) {
                        is LocationResult.Live -> {
                            activeLocation = result.location
                            applyLocationStatus(LocationStatus.Ready(result.location, isLastKnown = false))
                        }
                        is LocationResult.LastKnownAvailable -> {
                            activeLocation = result.location
                            applyLocationStatus(LocationStatus.LastKnownPrompt(result.location))
                        }
                        LocationResult.Unavailable -> {}
                    }
                }

                val (title, sortedPlaces) = routeRepository.importSharedList(
                    sharedText = sharedText,
                    userLocation = activeLocation,
                    maxDistanceMeters = _uiState.value.settings.maxDistanceMeters,
                )
                _uiState.update { state ->
                    val resolvedTitle = title.ifBlank { state.routeDraft.title }
                    state.copy(
                        routeDraft = state.routeDraft.copy(title = resolvedTitle, places = sortedPlaces),
                        isLoading = false,
                    )
                }
            } catch (ex: Exception) {
                Timber.tag(TAG).e(ex, "Failed to import shared Google Maps list")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        snackbarMessage = ex.message ?: "Could not parse the shared Google Maps list.",
                    )
                }
            }
        }
    }

    fun onTogglePlace(placeId: String) {
        _uiState.update { state ->
            val updated = state.routeDraft.places.map { place ->
                if (place.id == placeId) place.copy(isSelected = !place.isSelected) else place
            }
            state.copy(routeDraft = state.routeDraft.copy(places = updated))
        }
    }

    fun onToggleUseLiveLocationAsStartEnd(enabled: Boolean) {
        _uiState.update { it.copy(routeDraft = it.routeDraft.copy(useLiveLocationAsStartEnd = enabled)) }
    }

    fun onToggleReturnToStart(enabled: Boolean) {
        _uiState.update { it.copy(routeDraft = it.routeDraft.copy(returnToStart = enabled)) }
    }

    fun onMovePlace(placeId: String, targetPlaceId: String) {
        _uiState.update { state ->
            val places = state.routeDraft.places.toMutableList()
            val fromIndex = places.indexOfFirst { it.id == placeId }
            val toIndex = places.indexOfFirst { it.id == targetPlaceId }
            if (fromIndex == -1 || toIndex == -1 || fromIndex == toIndex) {
                state
            } else {
                val place = places.removeAt(fromIndex)
                places.add(toIndex, place)
                state.copy(routeDraft = state.routeDraft.copy(places = places))
            }
        }
    }

    fun onTitleChanged(newTitle: String) {
        _uiState.update { state ->
            state.copy(
                routeDraft = state.routeDraft.copy(title = newTitle),
                optimizedRoute = state.optimizedRoute?.copy(
                    title = newTitle,
                    isModified = true,
                ),
            )
        }
    }

    fun onCalculateOptimalRoute() {
        val state = _uiState.value
        val activeLocation = (state.locationStatus as? LocationStatus.Ready)?.location
        if (state.routeDraft.useLiveLocationAsStartEnd && activeLocation == null) {
            _uiState.update {
                it.copy(snackbarMessage = "Live location is required. Retry GPS or use last known location.")
            }
            return
        }
        val startPlace = if (state.routeDraft.useLiveLocationAsStartEnd) {
            null
        } else {
            state.routeDraft.places.firstOrNull { it.isSelected }
        }
        val selected = state.routeDraft.places.filter {
            it.isSelected && it.id != startPlace?.id
        }
        if (selected.isEmpty()) {
            _uiState.update {
                it.copy(snackbarMessage = "Select at least one destination besides the start.")
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, snackbarMessage = null) }
        viewModelScope.launch {
            try {
                val route = routeRepository.calculateOptimalRoute(
                    title = state.routeDraft.title,
                    userLocation = activeLocation,
                    selectedPlaces = selected,
                    startPlace = startPlace,
                    useLiveLocationAsStartEnd = state.routeDraft.useLiveLocationAsStartEnd,
                    returnToStart = state.routeDraft.returnToStart,
                )
                _uiState.update {
                    it.copy(
                        optimizedRoute = route,
                        isLoading = false,
                    )
                }
                _navigationEvents.trySend(RouteNavEvent.Push(RouteDestination.OptimizedRoute))
            } catch (ex: Exception) {
                Timber.tag(TAG).e(ex, "Route calculation failed")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        snackbarMessage = ex.message ?: "Failed to calculate walking route.",
                    )
                }
            }
        }
    }

    private fun resetPlanningState(snackbarMessage: String? = null) {
        _uiState.update {
            it.copy(
                routeDraft = RouteDraft(),
                optimizedRoute = null,
                snackbarMessage = snackbarMessage,
            )
        }
    }

    fun onSaveOptimizedRoute() {
        val route = _uiState.value.optimizedRoute ?: return
        viewModelScope.launch {
            try {
                routeRepository.saveRoute(route)
                resetPlanningState("Route saved.")
                _navigationEvents.trySend(RouteNavEvent.PopToRoot)
            } catch (ex: Exception) {
                Timber.tag(TAG).e(ex, "Failed to save route")
                _uiState.update { it.copy(snackbarMessage = "Failed to save route.") }
            }
        }
    }

    fun onStartRouteNavigation(routeToStart: OptimizedRoute? = null) {
        val target = routeToStart ?: _uiState.value.optimizedRoute ?: return
        viewModelScope.launch {
            try {
                val persisted = routeRepository.saveRoute(target)
                if (routeToStart == null) {
                    resetPlanningState()
                } else {
                    _uiState.update { it.copy(optimizedRoute = persisted) }
                }
                routeNotificationManager.showDestinationNotification(persisted)
                if (routeToStart == null) {
                    _navigationEvents.trySend(RouteNavEvent.PopToRoot)
                }
            } catch (ex: Exception) {
                Timber.tag(TAG).e(ex, "Failed to start route notification")
                _uiState.update { it.copy(snackbarMessage = "Failed to start navigation notification.") }
            }
        }
    }

    fun onOpenSavedRoute(route: OptimizedRoute) {
        _uiState.update {
            it.copy(
                optimizedRoute = route,
                snackbarMessage = null,
            )
        }
    }

    fun onDeleteSavedRoute(routeId: Long) {
        viewModelScope.launch {
            routeRepository.deleteRoute(routeId)
        }
    }

    fun onResetPlanningState() {
        resetPlanningState()
    }

    fun onSaveSettings(maxDistanceMeters: Double) {
        viewModelScope.launch {
            settingsRepository.updateMaxDistanceMeters(maxDistanceMeters)
            _navigationEvents.trySend(RouteNavEvent.Pop)
        }
    }

    fun onDismissError() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private companion object {
        const val TAG = "RouteViewModel"
    }
}
