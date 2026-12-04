package com.felixbrucker.gmapsroute.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.felixbrucker.gmapsroute.data.repository.RouteRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class RouteActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var routeRepository: RouteRepository

    @Inject
    lateinit var routeNotificationManager: RouteNotificationManager

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val routeId = intent.getLongExtra(EXTRA_ROUTE_ID, -1L)

        if (action == ACTION_FINISH) {
            routeNotificationManager.cancelNotification()
            if (routeId <= 0L) return

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    routeRepository.updateActiveStopIndex(routeId = routeId, newIndex = 1)
                } catch (ex: Exception) {
                    Timber.tag(TAG).e(ex, "Failed to reset active stop index on finish")
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        if (routeId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val route = routeRepository.getRouteById(routeId) ?: return@launch
                val maxIndex = route.stops.lastIndex
                if (maxIndex < 1) return@launch

                val nextIndex = when (action) {
                    ACTION_PREVIOUS -> (route.activeStopIndex - 1).coerceAtLeast(1)
                    ACTION_NEXT -> (route.activeStopIndex + 1).coerceAtMost(maxIndex)
                    else -> route.activeStopIndex
                }

                if (nextIndex != route.activeStopIndex) {
                    routeRepository.updateActiveStopIndex(routeId = routeId, newIndex = nextIndex)
                }
                routeNotificationManager.showDestinationNotification(
                    route.copy(activeStopIndex = nextIndex),
                )
            } catch (ex: Exception) {
                Timber.tag(TAG).e(ex, "Failed to handle notification action %s", action)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "RouteActionReceiver"
        const val ACTION_PREVIOUS = "com.felixbrucker.gmapsroute.ACTION_PREVIOUS"
        const val ACTION_NEXT = "com.felixbrucker.gmapsroute.ACTION_NEXT"
        const val ACTION_FINISH = "com.felixbrucker.gmapsroute.ACTION_FINISH"
        const val EXTRA_ROUTE_ID = "extra_route_id"
    }
}
