package com.stride.location.xposed

import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorEventListener2
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.Parcel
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stride LSPosed / Xposed Hook Module (ROOT Mode, xposedminversion >= 93):
 * 1. Marks Stride's RootUtils.isXposedModuleActive() as true for UI diagnostics.
 * 2. Hides mock location flags (Location.isFromMockProvider / Location.isMock) when active.
 * 3. Overrides Location coordinates in target apps with Stride's live WGS84 coordinates.
 * 4. Actively synthesizes step cadence (TYPE_STEP_COUNTER, TYPE_STEP_DETECTOR) AND realistic
 *    running stride waves on TYPE_ACCELEROMETER even when the phone is completely stationary.
 * 5. Virtualizes TYPE_STEP_COUNTER / TYPE_STEP_DETECTOR hardware sensors & PackageManager
 *    system features on emulators (e.g. MuMu) or devices lacking physical pedometers so apps
 *    like Alipay/WeChat/Keep recognize step sensors and receive live simulated steps.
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

        private const val VIRTUAL_HANDLE_STEP_COUNTER = 90019
        private const val VIRTUAL_HANDLE_STEP_DETECTOR = 90018
    }

    private data class RegisteredSensor(
        val queueObj: Any,
        val handle: Int,
        val sensorType: Int
    )

    private data class VirtualListenerRegistration(
        val listener: SensorEventListener,
        val sensor: Sensor,
        val handler: Handler?
    )

    private val prefs: XSharedPreferences by lazy {
        XSharedPreferences(MODULE_PACKAGE, HOOK_PREFS_NAME).apply {
            makeWorldReadable()
        }
    }

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private val virtualStepCounterSensor: Sensor? by lazy {
        createVirtualSensor(
            type = Sensor.TYPE_STEP_COUNTER,
            stringType = Sensor.STRING_TYPE_STEP_COUNTER,
            name = "Stride Virtual Step Counter",
            handle = VIRTUAL_HANDLE_STEP_COUNTER,
            maxRange = 1.0e7f,
            flags = 2 // REPORTING_MODE_ON_CHANGE (1 << 1)
        )
    }

    private val virtualStepDetectorSensor: Sensor? by lazy {
        createVirtualSensor(
            type = Sensor.TYPE_STEP_DETECTOR,
            stringType = Sensor.STRING_TYPE_STEP_DETECTOR,
            name = "Stride Virtual Step Detector",
            handle = VIRTUAL_HANDLE_STEP_DETECTOR,
            maxRange = 1.0f,
            flags = 6 // REPORTING_MODE_SPECIAL_TRIGGER (3 << 1)
        )
    }

    private val activeSensors = ConcurrentHashMap<String, RegisteredSensor>()
    private val virtualListeners = ConcurrentHashMap<String, VirtualListenerRegistration>()
    private val syntheticDispatch = ThreadLocal.withInitial { false }

    @Volatile
    private var hardwareStepBaseline: Float = 0f

    @Volatile
    private var virtualAccumulatedSteps: Long = 0L

    @Volatile
    private var lastPrefsTotalSteps: Long = -1L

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
        // Keep system_server untouched to avoid interfering with global system services or Stride's own real GPS fix
        if (lpparam.packageName == "android") {
            return
        }

        try {
            hookLocation(lpparam)
            hookVirtualStepFeatures(lpparam)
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

    private fun isVirtualStepSensor(sensor: Sensor?): Boolean {
        if (sensor == null) return false
        val handle = runCatching { XposedHelpers.callMethod(sensor, "getHandle") as Int }.getOrDefault(-1)
        return handle == VIRTUAL_HANDLE_STEP_COUNTER || handle == VIRTUAL_HANDLE_STEP_DETECTOR
    }

    private fun createVirtualSensor(
        type: Int,
        stringType: String,
        name: String,
        handle: Int,
        maxRange: Float,
        flags: Int
    ): Sensor? {
        return try {
            val sensor = try {
                XposedHelpers.newInstance(Sensor::class.java) as Sensor
            } catch (_: Throwable) {
                val unsafeClass = Class.forName("sun.misc.Unsafe")
                val theUnsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
                val alloc = unsafeClass.getMethod("allocateInstance", Class::class.java)
                alloc.invoke(theUnsafe, Sensor::class.java) as Sensor
            }
            runCatching { XposedHelpers.setObjectField(sensor, "mName", name) }
            runCatching { XposedHelpers.setObjectField(sensor, "mVendor", "Google") }
            runCatching { XposedHelpers.setIntField(sensor, "mVersion", 1) }
            runCatching { XposedHelpers.setIntField(sensor, "mHandle", handle) }
            runCatching { XposedHelpers.setIntField(sensor, "mType", type) }
            runCatching { XposedHelpers.setFloatField(sensor, "mMaxRange", maxRange) }
            runCatching { XposedHelpers.setFloatField(sensor, "mResolution", 1.0f) }
            runCatching { XposedHelpers.setFloatField(sensor, "mPower", 0.5f) }
            runCatching { XposedHelpers.setIntField(sensor, "mMinDelay", 0) }
            runCatching { XposedHelpers.setIntField(sensor, "mFifoReservedEventCount", 0) }
            runCatching { XposedHelpers.setIntField(sensor, "mFifoMaxEventCount", 1000) }
            runCatching { XposedHelpers.setObjectField(sensor, "mStringType", stringType) }
            runCatching { XposedHelpers.setObjectField(sensor, "mRequiredPermission", "") }
            runCatching { XposedHelpers.setIntField(sensor, "mMaxDelay", 0) }
            runCatching { XposedHelpers.setIntField(sensor, "mFlags", flags) }
            sensor
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook createVirtualSensor($type) failed: ${t.message}")
            null
        }
    }

    private fun createSensorEvent(sensor: Sensor, values: FloatArray, timestampNanos: Long): SensorEvent? {
        return try {
            val event = try {
                XposedHelpers.newInstance(SensorEvent::class.java, values.size) as SensorEvent
            } catch (_: Throwable) {
                try {
                    XposedHelpers.newInstance(
                        SensorEvent::class.java,
                        sensor,
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
                        timestampNanos,
                        values.copyOf()
                    ) as SensorEvent
                } catch (_: Throwable) {
                    val unsafeClass = Class.forName("sun.misc.Unsafe")
                    val theUnsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
                    val alloc = unsafeClass.getMethod("allocateInstance", Class::class.java)
                    (alloc.invoke(theUnsafe, SensorEvent::class.java) as SensorEvent).also { ev ->
                        XposedHelpers.setObjectField(ev, "values", values.copyOf())
                    }
                }
            }
            event.sensor = sensor
            event.accuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH
            event.timestamp = timestampNanos
            for (i in values.indices) {
                if (i < event.values.size) event.values[i] = values[i]
            }
            event
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook createSensorEvent failed: ${t.message}")
            null
        }
    }

    /**
     * Ensures emulators (e.g. MuMu) and devices without physical pedometers report
     * FEATURE_SENSOR_STEP_COUNTER / FEATURE_SENSOR_STEP_DETECTOR and provide virtual
     * Sensor instances via SensorManager. Real phones with physical sensors keep using hardware.
     */
    private fun hookVirtualStepFeatures(lpparam: XC_LoadPackage.LoadPackageParam) {
        // 1. PackageManager.hasSystemFeature(...)
        try {
            val appPmClass = XposedHelpers.findClass(
                "android.app.ApplicationPackageManager",
                lpparam.classLoader
            )
            val featureHook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.result == true) return
                    val feature = param.args.firstOrNull() as? String ?: return
                    if (feature == PackageManager.FEATURE_SENSOR_STEP_COUNTER ||
                        feature == PackageManager.FEATURE_SENSOR_STEP_DETECTOR
                    ) {
                        param.result = true
                    }
                }
            }
            XposedBridge.hookAllMethods(appPmClass, "hasSystemFeature", featureHook)
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook hasSystemFeature hook skipped: ${t.message}")
        }

        // 2. SensorManager.getDefaultSensor(...) -> return virtual sensor only if hardware returned null
        try {
            XposedBridge.hookAllMethods(
                SensorManager::class.java,
                "getDefaultSensor",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.result != null) return
                        val type = param.args.firstOrNull() as? Int ?: return
                        when (type) {
                            Sensor.TYPE_STEP_COUNTER -> virtualStepCounterSensor?.let { param.result = it }
                            Sensor.TYPE_STEP_DETECTOR -> virtualStepDetectorSensor?.let { param.result = it }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook getDefaultSensor hook skipped: ${t.message}")
        }

        // 3. SensorManager.getSensorList(int type) -> append virtual step sensors if missing
        try {
            XposedHelpers.findAndHookMethod(
                SensorManager::class.java,
                "getSensorList",
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val type = param.args[0] as? Int ?: return
                        if (type != Sensor.TYPE_STEP_COUNTER &&
                            type != Sensor.TYPE_STEP_DETECTOR &&
                            type != Sensor.TYPE_ALL
                        ) {
                            return
                        }
                        @Suppress("UNCHECKED_CAST")
                        val orig = (param.result as? List<Sensor>) ?: emptyList()
                        var list: MutableList<Sensor>? = null

                        if ((type == Sensor.TYPE_STEP_COUNTER || type == Sensor.TYPE_ALL) &&
                            orig.none { it.type == Sensor.TYPE_STEP_COUNTER }
                        ) {
                            virtualStepCounterSensor?.let { vs ->
                                val mutable = list ?: ArrayList(orig).also { list = it }
                                mutable.add(vs)
                            }
                        }
                        if ((type == Sensor.TYPE_STEP_DETECTOR || type == Sensor.TYPE_ALL) &&
                            orig.none { it.type == Sensor.TYPE_STEP_DETECTOR }
                        ) {
                            virtualStepDetectorSensor?.let { vs ->
                                val mutable = list ?: ArrayList(orig).also { list = it }
                                mutable.add(vs)
                            }
                        }
                        if (list != null) {
                            param.result = list
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook getSensorList hook skipped: ${t.message}")
        }

        // 4. Intercept SystemSensorManager.registerListenerImpl / unregisterListenerImpl / flushImpl for virtual sensors
        try {
            val sysSmClass = XposedHelpers.findClass(
                "android.hardware.SystemSensorManager",
                lpparam.classLoader
            )

            XposedBridge.hookAllMethods(
                sysSmClass,
                "registerListenerImpl",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val listener = param.args.getOrNull(0) as? SensorEventListener ?: return
                        val sensor = param.args.getOrNull(1) as? Sensor ?: return
                        if (!isVirtualStepSensor(sensor)) return

                        val handler = param.args.getOrNull(3) as? Handler
                        val key = "${System.identityHashCode(listener)}:${sensor.type}"
                        val reg = VirtualListenerRegistration(listener, sensor, handler)
                        virtualListeners[key] = reg
                        ensureSynthesisLoopRunning()

                        // Immediately return true so native SensorService never rejects our virtual handle
                        param.result = true

                        // Deliver an immediate initial step reading for TYPE_STEP_COUNTER (matches real hardware behavior)
                        if (sensor.type == Sensor.TYPE_STEP_COUNTER) {
                            val currentCount = currentVirtualStepTotal().toFloat()
                            dispatchToVirtualListener(reg, floatArrayOf(currentCount), SystemClock.elapsedRealtimeNanos())
                        }
                    }
                }
            )

            XposedBridge.hookAllMethods(
                sysSmClass,
                "unregisterListenerImpl",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val listener = param.args.getOrNull(0) as? SensorEventListener ?: return
                        val sensor = param.args.getOrNull(1) as? Sensor
                        val idPrefix = "${System.identityHashCode(listener)}:"
                        if (sensor == null) {
                            virtualListeners.keys.removeAll { it.startsWith(idPrefix) }
                        } else if (isVirtualStepSensor(sensor)) {
                            virtualListeners.remove("$idPrefix${sensor.type}")
                            param.result = null
                        }
                    }
                }
            )

            XposedBridge.hookAllMethods(
                sysSmClass,
                "flushImpl",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val listener = param.args.getOrNull(0) as? SensorEventListener ?: return
                        val idPrefix = "${System.identityHashCode(listener)}:"
                        val matching = virtualListeners.entries
                            .filter { it.key.startsWith(idPrefix) }
                            .map { it.value }
                        if (matching.isEmpty()) return

                        val nowNanos = SystemClock.elapsedRealtimeNanos()
                        for (reg in matching) {
                            if (reg.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                                val currentCount = currentVirtualStepTotal().toFloat()
                                dispatchToVirtualListener(reg, floatArrayOf(currentCount), nowNanos)
                            }
                            if (reg.listener is SensorEventListener2) {
                                val targetHandler = reg.handler ?: mainHandler
                                targetHandler.post {
                                    runCatching { reg.listener.onFlushCompleted(reg.sensor) }
                                }
                            }
                        }
                        param.result = true
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook virtual listener hook skipped: ${t.message}")
        }
    }

    private fun currentVirtualStepTotal(): Long {
        if (isMockEnabled() && prefs.getBoolean(KEY_CADENCE_ENABLED, false)) {
            val prefsSteps = prefs.getLong(KEY_TOTAL_STEPS, 0L)
            syncVirtualAccumulator(prefsSteps)
        }
        return virtualAccumulatedSteps
    }

    /**
     * Keeps virtual step counter strictly monotonic across multiple Stride simulation sessions
     * (since real Android TYPE_STEP_COUNTER only increases since device boot).
     */
    @Synchronized
    private fun syncVirtualAccumulator(prefsTotalSteps: Long): Long {
        if (prefsTotalSteps <= 0L) {
            lastPrefsTotalSteps = prefsTotalSteps
            return virtualAccumulatedSteps
        }
        val delta = when {
            lastPrefsTotalSteps < 0L -> prefsTotalSteps
            prefsTotalSteps >= lastPrefsTotalSteps -> prefsTotalSteps - lastPrefsTotalSteps
            else -> prefsTotalSteps // New simulation session restarted from 0
        }
        if (delta > 0L) {
            virtualAccumulatedSteps += delta
        }
        lastPrefsTotalSteps = prefsTotalSteps
        return virtualAccumulatedSteps
    }

    private fun dispatchToVirtualListener(
        reg: VirtualListenerRegistration,
        values: FloatArray,
        timestampNanos: Long
    ) {
        val event = createSensorEvent(reg.sensor, values, timestampNanos) ?: return
        val targetHandler = reg.handler ?: mainHandler
        targetHandler.post {
            runCatching { reg.listener.onSensorChanged(event) }
        }
    }

    private fun hookLocation(lpparam: XC_LoadPackage.LoadPackageParam) {
        // 1. Always hide mock flags when Stride ROOT mode is active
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

        // 2. Stamp each freshly received Location ONCE on Binder unparcel (covers LocationManager,
        //    FusedLocationProvider, AMap/Baidu/Tencent remote SDKs) WITHOUT mutating historical Locations.
        try {
            val creatorClass = Location.CREATOR::class.java
            XposedHelpers.findAndHookMethod(
                creatorClass,
                "createFromParcel",
                Parcel::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!isMockEnabled()) return
                        val loc = param.result as? Location ?: return
                        val now = System.currentTimeMillis()
                        if (loc.time == 0L || abs(now - loc.time) < 30_000L) {
                            applyPrefsToLocation(loc)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook Location.CREATOR hook skipped: ${t.message}")
        }

        // 3. Stamp LocationManager.getLastKnownLocation(...)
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

        // 4. Stamp incoming LocationManager callbacks directly (Android 11-16 transports)
        val stampArgsHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!isMockEnabled()) return
                for (arg in param.args) {
                    when (arg) {
                        is Location -> applyPrefsToLocation(arg)
                        is List<*> -> arg.forEach { item ->
                            if (item is Location) applyPrefsToLocation(item)
                        }
                    }
                }
            }
        }

        for (transportName in listOf(
            "android.location.LocationManager\$LocationListenerTransport",
            "android.location.LocationManager\$ListenerTransport"
        )) {
            runCatching {
                val cls = XposedHelpers.findClass(transportName, lpparam.classLoader)
                XposedBridge.hookAllMethods(cls, "onLocationChanged", stampArgsHook)
                XposedBridge.hookAllMethods(cls, "deliverOnLocationChanged", stampArgsHook)
            }
        }

        runCatching {
            val cls = XposedHelpers.findClass(
                "android.location.LocationManager\$GetCurrentLocationTransport",
                lpparam.classLoader
            )
            XposedBridge.hookAllMethods(cls, "onLocation", stampArgsHook)
            XposedBridge.hookAllMethods(cls, "deliverResult", stampArgsHook)
        }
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
            loc.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            runCatching { XposedHelpers.callMethod(loc, "setIsFromMockProvider", false) }
            runCatching { XposedHelpers.callMethod(loc, "setMock", false) }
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

            // 1. Track real sensor registrations so we can actively push step & heading events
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
                        if (isVirtualStepSensor(sensor)) return
                        val type = sensor.type
                        if (!isTrackedSensorType(type)) return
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

            // 2. Intercept real hardware dispatchSensorEvent to align heading compass & apply step offset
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

                        val handle = param.args[0] as Int
                        val values = param.args[1] as? FloatArray ?: return
                        if (values.isEmpty()) return

                        val sensor = resolveSensor(param.thisObject, handle) ?: return
                        val cadenceEnabled = prefs.getBoolean(KEY_CADENCE_ENABLED, false)
                        val bearingDeg = prefs.getFloat(KEY_BEARING, 0f)

                        @Suppress("DEPRECATION")
                        when (sensor.type) {
                            Sensor.TYPE_STEP_COUNTER -> {
                                if (cadenceEnabled) {
                                    val simulatedSteps = prefs.getLong(KEY_TOTAL_STEPS, 0L)
                                    hardwareStepBaseline = values[0]
                                    values[0] = hardwareStepBaseline + simulatedSteps.toFloat()
                                }
                            }
                            Sensor.TYPE_ACCELEROMETER -> {
                                if (values.size >= 3) {
                                    val cadenceSpm = if (cadenceEnabled) prefs.getInt(KEY_CADENCE_SPM, 0) else 0
                                    if (cadenceSpm > 0) {
                                        writeSyntheticAccel(values)
                                    } else {
                                        // Keep phone gravity steady on +Z so compass fusion never wobbles
                                        values[0] = 0f
                                        values[1] = 0f
                                        values[2] = 9.81f
                                    }
                                }
                            }
                            Sensor.TYPE_MAGNETIC_FIELD -> {
                                writeSyntheticMagnetic(values, bearingDeg)
                            }
                            Sensor.TYPE_ORIENTATION -> {
                                writeSyntheticOrientation(values, bearingDeg)
                            }
                            Sensor.TYPE_ROTATION_VECTOR,
                            Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                                writeSyntheticRotationVector(values, bearingDeg)
                            }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("StrideXposedHook sensor hook skipped: ${t.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun isTrackedSensorType(type: Int): Boolean {
        return type == Sensor.TYPE_STEP_COUNTER ||
            type == Sensor.TYPE_STEP_DETECTOR ||
            type == Sensor.TYPE_ACCELEROMETER ||
            type == Sensor.TYPE_MAGNETIC_FIELD ||
            type == Sensor.TYPE_ORIENTATION ||
            type == Sensor.TYPE_ROTATION_VECTOR ||
            type == Sensor.TYPE_GAME_ROTATION_VECTOR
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

    @Suppress("DEPRECATION")
    private fun runSynthesisTick() {
        if (activeSensors.isEmpty() && virtualListeners.isEmpty()) return
        if (!isMockEnabled()) return

        val cadenceEnabled = prefs.getBoolean(KEY_CADENCE_ENABLED, false)
        val cadenceSpm = if (cadenceEnabled) prefs.getInt(KEY_CADENCE_SPM, 0) else 0
        val totalSteps = if (cadenceEnabled) prefs.getLong(KEY_TOTAL_STEPS, 0L) else 0L
        val bearingDeg = prefs.getFloat(KEY_BEARING, 0f)

        // Advance sinusoidal stride phase according to real cadence frequency (steps/sec)
        if (cadenceSpm > 0) {
            val freqHz = (cadenceSpm.coerceIn(60, 240)) / 60.0
            phaseRad = (phaseRad + 2.0 * PI * freqHz * 0.1) % (2.0 * PI)
        }

        val prevVirtualSteps = virtualAccumulatedSteps
        val virtualTotal = if (cadenceEnabled) syncVirtualAccumulator(totalSteps) else virtualAccumulatedSteps

        if (totalSteps < lastDispatchedStepCount) {
            lastDispatchedStepCount = 0L
        }
        val stepAdvanced = cadenceEnabled && (
            (totalSteps > lastDispatchedStepCount && totalSteps > 0L) ||
                (virtualTotal > prevVirtualSteps)
            )
        if (totalSteps > lastDispatchedStepCount) {
            lastDispatchedStepCount = totalSteps
        }

        val nowNanos = SystemClock.elapsedRealtimeNanos()

        // Dispatch to real hardware event queues (phones & emulator compass/accel sensors)
        for (reg in activeSensors.values.toList()) {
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
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    val vals = FloatArray(3)
                    writeSyntheticMagnetic(vals, bearingDeg)
                    dispatchSynthetic(reg, vals, nowNanos)
                }
                Sensor.TYPE_ORIENTATION -> {
                    val vals = FloatArray(3)
                    writeSyntheticOrientation(vals, bearingDeg)
                    dispatchSynthetic(reg, vals, nowNanos)
                }
                Sensor.TYPE_ROTATION_VECTOR,
                Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                    val vals = FloatArray(5)
                    writeSyntheticRotationVector(vals, bearingDeg)
                    dispatchSynthetic(reg, vals, nowNanos)
                }
            }
        }

        // Dispatch to virtual step sensor listeners (emulators like MuMu & pedometer-less devices)
        if (stepAdvanced && virtualListeners.isNotEmpty()) {
            for (vReg in virtualListeners.values.toList()) {
                when (vReg.sensor.type) {
                    Sensor.TYPE_STEP_COUNTER -> {
                        dispatchToVirtualListener(vReg, floatArrayOf(virtualTotal.toFloat()), nowNanos)
                    }
                    Sensor.TYPE_STEP_DETECTOR -> {
                        dispatchToVirtualListener(vReg, floatArrayOf(1.0f), nowNanos)
                    }
                }
            }
        }
    }

    private fun writeSyntheticAccel(out: FloatArray) {
        // Keep gravity cleanly on +Z with vertical stride oscillation so compass fusion stays rock-steady
        out[0] = (0.15 * sin(phaseRad * 0.5)).toFloat()
        out[1] = (0.15 * cos(phaseRad)).toFloat()
        out[2] = (9.81 + 2.2 * sin(phaseRad) + 0.4 * cos(phaseRad * 2.0)).toFloat()
    }

    private fun writeSyntheticMagnetic(out: FloatArray, bearingDeg: Float) {
        if (out.size < 3) return
        val rad = Math.toRadians(bearingDeg.toDouble())
        // Horizontal geomagnetic field (~35 uT) rotated into device frame facing bearingDeg clockwise from North
        out[0] = (-35.0 * sin(rad)).toFloat()
        out[1] = (35.0 * cos(rad)).toFloat()
        out[2] = -30.0f
    }

    private fun writeSyntheticOrientation(out: FloatArray, bearingDeg: Float) {
        if (out.size < 3) return
        out[0] = ((bearingDeg % 360f) + 360f) % 360f
        out[1] = 0f
        out[2] = 0f
    }

    private fun writeSyntheticRotationVector(out: FloatArray, bearingDeg: Float) {
        if (out.size < 3) return
        // Quaternion for clockwise azimuth bearingDeg around +Z in Android ENU frame
        val half = -Math.toRadians(bearingDeg.toDouble()) / 2.0
        out[0] = 0f
        out[1] = 0f
        out[2] = sin(half).toFloat()
        if (out.size >= 4) out[3] = cos(half).toFloat()
        if (out.size >= 5) out[4] = 0f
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
