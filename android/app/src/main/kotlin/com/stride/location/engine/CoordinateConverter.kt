package com.stride.location.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-precision coordinate converter between BD09 (Baidu Map), GCJ02 (Mars),
 * and WGS84 (Android GPS / GPX), plus geodesic distance, bearing, and offset math.
 */
object CoordinateConverter {

    private const val X_PI = PI * 3000.0 / 180.0
    private const val A = 6378245.0
    private const val EE = 0.00669342162296594323
    private const val EARTH_RADIUS_METERS = 6371008.8

    data class Coord(val lat: Double, val lng: Double)

    fun bd09ToGcj02(bdLat: Double, bdLng: Double): Coord {
        val x = bdLng - 0.0065
        val y = bdLat - 0.006
        val z = sqrt(x * x + y * y) - 0.00002 * sin(y * X_PI)
        val theta = atan2(y, x) - 0.000003 * cos(x * X_PI)
        val gcjLng = z * cos(theta)
        val gcjLat = z * sin(theta)
        return Coord(gcjLat, gcjLng)
    }

    fun gcj02ToBd09(gcjLat: Double, gcjLng: Double): Coord {
        val z = sqrt(gcjLng * gcjLng + gcjLat * gcjLat) + 0.00002 * sin(gcjLat * X_PI)
        val theta = atan2(gcjLat, gcjLng) + 0.000003 * cos(gcjLng * X_PI)
        val bdLng = z * cos(theta) + 0.0065
        val bdLat = z * sin(theta) + 0.006
        return Coord(bdLat, bdLng)
    }

    fun wgs84ToGcj02(wgsLat: Double, wgsLng: Double): Coord {
        if (outOfChina(wgsLat, wgsLng)) {
            return Coord(wgsLat, wgsLng)
        }
        val dLat = transformLat(wgsLng - 105.0, wgsLat - 35.0)
        val dLng = transformLng(wgsLng - 105.0, wgsLat - 35.0)
        val radLat = wgsLat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        val mgLat = wgsLat + (dLat * 180.0) / ((A * (1 - EE)) / (magic * sqrtMagic) * PI)
        val mgLng = wgsLng + (dLng * 180.0) / (A / sqrtMagic * cos(radLat) * PI)
        return Coord(mgLat, mgLng)
    }

    /**
     * Iterative high-precision GCJ02 -> WGS84 (sub-meter accuracy).
     */
    fun gcj02ToWgs84(gcjLat: Double, gcjLng: Double): Coord {
        if (outOfChina(gcjLat, gcjLng)) {
            return Coord(gcjLat, gcjLng)
        }
        var wgsLat = gcjLat
        var wgsLng = gcjLng
        for (i in 0 until 6) {
            val gcj = wgs84ToGcj02(wgsLat, wgsLng)
            val dLat = gcj.lat - gcjLat
            val dLng = gcj.lng - gcjLng
            wgsLat -= dLat
            wgsLng -= dLng
            if (abs(dLat) < 1e-9 && abs(dLng) < 1e-9) break
        }
        return Coord(wgsLat, wgsLng)
    }

    fun bd09ToWgs84(bdLat: Double, bdLng: Double): Coord {
        val gcj = bd09ToGcj02(bdLat, bdLng)
        return gcj02ToWgs84(gcj.lat, gcj.lng)
    }

    fun wgs84ToBd09(wgsLat: Double, wgsLng: Double): Coord {
        val gcj = wgs84ToGcj02(wgsLat, wgsLng)
        return gcj02ToBd09(gcj.lat, gcj.lng)
    }

    /**
     * Haversine great-circle distance in meters.
     */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Initial compass bearing in degrees [0, 360) from point 1 to point 2.
     */
    fun bearingDegrees(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lng2 - lng1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = atan2(y, x)
        return ((Math.toDegrees(theta) + 360.0) % 360.0).toFloat()
    }

    /**
     * Computes destination coordinate given start point, distance in meters, and compass bearing in degrees.
     */
    fun offsetMeters(lat: Double, lng: Double, distanceMeters: Double, bearingDegrees: Double): Coord {
        if (abs(distanceMeters) < 1e-6) return Coord(lat, lng)
        val angularDistance = distanceMeters / EARTH_RADIUS_METERS
        val bearingRad = Math.toRadians(bearingDegrees)
        val phi1 = Math.toRadians(lat)
        val lambda1 = Math.toRadians(lng)

        val sinPhi1 = sin(phi1)
        val cosPhi1 = cos(phi1)
        val sinAd = sin(angularDistance)
        val cosAd = cos(angularDistance)

        val phi2 = asin(sinPhi1 * cosAd + cosPhi1 * sinAd * cos(bearingRad))
        val lambda2 = lambda1 + atan2(
            sin(bearingRad) * sinAd * cosPhi1,
            cosAd - sinPhi1 * sin(phi2)
        )
        return Coord(Math.toDegrees(phi2), Math.toDegrees(lambda2))
    }

    private fun outOfChina(lat: Double, lng: Double): Boolean {
        return lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
