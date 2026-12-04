package com.felixbrucker.gmapsroute.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gmaps_route_settings")

data class UserSettings(
    val maxDistanceMeters: Double,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            maxDistanceMeters = prefs[KEY_MAX_DISTANCE_METERS] ?: DEFAULT_MAX_DISTANCE_METERS,
        )
    }

    suspend fun updateMaxDistanceMeters(meters: Double) {
        withContext(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs[KEY_MAX_DISTANCE_METERS] = meters.coerceIn(500.0, 50_000.0)
            }
        }
    }

    private companion object {
        val KEY_MAX_DISTANCE_METERS = doublePreferencesKey("max_distance_meters")
        const val DEFAULT_MAX_DISTANCE_METERS = 5_000.0
    }
}
