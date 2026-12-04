package com.felixbrucker.gmapsroute.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RouteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoute(route: RouteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStops(stops: List<RouteStopEntity>)

    @Update
    suspend fun updateRoute(route: RouteEntity)

    @Transaction
    @Query("SELECT * FROM routes ORDER BY title COLLATE NOCASE ASC")
    fun observeAllRoutesWithStops(): Flow<List<RouteWithStops>>

    @Transaction
    @Query("SELECT * FROM routes WHERE id = :routeId")
    suspend fun getRouteWithStops(routeId: Long): RouteWithStops?

    @Query("UPDATE routes SET activeStopIndex = :activeStopIndex WHERE id = :routeId")
    suspend fun updateActiveStopIndex(routeId: Long, activeStopIndex: Int)

    @Query("DELETE FROM routes WHERE id = :routeId")
    suspend fun deleteRouteById(routeId: Long)
}
