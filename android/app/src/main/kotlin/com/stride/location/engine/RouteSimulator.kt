package com.stride.location.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin route & physics simulator supporting:
 * 1. Smoothly fluctuating speed within [minSpeedMps, maxSpeedMps]
 * 2. Smooth small-amplitude random lateral drift perpendicular to route heading
 * 3. Realistic step cadence (steps/min) and cumulative step counting
 * 4. ONCE, LOOP, and PING_PONG route playback with seek & pause/resume
 */
class RouteSimulator(
    waypointsBd09: List<GeoPoint>,
    @Volatile private var config: SimulationConfig,
    private val random: Random = Random.Default
) {

    data class TickResult(
        val bdPoint: GeoPoint,
        val wgsPoint: GeoPoint,
        val bearing: Float,
        val speedMps: Double,
        val lateralDriftMeters: Double,
        val distanceTraveledMeters: Double,
        val totalDistanceMeters: Double,
        val progress: Float,
        val cadenceSpm: Int,
        val stepDelta: Int,
        val totalSteps: Long,
        val finished: Boolean
    )

    private val points: List<GeoPoint> = waypointsBd09.toList()
    private val cumulativeDistances: DoubleArray
    val totalDistanceMeters: Double

    // Motion state
    private var currentDistanceAlongRoute = 0.0
    private var totalDistanceTraveled = 0.0
    private var forward = true
    private var finished = false
    private var smoothedBearing: Float? = null

    // Smooth speed fluctuation state (mean-reverting target interpolation)
    private var currentSpeedMps: Double
    private var targetSpeedMps: Double
    private var speedChangeTimerSec = 0.0

    // Smooth lateral drift state (Ornstein-Uhlenbeck-like smooth sway + micro jitter)
    private var currentDriftMeters = 0.0
    private var targetDriftMeters = 0.0
    private var driftChangeTimerSec = 0.0

    // Step cadence state
    private var currentCadenceSpm: Double
    private var targetCadenceSpm: Double
    private var cadenceTimerSec = 0.0
    private var fractionalSteps = 0.0
    private var totalSteps = 0L

    init {
        require(points.size >= 2) { "RouteSimulator requires at least 2 waypoints." }
        cumulativeDistances = DoubleArray(points.size)
        var acc = 0.0
        for (i in 1 until points.size) {
            acc += CoordinateConverter.distanceMeters(
                points[i - 1].lat, points[i - 1].lng,
                points[i].lat, points[i].lng
            )
            cumulativeDistances[i] = acc
        }
        totalDistanceMeters = max(acc, 0.1)

        val lo = min(config.minSpeedMps, config.maxSpeedMps).coerceAtLeast(0.1)
        val hi = max(config.minSpeedMps, config.maxSpeedMps).coerceAtLeast(lo)
        currentSpeedMps = (lo + hi) / 2.0
        targetSpeedMps = sampleRange(lo, hi)

        val cadLo = min(config.minCadenceSpm, config.maxCadenceSpm).coerceAtLeast(40)
        val cadHi = max(config.minCadenceSpm, config.maxCadenceSpm).coerceAtLeast(cadLo)
        currentCadenceSpm = (cadLo + cadHi) / 2.0
        targetCadenceSpm = sampleRange(cadLo.toDouble(), cadHi.toDouble())
    }

    fun updateConfig(newConfig: SimulationConfig) {
        this.config = newConfig
        // If user switched from ONCE to LOOP/PING_PONG after reaching 100%, resume seamlessly
        if (finished && newConfig.loopMode != LoopMode.ONCE) {
            finished = false
            if (newConfig.loopMode == LoopMode.LOOP) {
                currentDistanceAlongRoute = 0.0
                forward = true
            } else if (newConfig.loopMode == LoopMode.PING_PONG) {
                forward = false
            }
        }
    }

    fun seekToProgress(progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        currentDistanceAlongRoute = clamped * totalDistanceMeters
        finished = false
    }

    fun tick(deltaSeconds: Double): TickResult {
        val dt = deltaSeconds.coerceIn(0.05, 5.0)
        if (finished) {
            val endPt = points.last()
            val endWgs = CoordinateConverter.bd09ToWgs84(endPt.lat, endPt.lng)
            return TickResult(
                bdPoint = endPt,
                wgsPoint = GeoPoint(endWgs.lat, endWgs.lng),
                bearing = smoothedBearing ?: 0f,
                speedMps = 0.0,
                lateralDriftMeters = 0.0,
                distanceTraveledMeters = totalDistanceTraveled,
                totalDistanceMeters = totalDistanceMeters,
                progress = 1f,
                cadenceSpm = 0,
                stepDelta = 0,
                totalSteps = totalSteps,
                finished = true
            )
        }

        // 1. Update fluctuating speed smoothly within [minSpeedMps, maxSpeedMps]
        val minSpd = min(config.minSpeedMps, config.maxSpeedMps).coerceAtLeast(0.1)
        val maxSpd = max(config.minSpeedMps, config.maxSpeedMps).coerceAtLeast(minSpd)
        speedChangeTimerSec -= dt
        if (speedChangeTimerSec <= 0.0) {
            targetSpeedMps = sampleRange(minSpd, maxSpd)
            speedChangeTimerSec = sampleRange(2.5, 6.0)
        }
        val speedAlpha = (dt * 0.85).coerceIn(0.05, 0.7)
        currentSpeedMps += (targetSpeedMps - currentSpeedMps) * speedAlpha
        val microSpeedNoise = (random.nextDouble() - 0.5) * (maxSpd - minSpd) * 0.06
        currentSpeedMps = (currentSpeedMps + microSpeedNoise).coerceIn(minSpd, maxSpd)

        val effectiveSpeed = currentSpeedMps * config.playbackSpeedMultiplier.coerceIn(0.25, 10.0)
        val stepDist = effectiveSpeed * dt
        totalDistanceTraveled += stepDist

        // 2. Advance along route according to loop mode
        if (forward) {
            currentDistanceAlongRoute += stepDist
            if (currentDistanceAlongRoute >= totalDistanceMeters) {
                when (config.loopMode) {
                    LoopMode.ONCE -> {
                        currentDistanceAlongRoute = totalDistanceMeters
                        finished = true
                    }
                    LoopMode.LOOP -> {
                        currentDistanceAlongRoute %= totalDistanceMeters
                    }
                    LoopMode.PING_PONG -> {
                        currentDistanceAlongRoute = totalDistanceMeters -
                            (currentDistanceAlongRoute - totalDistanceMeters).coerceAtMost(totalDistanceMeters)
                        forward = false
                    }
                }
            }
        } else {
            currentDistanceAlongRoute -= stepDist
            if (currentDistanceAlongRoute <= 0.0) {
                currentDistanceAlongRoute = abs(currentDistanceAlongRoute).coerceAtMost(totalDistanceMeters)
                forward = true
            }
        }

        // 3. Interpolate base position & smoothly damped heading along polyline
        val (baseLat, baseLng, rawBearing) = interpolateAtDistance(currentDistanceAlongRoute)
        val targetBearing = if (forward) rawBearing else (rawBearing + 180f) % 360f
        val bearing = smoothBearing(targetBearing, dt)

        // 4. Compute small smooth random lateral drift around the route
        val appliedDrift: Double
        val finalBdLat: Double
        val finalBdLng: Double
        if (config.driftEnabled && config.maxDriftMeters > 0.05 && !finished) {
            val maxDrift = config.maxDriftMeters.coerceIn(0.0, 25.0)
            driftChangeTimerSec -= dt
            if (driftChangeTimerSec <= 0.0) {
                targetDriftMeters = sampleRange(-maxDrift, maxDrift)
                driftChangeTimerSec = sampleRange(2.0, 5.0)
            }
            val driftAlpha = (dt * 0.65).coerceIn(0.05, 0.6)
            currentDriftMeters += (targetDriftMeters - currentDriftMeters) * driftAlpha
            // Add subtle GPS micro-jitter
            val microJitter = (random.nextDouble() - 0.5) * maxDrift * 0.12
            currentDriftMeters = (currentDriftMeters + microJitter).coerceIn(-maxDrift, maxDrift)

            // Taper drift smoothly near the very start/end of the route
            val progressFrac = (currentDistanceAlongRoute / totalDistanceMeters).coerceIn(0.0, 1.0)
            val edgeTaper = sin(progressFrac * PI).coerceIn(0.15, 1.0)
            appliedDrift = currentDriftMeters * edgeTaper

            val perpBearing = (bearing + 90.0) % 360.0
            val drifted = CoordinateConverter.offsetMeters(baseLat, baseLng, appliedDrift, perpBearing)
            finalBdLat = drifted.lat
            finalBdLng = drifted.lng
        } else {
            appliedDrift = 0.0
            finalBdLat = baseLat
            finalBdLng = baseLng
        }

        // 5. Compute simulated step cadence & increment
        val cadLo = min(config.minCadenceSpm, config.maxCadenceSpm).coerceAtLeast(40)
        val cadHi = max(config.minCadenceSpm, config.maxCadenceSpm).coerceAtLeast(cadLo)
        val stepDelta: Int
        val reportedCadence: Int
        if (config.cadenceEnabled && !finished) {
            if (config.linkCadenceToSpeed && maxSpd > minSpd) {
                val speedRatio = ((currentSpeedMps - minSpd) / (maxSpd - minSpd)).coerceIn(0.0, 1.0)
                val baseTarget = cadLo + speedRatio * (cadHi - cadLo)
                targetCadenceSpm = (baseTarget + (random.nextDouble() - 0.5) * 4.0)
                    .coerceIn(cadLo.toDouble(), cadHi.toDouble())
            } else {
                cadenceTimerSec -= dt
                if (cadenceTimerSec <= 0.0) {
                    targetCadenceSpm = sampleRange(cadLo.toDouble(), cadHi.toDouble())
                    cadenceTimerSec = sampleRange(2.0, 4.5)
                }
            }
            currentCadenceSpm += (targetCadenceSpm - currentCadenceSpm) * (dt * 0.7).coerceIn(0.05, 0.7)
            currentCadenceSpm = currentCadenceSpm.coerceIn(cadLo.toDouble(), cadHi.toDouble())
            reportedCadence = currentCadenceSpm.toInt()

            fractionalSteps += (currentCadenceSpm / 60.0) * dt * config.playbackSpeedMultiplier.coerceIn(0.25, 5.0)
            stepDelta = fractionalSteps.toInt()
            if (stepDelta > 0) {
                fractionalSteps -= stepDelta
                totalSteps += stepDelta
            }
        } else {
            reportedCadence = 0
            stepDelta = 0
        }

        val wgs = CoordinateConverter.bd09ToWgs84(finalBdLat, finalBdLng)
        val progress = (currentDistanceAlongRoute / totalDistanceMeters).toFloat().coerceIn(0f, 1f)

        return TickResult(
            bdPoint = GeoPoint(finalBdLat, finalBdLng),
            wgsPoint = GeoPoint(wgs.lat, wgs.lng),
            bearing = bearing,
            speedMps = if (finished) 0.0 else effectiveSpeed,
            lateralDriftMeters = appliedDrift,
            distanceTraveledMeters = totalDistanceTraveled,
            totalDistanceMeters = totalDistanceMeters,
            progress = progress,
            cadenceSpm = reportedCadence,
            stepDelta = stepDelta,
            totalSteps = totalSteps,
            finished = finished
        )
    }

    private fun interpolateAtDistance(dist: Double): Triple<Double, Double, Float> {
        val clamped = dist.coerceIn(0.0, totalDistanceMeters)
        // Binary search segment
        var low = 0
        var high = cumulativeDistances.size - 1
        while (low < high - 1) {
            val mid = (low + high) ushr 1
            if (cumulativeDistances[mid] <= clamped) {
                low = mid
            } else {
                high = mid
            }
        }
        val p1 = points[low]
        val p2 = points[high]
        val segLen = cumulativeDistances[high] - cumulativeDistances[low]
        val frac = if (segLen > 1e-6) ((clamped - cumulativeDistances[low]) / segLen).coerceIn(0.0, 1.0) else 0.0
        val lat = p1.lat + (p2.lat - p1.lat) * frac
        val lng = p1.lng + (p2.lng - p1.lng) * frac
        val bearing = CoordinateConverter.bearingDegrees(p1.lat, p1.lng, p2.lat, p2.lng)
        return Triple(lat, lng, bearing)
    }

    private fun smoothBearing(targetDeg: Float, dt: Double): Float {
        val prev = smoothedBearing
        if (prev == null) {
            smoothedBearing = targetDeg
            return targetDeg
        }
        // Shortest angular delta in (-180, 180]
        var delta = ((targetDeg - prev + 540f) % 360f) - 180f
        if (delta < -180f) delta += 360f
        val alpha = (dt * 3.5).coerceIn(0.15, 0.75).toFloat()
        val next = ((prev + delta * alpha) % 360f + 360f) % 360f
        smoothedBearing = next
        return next
    }

    private fun sampleRange(minVal: Double, maxVal: Double): Double {
        if (maxVal <= minVal) return minVal
        return minVal + random.nextDouble() * (maxVal - minVal)
    }
}
