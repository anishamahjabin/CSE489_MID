package com.cse489.landmarks.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cached landmark. Room is the single source of truth: the UI only ever reads this table.
 * lat/lon/score can be null if the server omitted them; the UI handles that.
 * [isDeleted] is our local soft-delete flag (hidden from list and map, shown under "Deleted").
 */
@Entity(tableName = "landmarks")
data class LandmarkEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val lat: Double?,
    val lon: Double?,
    val imageUrl: String?,
    val score: Double?,
    val visitCount: Int?,
    val avgDistance: Double?,
    val isDeleted: Boolean = false,
)
