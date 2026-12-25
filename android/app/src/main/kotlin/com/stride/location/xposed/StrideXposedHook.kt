package com.stride.location.xposed

import android.hardware.Sensor
import android.location.Location
import android.location.LocationManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Stride LSPosed / Xposed Hook Module (ROOT Mode):
 * 1. Marks Stride's RootUtils.isXposedModuleActive() as true for UI diagnostics.
 * 2. Hides mock location flags (Location.isFromMockProvider / Location.isMock) when active.
 * 3. Overrides Location coordinates in target apps with Stride's live WGS84 coordinates.
 * 4. Injects simulated step cadence (TYPE_STEP_COUNTER & TYPE_STEP_DETECTOR) into
 *    SystemSensorManager$SensorEventQueue.dispatchSensorEvent so fitness/running apps
 *    receive realistic step frequency matching Stride's simulation.
 */
class StrideXposedHook : IXposedHookLoadPackage {

    companion object {
        private const val MODULE_PACKAGE = "com.stride.location"
        const val HOOK_PREFS_NAME = "stride_hook_state"

        const val KEY_ACTIVE = "active"
        const val KEY_ROOT_MODE = "root_mode"
        const val KEY_LAT = "wgs_lat"
        const val KEY_LNG = "wgs_lng"
        const val KEY_ALTITUDE = "altitude"
        const val KEY_SPEED = "speed"
        const val KEY_BEARING = "bearing"
        const val KEY_ACCURACY = "accuracy"
        const val KEY_CADENCE_ENABLED = "cadence_enabled"
        const val KEY_TOTAL_STEPS = "total_steps"
        const val KEY_CADENCE_SPM = "cadence_spm"
        const val KEY_UPDATED_AT = "updated_at"
    }

    private val prefs: XSharedPreferences by lazy {
        XSharedPreferences(MODULE_PACKAGE, HOOK_PREFS_NAME).apply {
            makeWorldReadable()
        }
    }

    private var lastInjectedStepCount = -1L

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == MODULE_PACKAGE) {
            hookSelf(lpparam)
            return
        }

        try {
            hookLocation(lpparam)
            hookStepSensors(lpparam)
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook error in ${lpparam.packageName}: ${t.message}")
        }
    }

    private fun hookSelf(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(
                "com.stride.location.util.RootUtils",
                lpparam.classLoader,
                "isXposedModuleActive",
                XC_MethodReplacement.returnConstant(true)
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook hookSelf failed: ${t.message}")
        }
    }

    private fun isMockEnabled(): Boolean {
        prefs.reload()
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return false
        if (!prefs.getBoolean(KEY_ROOT_MODE, false)) return false
        val updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L)
        // Guard against stale data if service was killed unexpectedly (30s window)
        return System.currentTimeMillis() - updatedAt < 30_000L
    }

    private fun hookLocation(lpparam: XC_LoadPackage.LoadPackageParam) {
        // Hide isFromMockProvider() and isMock()
        try {
            XposedHelpers.findAndHookMethod(
                Location::class.java,
                "isFromMockProvider",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (isMockEnabled()) param.result = false
                    }
                }
            )
        } catch (_: Throwable) {}

        try {
            XposedHelpers.findAndHookMethod(
                Location::class.java,
                "isMock",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (isMockEnabled()) param.result = false
                    }
                }
            )
        } catch (_: Throwable) {}

        // Intercept Location getters when ROOT mode is active
        val latGetterHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (isMockEnabled()) {
                    val lat = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LAT, 0L))
                    if (lat != 0.0) param.result = lat
                }
            }
        }
        val lngGetterHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (isMockEnabled()) {
                    val lng = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LNG, 0L))
                    if (lng != 0.0) param.result = lng
                }
            }
        }

        try {
            XposedHelpers.findAndHookMethod(Location::class.java, "getLatitude", latGetterHook)
            XposedHelpers.findAndHookMethod(Location::class.java, "getLongitude", lngGetterHook)
        } catch (_: Throwable) {}

        // Override LocationManager.getLastKnownLocation
        try {
            XposedHelpers.findAndHookMethod(
                LocationManager::class.java,
                "getLastKnownLocation",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!isMockEnabled()) return
                        val loc = (param.result as? Location)
                            ?: Location(param.args[0] as? String ?: LocationManager.GPS_PROVIDER)
                        applyPrefsToLocation(loc)
                        param.result = loc
                    }
                }
            )
        } catch (_: Throwable) {}
    }

    private fun applyPrefsToLocation(loc: Location) {
        val lat = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LAT, 0L))
        val lng = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LNG, 0L))
        if (lat != 0.0 || lng != 0.0) {
            loc.latitude = lat
            loc.longitude = lng
            loc.altitude = prefs.getFloat(KEY_ALTITUDE, 35f).toDouble()
            loc.speed = prefs.getFloat(KEY_SPEED, 0f)
            loc.bearing = prefs.getFloat(KEY_BEARING, 0f)
            loc.accuracy = prefs.getFloat(KEY_ACCURACY, 4.5f)
            loc.time = System.currentTimeMillis()
        }
    }

    /**
     * Hooks SystemSensorManager$SensorEventQueue.dispatchSensorEvent(int handle, float[] values, int accuracy, long timestamp)
     * to inject Stride's simulated step counter & step detector events in ROOT mode.
     */
    private fun hookStepSensors(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val queueClass = XposedHelpers.findClass(
                "android.hardware.SystemSensorManager\$SensorEventQueue",
                lpparam.classLoader
            )
            XposedHelpers.findAndHookMethod(
                queueClass,
                "dispatchSensorEvent",
                Int::class.javaPrimitiveType,
                FloatArray::class.java,
                Int::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!isMockEnabled()) return
                        if (!prefs.getBoolean(KEY_CADENCE_ENABLED, false)) return

                        val handle = param.args[0] as Int
                        val values = param.args[1] as? FloatArray ?: return
                        if (values.isEmpty()) return

                        val sensor = resolveSensor(param.thisObject, handle) ?: return
                        val simulatedSteps = prefs.getLong(KEY_TOTAL_STEPS, 0L)

                        when (sensor.type) {
                            Sensor.TYPE_STEP_COUNTER -> {
                                // Add simulated steps on top of hardware baseline
                                values[0] = values[0] + simulatedSteps.toFloat()
                            }
                            Sensor.TYPE_STEP_DETECTOR -> {
                                if (simulatedSteps > lastInjectedStepCount) {
                                    lastInjectedStepCount = simulatedSteps
                                    values[0] = 1.0f
                                }
                            }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook sensor hook skipped: ${t.message}")
        }
    }

    private fun resolveSensor(queueObj: Any, handle: Int): Sensor? {
        return try {
            val manager = XposedHelpers.getObjectField(queueObj, "mManager") ?: return null
            val handleToSensor = XposedHelpers.getObjectField(manager, "mHandleToSensor") as? Map<*, *>
            handleToSensor?.get(handle) as? Sensor
        } catch (_: Throwable) {
            null
        }
    }
}
