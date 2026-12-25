package com.stride.location.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.LoopMode

@Entity(tableName = "saved_routes")
data class SavedRouteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val pointsJson: String,
    val totalDistanceMeters: Double,
    val pointCount: Int,
    val minSpeedMps: Double,
    val maxSpeedMps: Double,
    val driftEnabled: Boolean,
    val maxDriftMeters: Double,
    val cadenceEnabled: Boolean,
    val minCadenceSpm: Int,
    val maxCadenceSpm: Int,
    val loopMode: String = LoopMode.ONCE.name,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun decodePoints(): List<GeoPoint> {
        val type = object : TypeToken<List<GeoPoint>>() {}.type
        return runCatching { Gson().fromJson<List<GeoPoint>>(pointsJson, type) }.getOrNull().orEmpty()
    }

    companion object {
        fun encodePoints(points: List<GeoPoint>): String = Gson().toJson(points)
    }
}
