package com.felixbrucker.gmapsroute.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.felixbrucker.gmapsroute.MainActivity
import com.felixbrucker.gmapsroute.R
import com.felixbrucker.gmapsroute.domain.GeoUtils
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RouteNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notificationManager: NotificationManagerCompat =
        NotificationManagerCompat.from(context)

    init {
        createChannel()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        notificationManager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun showDestinationNotification(route: OptimizedRoute) {
        val stops = route.stops
        if (stops.size < 2) return

        val clampedIndex = route.activeStopIndex.coerceIn(1, stops.lastIndex)
        val currentStop = stops[clampedIndex]
        val leg = route.legs.getOrNull(clampedIndex - 1)
        val totalDestinations = stops.size - 1
        val isFirstStop = clampedIndex == 1
        val isLastStop = clampedIndex == stops.lastIndex

        val subtitle = if (leg != null) {
            "Stop $clampedIndex of $totalDestinations • ${GeoUtils.formatDistance(leg.distanceMeters)} (${GeoUtils.formatDuration(leg.durationSeconds)} walk)"
        } else {
            "Stop $clampedIndex of $totalDestinations"
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val navigateIntent = createGoogleMapsWalkingPendingIntent(
            latitude = currentStop.latitude,
            longitude = currentStop.longitude,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(currentStop.name)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_directions, "Navigate", navigateIntent)

        if (!isFirstStop) {
            val prevIntent = createStepPendingIntent(
                action = RouteActionReceiver.ACTION_PREVIOUS,
                routeId = route.routeId,
                requestCode = REQUEST_PREV,
            )
            builder.addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
        }

        if (isLastStop) {
            val finishIntent = createStepPendingIntent(
                action = RouteActionReceiver.ACTION_FINISH,
                routeId = route.routeId,
                requestCode = REQUEST_FINISH,
            )
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Finish", finishIntent)
        } else {
            val nextIntent = createStepPendingIntent(
                action = RouteActionReceiver.ACTION_NEXT,
                routeId = route.routeId,
                requestCode = REQUEST_NEXT,
            )
            builder.addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
        }

        notificationManager.notify(NOTIFICATION_ID, builder.build())
    }

    fun cancelNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun createGoogleMapsWalkingPendingIntent(
        latitude: Double,
        longitude: Double,
    ): PendingIntent {
        val navUri = "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=walking".toUri()
        val intent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage(GOOGLE_MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_NAVIGATE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createStepPendingIntent(
        action: String,
        routeId: Long,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, RouteActionReceiver::class.java).apply {
            this.action = action
            putExtra(RouteActionReceiver.EXTRA_ROUTE_ID, routeId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val CHANNEL_ID = "walking_route_channel"
        const val NOTIFICATION_ID = 1001
        const val REQUEST_OPEN_APP = 10
        const val REQUEST_NAVIGATE = 11
        const val REQUEST_PREV = 12
        const val REQUEST_NEXT = 13
        const val REQUEST_FINISH = 14
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    }
}
