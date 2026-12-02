package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quake_events")
data class QuakeEventEntity(
    @PrimaryKey val id: String,
    val source: String, // "BMKG" or "USGS"
    val title: String,
    val region: String,
    val magnitude: Double,
    val depthKm: Double,
    val latitude: Double,
    val longitude: Double,
    val occurredAtMillis: Long,
    val distanceToTarakanKm: Double,
    val distanceToFaultKm: Double,
    val feltReport: String,
    val tsunamiPotential: String,
    val shakemapUrl: String?,
    val isTarakanZone: Boolean
)
