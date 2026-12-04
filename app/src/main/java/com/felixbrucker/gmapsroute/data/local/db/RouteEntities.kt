package com.felixbrucker.gmapsroute.data.local.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val originLat: Double,
    val originLng: Double,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val activeStopIndex: Int,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "route_stops",
    foreignKeys = [
        ForeignKey(
            entity = RouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["routeId"])],
)
data class RouteStopEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routeId: Long,
    val orderIndex: Int,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isOriginOrReturn: Boolean,
    val legDistanceFromPrevMeters: Double,
    val legDurationFromPrevSeconds: Double,
)

data class RouteWithStops(
    @Embedded
    val route: RouteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routeId",
    )
    val stops: List<RouteStopEntity>,
)
