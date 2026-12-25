package com.stride.location

import com.stride.location.engine.CoordinateConverter
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.LoopMode
import com.stride.location.engine.RouteSimulator
import com.stride.location.engine.SimulationConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class RouteSimulatorTest {

    @Test
    fun coordinateRoundTripSubMeterAccuracy() {
        val bdLat = 39.90923
        val bdLng = 116.397428
        val wgs = CoordinateConverter.bd09ToWgs84(bdLat, bdLng)
        val back = CoordinateConverter.wgs84ToBd09(wgs.lat, wgs.lng)
        val errorMeters = CoordinateConverter.distanceMeters(bdLat, bdLng, back.lat, back.lng)
        assertTrue("Expected sub-meter round-trip error, got $errorMeters m", errorMeters < 1.0)
    }

    @Test
    fun speedFluctuatesWithinConfiguredRangeAndDriftsWithinBounds() {
        val route = listOf(
            GeoPoint(39.9000, 116.3900),
            GeoPoint(39.9100, 116.3900)
        )
        val config = SimulationConfig(
            minSpeedMps = 2.0,
            maxSpeedMps = 4.0,
            driftEnabled = true,
            maxDriftMeters = 4.0,
            cadenceEnabled = true,
            minCadenceSpm = 160,
            maxCadenceSpm = 180,
            loopMode = LoopMode.ONCE
        )
        val sim = RouteSimulator(route, config, Random(42))

        val speeds = mutableListOf<Double>()
        val drifts = mutableListOf<Double>()
        var lastResult = sim.tick(0.5)

        for (i in 0 until 120) {
            lastResult = sim.tick(0.5)
            if (!lastResult.finished) {
                speeds.add(lastResult.speedMps)
                drifts.add(lastResult.lateralDriftMeters)
                assertTrue("Speed ${lastResult.speedMps} out of bounds", lastResult.speedMps in 1.99..4.01)
                assertTrue("Drift ${lastResult.lateralDriftMeters} exceeds max", abs(lastResult.lateralDriftMeters) <= 4.05)
                assertTrue("Cadence ${lastResult.cadenceSpm} out of bounds", lastResult.cadenceSpm in 160..180)
            }
        }

        // Verify speed actually fluctuated
        val speedSpread = (speeds.maxOrNull() ?: 0.0) - (speeds.minOrNull() ?: 0.0)
        assertTrue("Speed should fluctuate, spread=$speedSpread", speedSpread > 0.2)

        // Verify drift actually occurred
        val maxObservedDrift = drifts.maxOfOrNull { abs(it) } ?: 0.0
        assertTrue("Drift should be non-zero, maxObserved=$maxObservedDrift", maxObservedDrift > 0.2)

        // Verify steps accumulated (~60 seconds at ~170 spm ≈ 170 steps)
        assertTrue("Steps should accumulate, got ${lastResult.totalSteps}", lastResult.totalSteps in 120L..220L)
    }

    @Test
    fun loopModeWrapsAroundWithoutFinishing() {
        val shortRoute = listOf(
            GeoPoint(39.9000, 116.3900),
            GeoPoint(39.9005, 116.3900) // ~55m
        )
        val config = SimulationConfig(
            minSpeedMps = 5.0,
            maxSpeedMps = 5.0,
            driftEnabled = false,
            loopMode = LoopMode.LOOP
        )
        val sim = RouteSimulator(shortRoute, config, Random(7))
        var res = sim.tick(1.0)
        repeat(30) {
            res = sim.tick(1.0)
        }
        assertEquals(false, res.finished)
        assertTrue("Total traveled should exceed route length", res.distanceTraveledMeters > res.totalDistanceMeters * 2)
    }
}
