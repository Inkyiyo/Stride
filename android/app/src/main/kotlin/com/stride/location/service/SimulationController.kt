package com.stride.location.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.SimulationConfig
import com.stride.location.engine.SimulationSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared state holder & command dispatcher between UI Activities, Floating Joystick,
 * and [MockLocationService].
 */
object SimulationController {

    private val _snapshot = MutableStateFlow(SimulationSnapshot())
    val snapshot: StateFlow<SimulationSnapshot> = _snapshot.asStateFlow()

    private val _actualTrail = MutableStateFlow<List<GeoPoint>>(emptyList())
    val actualTrail: StateFlow<List<GeoPoint>> = _actualTrail.asStateFlow()

    @Volatile
    var pendingSinglePoint: GeoPoint = GeoPoint(39.90923, 116.397428)

    @Volatile
    var pendingRoutePoints: List<GeoPoint> = emptyList()

    @Volatile
    var pendingRouteName: String = "未命名路线"

    @Volatile
    var pendingConfig: SimulationConfig = SimulationConfig()

    // Joystick vector (-1..1, -1..1), where +y is North and +x is East
    @Volatile
    var joystickX: Float = 0f

    @Volatile
    var joystickY: Float = 0f

    internal fun updateSnapshot(newSnapshot: SimulationSnapshot) {
        _snapshot.value = newSnapshot
    }

    internal fun appendTrailPoint(point: GeoPoint) {
        val current = _actualTrail.value
        // Cap in-memory trail to 4000 points to keep map rendering fast
        _actualTrail.value = if (current.size >= 4000) {
            current.drop(1) + point
        } else {
            current + point
        }
    }

    internal fun clearTrail() {
        _actualTrail.value = emptyList()
    }

    fun startSinglePoint(context: Context, bdPoint: GeoPoint, config: SimulationConfig) {
        pendingSinglePoint = bdPoint
        pendingConfig = config.copy(mode = com.stride.location.engine.SimulationMode.SINGLE_POINT)
        val intent = Intent(context, MockLocationService::class.java).apply {
            action = MockLocationService.ACTION_START_SINGLE
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun startRoute(
        context: Context,
        routeName: String,
        bdPoints: List<GeoPoint>,
        config: SimulationConfig
    ) {
        pendingRouteName = routeName
        pendingRoutePoints = bdPoints.toList()
        pendingConfig = config.copy(mode = com.stride.location.engine.SimulationMode.ROUTE)
        val intent = Intent(context, MockLocationService::class.java).apply {
            action = MockLocationService.ACTION_START_ROUTE
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun updateSinglePoint(context: Context, bdPoint: GeoPoint) {
        pendingSinglePoint = bdPoint
        if (_snapshot.value.isRunning) {
            val intent = Intent(context, MockLocationService::class.java).apply {
                action = MockLocationService.ACTION_UPDATE_POINT
            }
            context.startService(intent)
        }
    }

    fun updateLiveConfig(context: Context, config: SimulationConfig) {
        val currentMode = if (_snapshot.value.isRunning) _snapshot.value.mode else pendingConfig.mode
        pendingConfig = config.copy(mode = currentMode)
        if (_snapshot.value.isRunning) {
            val intent = Intent(context, MockLocationService::class.java).apply {
                action = MockLocationService.ACTION_UPDATE_CONFIG
            }
            context.startService(intent)
        }
    }

    fun togglePause(context: Context) {
        if (!_snapshot.value.isRunning) return
        val intent = Intent(context, MockLocationService::class.java).apply {
            action = MockLocationService.ACTION_TOGGLE_PAUSE
        }
        context.startService(intent)
    }

    fun seekRoute(context: Context, progress: Float) {
        if (!_snapshot.value.isRunning) return
        val intent = Intent(context, MockLocationService::class.java).apply {
            action = MockLocationService.ACTION_SEEK
            putExtra(MockLocationService.EXTRA_PROGRESS, progress)
        }
        context.startService(intent)
    }

    fun stop(context: Context) {
        joystickX = 0f
        joystickY = 0f
        val intent = Intent(context, MockLocationService::class.java).apply {
            action = MockLocationService.ACTION_STOP
        }
        context.startService(intent)
    }
}
