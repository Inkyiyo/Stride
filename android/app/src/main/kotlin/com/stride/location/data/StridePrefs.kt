package com.stride.location.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import com.stride.location.engine.LoopMode
import com.stride.location.engine.RunMode
import com.stride.location.engine.SimulationConfig
import com.stride.location.engine.SimulationMode
import com.stride.location.xposed.StrideXposedHook

/**
 * Manages user settings and LSPosed/Xposed shared state preferences.
 */
class StridePrefs(context: Context) {

    private val appPrefs: SharedPreferences =
        context.getSharedPreferences("stride_settings", Context.MODE_PRIVATE)

    var isWorldReadableHookPrefs: Boolean = false
        private set

    /**
     * World-readable SharedPreferences used by LSPosed's New XSharedPreferences (API 93+).
     * Falls back to MODE_PRIVATE if LSPosed has not activated Stride yet.
     */
    @SuppressLint("WorldReadableFiles")
    private val hookPrefs: SharedPreferences = try {
        @Suppress("DEPRECATION")
        context.getSharedPreferences(StrideXposedHook.HOOK_PREFS_NAME, Context.MODE_WORLD_READABLE)
            .also { isWorldReadableHookPrefs = true }
    } catch (_: SecurityException) {
        isWorldReadableHookPrefs = false
        context.getSharedPreferences(StrideXposedHook.HOOK_PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun loadConfig(): SimulationConfig {
        val runModeName = appPrefs.getString("run_mode", RunMode.NOROOT.name) ?: RunMode.NOROOT.name
        val loopModeName = appPrefs.getString("loop_mode", LoopMode.PING_PONG.name) ?: LoopMode.PING_PONG.name
        return SimulationConfig(
            mode = SimulationMode.SINGLE_POINT,
            runMode = runCatching { RunMode.valueOf(runModeName) }.getOrDefault(RunMode.NOROOT),
            minSpeedMps = appPrefs.getFloat("min_speed_mps", 2.4f).toDouble(),
            maxSpeedMps = appPrefs.getFloat("max_speed_mps", 3.4f).toDouble(),
            playbackSpeedMultiplier = appPrefs.getFloat("playback_multiplier", 1.0f).toDouble(),
            driftEnabled = appPrefs.getBoolean("drift_enabled", true),
            maxDriftMeters = appPrefs.getFloat("max_drift_meters", 3.5f).toDouble(),
            cadenceEnabled = appPrefs.getBoolean("cadence_enabled", false),
            minCadenceSpm = appPrefs.getInt("min_cadence_spm", 160),
            maxCadenceSpm = appPrefs.getInt("max_cadence_spm", 180),
            linkCadenceToSpeed = appPrefs.getBoolean("link_cadence_to_speed", true),
            loopMode = runCatching { LoopMode.valueOf(loopModeName) }.getOrDefault(LoopMode.PING_PONG),
            altitudeMeters = appPrefs.getFloat("altitude_meters", 35f).toDouble(),
            accuracyMeters = appPrefs.getFloat("accuracy_meters", 4.5f),
            updateIntervalMs = appPrefs.getLong("update_interval_ms", 500L)
        )
    }

    fun saveConfig(config: SimulationConfig) {
        appPrefs.edit()
            .putString("run_mode", config.runMode.name)
            .putString("loop_mode", config.loopMode.name)
            .putFloat("min_speed_mps", config.minSpeedMps.toFloat())
            .putFloat("max_speed_mps", config.maxSpeedMps.toFloat())
            .putFloat("playback_multiplier", config.playbackSpeedMultiplier.toFloat())
            .putBoolean("drift_enabled", config.driftEnabled)
            .putFloat("max_drift_meters", config.maxDriftMeters.toFloat())
            .putBoolean("cadence_enabled", config.cadenceEnabled)
            .putInt("min_cadence_spm", config.minCadenceSpm)
            .putInt("max_cadence_spm", config.maxCadenceSpm)
            .putBoolean("link_cadence_to_speed", config.linkCadenceToSpeed)
            .putFloat("altitude_meters", config.altitudeMeters.toFloat())
            .putFloat("accuracy_meters", config.accuracyMeters)
            .putLong("update_interval_ms", config.updateIntervalMs)
            .apply()
    }

    @SuppressLint("ApplySharedPref")
    fun publishHookState(
        active: Boolean,
        rootMode: Boolean,
        wgsLat: Double,
        wgsLng: Double,
        altitude: Double,
        speed: Float,
        bearing: Float,
        accuracy: Float,
        cadenceEnabled: Boolean,
        totalSteps: Long,
        cadenceSpm: Int
    ) {
        hookPrefs.edit()
            .putBoolean(StrideXposedHook.KEY_ACTIVE, active)
            .putBoolean(StrideXposedHook.KEY_ROOT_MODE, rootMode)
            .putLong(StrideXposedHook.KEY_LAT, java.lang.Double.doubleToRawLongBits(wgsLat))
            .putLong(StrideXposedHook.KEY_LNG, java.lang.Double.doubleToRawLongBits(wgsLng))
            .putFloat(StrideXposedHook.KEY_ALTITUDE, altitude.toFloat())
            .putFloat(StrideXposedHook.KEY_SPEED, speed)
            .putFloat(StrideXposedHook.KEY_BEARING, bearing)
            .putFloat(StrideXposedHook.KEY_ACCURACY, accuracy)
            .putBoolean(StrideXposedHook.KEY_CADENCE_ENABLED, cadenceEnabled)
            .putLong(StrideXposedHook.KEY_TOTAL_STEPS, totalSteps)
            .putInt(StrideXposedHook.KEY_CADENCE_SPM, cadenceSpm)
            .putLong(StrideXposedHook.KEY_UPDATED_AT, System.currentTimeMillis())
            .commit()
    }

    @SuppressLint("ApplySharedPref")
    fun clearHookState() {
        hookPrefs.edit()
            .putBoolean(StrideXposedHook.KEY_ACTIVE, false)
            .putBoolean(StrideXposedHook.KEY_CADENCE_ENABLED, false)
            .putLong(StrideXposedHook.KEY_UPDATED_AT, 0L)
            .commit()
    }

    fun isOnboardingDone(): Boolean = appPrefs.getBoolean("onboarding_done", false)

    fun setOnboardingDone(done: Boolean) {
        appPrefs.edit().putBoolean("onboarding_done", done).apply()
    }

    fun saveLastLocation(bdLat: Double, bdLng: Double, address: String) {
        appPrefs.edit()
            .putLong("last_bd_lat", java.lang.Double.doubleToRawLongBits(bdLat))
            .putLong("last_bd_lng", java.lang.Double.doubleToRawLongBits(bdLng))
            .putString("last_bd_addr", address)
            .apply()
    }

    fun loadLastLocation(): Triple<Double, Double, String>? {
        if (!appPrefs.contains("last_bd_lat")) return null
        val lat = java.lang.Double.longBitsToDouble(appPrefs.getLong("last_bd_lat", 0L))
        val lng = java.lang.Double.longBitsToDouble(appPrefs.getLong("last_bd_lng", 0L))
        if (lat == 0.0 && lng == 0.0) return null
        val addr = appPrefs.getString("last_bd_addr", "上次位置") ?: "上次位置"
        return Triple(lat, lng, addr)
    }
}
