package com.stride.location.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.LoopMode

data class SavedRoute(
    val id: Long = 0L,
    val name: String,
    val points: List<GeoPoint>,
    val totalDistanceMeters: Double,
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
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "points" to points.map { mapOf("lat" to it.lat, "lng" to it.lng) },
        "pointCount" to points.size,
        "totalDistanceMeters" to totalDistanceMeters,
        "minSpeedMps" to minSpeedMps,
        "maxSpeedMps" to maxSpeedMps,
        "driftEnabled" to driftEnabled,
        "maxDriftMeters" to maxDriftMeters,
        "cadenceEnabled" to cadenceEnabled,
        "minCadenceSpm" to minCadenceSpm,
        "maxCadenceSpm" to maxCadenceSpm,
        "loopMode" to loopMode,
        "createdAt" to createdAt
    )
}

data class SavedPlace(
    val id: Long = 0L,
    val name: String,
    val address: String,
    val bdLat: Double,
    val bdLng: Double,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "address" to address,
        "lat" to bdLat,
        "lng" to bdLng,
        "createdAt" to createdAt
    )
}

class RouteStore(context: Context) : SQLiteOpenHelper(context, "stride_routes_v2.db", null, 2) {

    private val gson = Gson()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE saved_routes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                points_json TEXT NOT NULL,
                total_distance REAL NOT NULL,
                min_speed REAL NOT NULL,
                max_speed REAL NOT NULL,
                drift_enabled INTEGER NOT NULL,
                max_drift REAL NOT NULL,
                cadence_enabled INTEGER NOT NULL,
                min_cadence INTEGER NOT NULL,
                max_cadence INTEGER NOT NULL,
                loop_mode TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createPlacesTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createPlacesTable(db)
        }
    }

    private fun createPlacesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_places (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                address TEXT NOT NULL,
                bd_lat REAL NOT NULL,
                bd_lng REAL NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    fun insert(route: SavedRoute): Long {
        val cv = ContentValues().apply {
            put("name", route.name)
            put("points_json", gson.toJson(route.points))
            put("total_distance", route.totalDistanceMeters)
            put("min_speed", route.minSpeedMps)
            put("max_speed", route.maxSpeedMps)
            put("drift_enabled", if (route.driftEnabled) 1 else 0)
            put("max_drift", route.maxDriftMeters)
            put("cadence_enabled", if (route.cadenceEnabled) 1 else 0)
            put("min_cadence", route.minCadenceSpm)
            put("max_cadence", route.maxCadenceSpm)
            put("loop_mode", route.loopMode)
            put("created_at", route.createdAt)
        }
        return writableDatabase.insert("saved_routes", null, cv)
    }

    fun getAll(): List<SavedRoute> {
        val list = mutableListOf<SavedRoute>()
        val type = object : TypeToken<List<GeoPoint>>() {}.type
        readableDatabase.query(
            "saved_routes", null, null, null, null, null, "created_at DESC"
        ).use { c ->
            while (c.moveToNext()) {
                val json = c.getString(c.getColumnIndexOrThrow("points_json"))
                val pts = runCatching { gson.fromJson<List<GeoPoint>>(json, type) }.getOrNull().orEmpty()
                list.add(
                    SavedRoute(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        points = pts,
                        totalDistanceMeters = c.getDouble(c.getColumnIndexOrThrow("total_distance")),
                        minSpeedMps = c.getDouble(c.getColumnIndexOrThrow("min_speed")),
                        maxSpeedMps = c.getDouble(c.getColumnIndexOrThrow("max_speed")),
                        driftEnabled = c.getInt(c.getColumnIndexOrThrow("drift_enabled")) != 0,
                        maxDriftMeters = c.getDouble(c.getColumnIndexOrThrow("max_drift")),
                        cadenceEnabled = c.getInt(c.getColumnIndexOrThrow("cadence_enabled")) != 0,
                        minCadenceSpm = c.getInt(c.getColumnIndexOrThrow("min_cadence")),
                        maxCadenceSpm = c.getInt(c.getColumnIndexOrThrow("max_cadence")),
                        loopMode = c.getString(c.getColumnIndexOrThrow("loop_mode")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun getById(id: Long): SavedRoute? = getAll().firstOrNull { it.id == id }

    fun deleteById(id: Long) {
        writableDatabase.delete("saved_routes", "id = ?", arrayOf(id.toString()))
    }

    fun insertPlace(place: SavedPlace): Long {
        val cv = ContentValues().apply {
            put("name", place.name)
            put("address", place.address)
            put("bd_lat", place.bdLat)
            put("bd_lng", place.bdLng)
            put("created_at", place.createdAt)
        }
        return writableDatabase.insert("saved_places", null, cv)
    }

    fun getAllPlaces(): List<SavedPlace> {
        val list = mutableListOf<SavedPlace>()
        readableDatabase.query(
            "saved_places", null, null, null, null, null, "created_at DESC"
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SavedPlace(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        address = c.getString(c.getColumnIndexOrThrow("address")),
                        bdLat = c.getDouble(c.getColumnIndexOrThrow("bd_lat")),
                        bdLng = c.getDouble(c.getColumnIndexOrThrow("bd_lng")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun deletePlaceById(id: Long) {
        writableDatabase.delete("saved_places", "id = ?", arrayOf(id.toString()))
    }
}
