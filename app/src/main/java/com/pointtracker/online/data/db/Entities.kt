package com.pointtracker.online.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A saved place. Coordinates are stored at full double precision and are never rounded, and two
 * places a metre apart stay two places: the row identity is the id, never the position.
 */
@Entity(tableName = "saved_places")
data class SavedPlace(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lat: Double,
    val lon: Double,
    val accuracyAtSaveM: Float,
    val category: String = "",
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_settings")
data class UserSettings(
    @PrimaryKey val id: Int = 1,
    val language: String = "en",
    val theme: String = "system",
    val lastCentreLat: Double = 30.0444,
    val lastCentreLon: Double = 31.2357,
    val lastZoom: Double = 15.0,
    val accuracyWarnings: Boolean = true
)
