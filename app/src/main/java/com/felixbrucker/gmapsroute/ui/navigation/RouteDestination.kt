package com.felixbrucker.gmapsroute.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed interface RouteDestination : NavKey {
    @Serializable
    data object SavedRoutes : RouteDestination

    @Serializable
    data object Planning : RouteDestination

    @Serializable
    data object OptimizedRoute : RouteDestination

    @Serializable
    data object Settings : RouteDestination
}
