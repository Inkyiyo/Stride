package com.stride.location.xposed

import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stride LSPosed / Xposed Hook Module (ROOT Mode, xposedminversion >= 93):
 * 1. Marks Stride's RootUtils.isXposedModuleActive() as true for UI diagnostics.
 * 2. Hides mock location flags (Location.isFromMockProvider / Location.isMock) when active.
 * 3. Overrides Location coordinates in target apps with Stride's live WGS84 coordinates.
 * 4. Actively synthesizes step cadence (TYPE_STEP_COUNTER, TYPE_STEP_DETECTOR) AND realistic
 *    running stride waves on TYPE_ACCELEROMETER even when the phone is completely stationary.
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

    private data class RegisteredSensor(
        val queueObj: Any,
        val handle: Int,
        val sensorType: Int
    )

    private val prefs: XSharedPreferences by lazy {
        XSharedPreferences(MODULE_PACKAGE, HOOK_PREFS_NAME).apply {
            makeWorldReadable()
        }
    }

    private val activeSensors = ConcurrentHashMap<String, RegisteredSensor>()
    private val syntheticDispatch = ThreadLocal.withInitial { false }

    @Volatile
    private var hardwareStepBaseline: Float = 0f

    @Volatile
    private var lastDispatchedStepCount: Long = -1L

    @Volatile
    private var phaseRad: Double = 0.0

    @Volatile
    private var scheduler: ScheduledExecutorService? = null

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == MODULE_PACKAGE) {
            hookSelf(lpparam)
            return
        }

        try {
            hookLocation()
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
        return System.currentTimeMillis() - updatedAt < 30_000L
    }

    private fun hookLocation() {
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

    private fun hookStepSensors(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val baseQueueClass = XposedHelpers.findClass(
                "android.hardware.SystemSensorManager\$BaseEventQueue",
                lpparam.classLoader
            )
            val eventQueueClass = XposedHelpers.findClass(
                "android.hardware.SystemSensorManager\$SensorEventQueue",
                lpparam.classLoader
            )

            // 1. Track sensor registrations so we can actively push events even when device is stationary
            XposedHelpers.findAndHookMethod(
                baseQueueClass,
                "addSensor",
                Sensor::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!eventQueueClass.isInstance(param.thisObject)) return
                        val sensor = param.args[0] as? Sensor ?: return
                        val type = sensor.type
                        if (type != Sensor.TYPE_STEP_COUNTER &&
                            type != Sensor.TYPE_STEP_DETECTOR &&
                            type != Sensor.TYPE_ACCELEROMETER
                        ) {
                            return
                        }
                        val handle = runCatching {
                            XposedHelpers.callMethod(sensor, "getHandle") as Int
                        }.getOrNull() ?: return
                        val key = "${System.identityHashCode(param.thisObject)}:$handle"
                        activeSensors[key] = RegisteredSensor(param.thisObject, handle, type)
                        ensureSynthesisLoopRunning()
                    }
                }
            )

            // Clean up when sensor is removed
            XposedHelpers.findAndHookMethod(
                baseQueueClass,
                "removeSensor",
                Sensor::class.java,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val sensor = param.args[0] as? Sensor ?: return
                        val handle = runCatching {
                            XposedHelpers.callMethod(sensor, "getHandle") as Int
                        }.getOrNull() ?: return
                        activeSensors.remove("${System.identityHashCode(param.thisObject)}:$handle")
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                baseQueueClass,
                "dispose",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val prefix = "${System.identityHashCode(param.thisObject)}:"
                        activeSensors.keys.removeAll { it.startsWith(prefix) }
                    }
                }
            )

            // 2. Intercept real hardware dispatchSensorEvent to capture baseline & apply step offset
            XposedHelpers.findAndHookMethod(
                eventQueueClass,
                "dispatchSensorEvent",
                Int::class.javaPrimitiveType,
                FloatArray::class.java,
                Int::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (syntheticDispatch.get() == true) return
                        if (!isMockEnabled()) return
                        if (!prefs.getBoolean(KEY_CADENCE_ENABLED, false)) return

                        val handle = param.args[0] as Int
                        val values = param.args[1] as? FloatArray ?: return
                        if (values.isEmpty()) return

                        val sensor = resolveSensor(param.thisObject, handle) ?: return
                        val simulatedSteps = prefs.getLong(KEY_TOTAL_STEPS, 0L)

                        when (sensor.type) {
                            Sensor.TYPE_STEP_COUNTER -> {
                                hardwareStepBaseline = values[0]
                                values[0] = hardwareStepBaseline + simulatedSteps.toFloat()
                            }
                            Sensor.TYPE_ACCELEROMETER -> {
                                if (values.size >= 3) {
                                    val cadenceSpm = prefs.getInt(KEY_CADENCE_SPM, 0)
                                    if (cadenceSpm > 0) {
                                        writeSyntheticAccel(values)
                                    }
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

    @Synchronized
    private fun ensureSynthesisLoopRunning() {
        if (scheduler != null) return
        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "StrideSensorSynth").apply { isDaemon = true }
        }
        scheduler = exec
        exec.scheduleAtFixedRate({
            try {
                runSynthesisTick()
            } catch (_: Throwable) {}
        }, 120L, 100L, TimeUnit.MILLISECONDS)
    }

    private fun runSynthesisTick() {
        if (activeSensors.isEmpty()) return
        if (!isMockEnabled()) return
        if (!prefs.getBoolean(KEY_CADENCE_ENABLED, false)) return

        val cadenceSpm = prefs.getInt(KEY_CADENCE_SPM, 0)
        val totalSteps = prefs.getLong(KEY_TOTAL_STEPS, 0L)
        if (cadenceSpm <= 0 && totalSteps <= 0L) return

        // Advance sinusoidal stride phase according to real cadence frequency (steps/sec)
        val freqHz = (cadenceSpm.coerceIn(60, 240)) / 60.0
        phaseRad = (phaseRad + 2.0 * PI * freqHz * 0.1) % (2.0 * PI)

        val stepAdvanced = totalSteps > lastDispatchedStepCount && totalSteps > 0L
        if (stepAdvanced) {
            lastDispatchedStepCount = totalSteps
        }

        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val entries = activeSensors.values.toList()

        for (reg in entries) {
            when (reg.sensorType) {
                Sensor.TYPE_STEP_COUNTER -> {
                    if (stepAdvanced) {
                        val vals = floatArrayOf(hardwareStepBaseline + totalSteps.toFloat())
                        dispatchSynthetic(reg, vals, nowNanos)
                    }
                }
                Sensor.TYPE_STEP_DETECTOR -> {
                    if (stepAdvanced) {
                        val vals = floatArrayOf(1.0f)
                        dispatchSynthetic(reg, vals, nowNanos)
                    }
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    if (cadenceSpm > 0) {
                        val vals = FloatArray(3)
                        writeSyntheticAccel(vals)
                        dispatchSynthetic(reg, vals, nowNanos)
                    }
                }
            }
        }
    }

    private fun writeSyntheticAccel(out: FloatArray) {
        // Realistic running gait vertical bounce + subtle lateral/fore-aft sway around 9.81 m/s^2
        out[0] = (1.35 * sin(phaseRad * 0.5)).toFloat()
        out[1] = (9.81 + 3.4 * sin(phaseRad) + 0.7 * cos(phaseRad * 2.0)).toFloat()
        out[2] = (1.15 * cos(phaseRad)).toFloat()
    }

    private fun dispatchSynthetic(reg: RegisteredSensor, values: FloatArray, timestampNanos: Long) {
        syntheticDispatch.set(true)
        try {
            XposedHelpers.callMethod(
                reg.queueObj,
                "dispatchSensorEvent",
                reg.handle,
                values,
                SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
                timestampNanos
            )
        } catch (_: Throwable) {
            // Queue might have been disposed natively; drop quietly
        } finally {
            syntheticDispatch.set(false)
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
