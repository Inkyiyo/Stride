package com.stride.location.engine

data class GeoPoint(
    val lat: Double,
    val lng: Double
)

enum class SimulationMode {
    SINGLE_POINT,
    ROUTE
}

enum class LoopMode(val label: String) {
    ONCE("单次"),
    LOOP("循环"),
    PING_PONG("往返")
}

enum class RunMode(val label: String) {
    NOROOT("NOROOT 模拟位置"),
    ROOT("ROOT / LSPosed 模式")
}

data class SimulationConfig(
    val mode: SimulationMode = SimulationMode.SINGLE_POINT,
    val runMode: RunMode = RunMode.NOROOT,
    // Speed fluctuation range in meters/second (e.g., 2.4 - 3.4 m/s ≈ 6'56" - 4'54"/km running)
    val minSpeedMps: Double = 2.4,
    val maxSpeedMps: Double = 3.4,
    val playbackSpeedMultiplier: Double = 1.0,
    // Small random lateral drift around the route
    val driftEnabled: Boolean = true,
    val maxDriftMeters: Double = 3.5,
    // Step cadence simulation (ROOT mode)
    val cadenceEnabled: Boolean = false,
    val minCadenceSpm: Int = 160,
    val maxCadenceSpm: Int = 180,
    val linkCadenceToSpeed: Boolean = true,
    // Route playback options
    val loopMode: LoopMode = LoopMode.PING_PONG,
    // GPS metadata
    val altitudeMeters: Double = 35.0,
    val accuracyMeters: Float = 4.5f,
    val updateIntervalMs: Long = 500L
)

data class SimulationSnapshot(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: SimulationMode = SimulationMode.SINGLE_POINT,
    val runMode: RunMode = RunMode.NOROOT,
    val routeName: String = "",
    // Coordinates in BD09 (for Baidu Map display)
    val currentBdLat: Double = 39.90923,
    val currentBdLng: Double = 116.397428,
    // Coordinates in WGS84 (injected into Android LocationManager)
    val currentWgsLat: Double = 39.9030,
    val currentWgsLng: Double = 116.3845,
    val bearing: Float = 0f,
    val currentSpeedMps: Double = 0.0,
    val currentDriftMeters: Double = 0.0,
    val distanceTraveledMeters: Double = 0.0,
    val totalDistanceMeters: Double = 0.0,
    val progress: Float = 0f,
    val currentCadenceSpm: Int = 0,
    val totalSimulatedSteps: Long = 0L,
    val elapsedTimeMs: Long = 0L,
    val errorMessage: String? = null
)
