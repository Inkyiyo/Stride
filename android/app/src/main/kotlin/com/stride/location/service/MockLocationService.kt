package com.stride.location.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.stride.location.R
import com.stride.location.StrideApplication
import com.stride.location.engine.CoordinateConverter
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.RouteSimulator
import com.stride.location.engine.RunMode
import com.stride.location.engine.SimulationConfig
import com.stride.location.engine.SimulationMode
import com.stride.location.engine.SimulationSnapshot
import com.stride.location.MainActivity
import com.stride.location.util.StrideLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Core foreground service driving:
 * - Single-point mock location (+ floating joystick movement)
 * - Route simulation playback (fluctuating speed + random lateral drift + loop modes)
 * - Step cadence simulation (ROOT / LSPosed sensor injection)
 * - Android LocationManager TestProvider injection (GPS + Network)
 * - Background keep-alive via Foreground Service + Partial WakeLock
 */
class MockLocationService : LifecycleService() {

    companion object {
        const val ACTION_START_SINGLE = "com.stride.location.ACTION_START_SINGLE"
        const val ACTION_START_ROUTE = "com.stride.location.ACTION_START_ROUTE"
        const val ACTION_UPDATE_POINT = "com.stride.location.ACTION_UPDATE_POINT"
        const val ACTION_UPDATE_CONFIG = "com.stride.location.ACTION_UPDATE_CONFIG"
        const val ACTION_TOGGLE_PAUSE = "com.stride.location.ACTION_TOGGLE_PAUSE"
        const val ACTION_SEEK = "com.stride.location.ACTION_SEEK"
        const val ACTION_STOP = "com.stride.location.ACTION_STOP"
        const val EXTRA_PROGRESS = "extra_progress"

        private const val CHANNEL_ID = "stride_mock_channel"
        private const val NOTIFICATION_ID = 1001
    }

    private lateinit var locationManager: LocationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var loopJob: Job? = null
    @Volatile private var simulator: RouteSimulator? = null
    @Volatile private var activeConfig: SimulationConfig = SimulationConfig()
    @Volatile private var currentSingleBdPoint: GeoPoint = GeoPoint(39.90923, 116.397428)
    @Volatile private var isPaused: Boolean = false
    @Volatile private var startedAtMs: Long = 0L
    private var singleModeSteps: Long = 0L
    private var singleFractionalSteps: Double = 0.0
    private var currentBearing: Float = 0f
    @Volatile private var providersAdded: Boolean = false
    private val random = Random.Default

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent == null) {
            if (loopJob?.isActive != true) {
                stopSelf()
            }
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_START_SINGLE -> startSingleMode()
            ACTION_START_ROUTE -> startRouteMode()
            ACTION_UPDATE_POINT -> {
                currentSingleBdPoint = SimulationController.pendingSinglePoint
            }
            ACTION_UPDATE_CONFIG -> {
                val currentMode = if (simulator != null) SimulationMode.ROUTE else activeConfig.mode
                activeConfig = SimulationController.pendingConfig.copy(mode = currentMode)
                simulator?.updateConfig(activeConfig)
                StrideLogger.info(
                    "MOCK",
                    "Updated live config (mode=${activeConfig.mode}, speed=${activeConfig.minSpeedMps}..${activeConfig.maxSpeedMps}, cadence=${activeConfig.cadenceEnabled}, loop=${activeConfig.loopMode})"
                )
            }
            ACTION_TOGGLE_PAUSE -> {
                isPaused = !isPaused
                val snap = SimulationController.snapshot.value
                SimulationController.updateSnapshot(snap.copy(isPaused = isPaused))
                updateNotification(snap.copy(isPaused = isPaused))
            }
            ACTION_SEEK -> {
                val progress = intent.getFloatExtra(EXTRA_PROGRESS, 0f)
                simulator?.seekToProgress(progress)
            }
            ACTION_STOP -> stopSimulation()
        }
        return START_NOT_STICKY
    }

    private fun startSingleMode() {
        activeConfig = SimulationController.pendingConfig.copy(mode = SimulationMode.SINGLE_POINT)
        currentSingleBdPoint = SimulationController.pendingSinglePoint
        simulator = null
        isPaused = false
        startedAtMs = System.currentTimeMillis()
        singleModeSteps = 0L
        singleFractionalSteps = 0.0
        SimulationController.clearTrail()

        promoteToForeground("单点模拟运行中")
        startLoop()
    }

    private fun startRouteMode() {
        val pts = SimulationController.pendingRoutePoints
        if (pts.size < 2) {
            SimulationController.updateSnapshot(
                SimulationController.snapshot.value.copy(
                    isRunning = false,
                    errorMessage = "路线至少需要 2 个点"
                )
            )
            stopSelf()
            return
        }
        activeConfig = SimulationController.pendingConfig.copy(mode = SimulationMode.ROUTE)
        simulator = RouteSimulator(pts, activeConfig)
        isPaused = false
        startedAtMs = System.currentTimeMillis()
        SimulationController.clearTrail()

        promoteToForeground("路线模拟：${SimulationController.pendingRouteName}")
        startLoop()
    }

    private fun startLoop() {
        loopJob?.cancel()
        val providerError = setupTestProvidersIfNeeded()
        if (providerError != null && activeConfig.runMode == RunMode.NOROOT) {
            StrideLogger.error("MOCK", "Provider setup failed: $providerError")
            SimulationController.updateSnapshot(
                SimulationController.snapshot.value.copy(
                    isRunning = false,
                    errorMessage = providerError
                )
            )
            stopSelf()
            return
        }
        acquireWakeLock()
        StrideLogger.info(
            "MOCK",
            "Simulation loop started mode=${activeConfig.mode} runMode=${activeConfig.runMode} speed=${activeConfig.minSpeedMps}..${activeConfig.maxSpeedMps} drift=${activeConfig.driftEnabled}(${activeConfig.maxDriftMeters}m) cadence=${activeConfig.cadenceEnabled}"
        )

        loopJob = lifecycleScope.launch(Dispatchers.Default) {
            var lastTickTime = SystemClock.elapsedRealtime()
            var notifTickCounter = 0

            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val dtSec = ((now - lastTickTime).coerceAtLeast(50L)) / 1000.0
                lastTickTime = now

                val snapshot = if (activeConfig.mode == SimulationMode.ROUTE && simulator != null) {
                    tickRoute(dtSec)
                } else {
                    tickSinglePoint(dtSec)
                }

                // Inject into Android LocationManager (NOROOT or hybrid)
                injectLocation(
                    wgsLat = snapshot.currentWgsLat,
                    wgsLng = snapshot.currentWgsLng,
                    speed = snapshot.currentSpeedMps.toFloat(),
                    bearing = snapshot.bearing
                )

                // Publish live state for LSPosed / ROOT hook module
                StrideApplication.instance.prefs.publishHookState(
                    active = true,
                    rootMode = activeConfig.runMode == RunMode.ROOT,
                    wgsLat = snapshot.currentWgsLat,
                    wgsLng = snapshot.currentWgsLng,
                    altitude = activeConfig.altitudeMeters,
                    speed = snapshot.currentSpeedMps.toFloat(),
                    bearing = snapshot.bearing,
                    accuracy = activeConfig.accuracyMeters,
                    cadenceEnabled = activeConfig.cadenceEnabled && activeConfig.runMode == RunMode.ROOT,
                    totalSteps = snapshot.totalSimulatedSteps,
                    cadenceSpm = snapshot.currentCadenceSpm
                )

                SimulationController.updateSnapshot(snapshot)

                notifTickCounter++
                if (notifTickCounter % 4 == 0) {
                    updateNotification(snapshot)
                }
                if (notifTickCounter == 1 || notifTickCounter % 20 == 0) {
                    StrideLogger.info(
                        "TICK",
                        String.format(
                            Locale.US,
                            "wgs=(%.5f,%.5f) spd=%.2fm/s drift=%+.1fm prog=%d%% cad=%d steps=%d",
                            snapshot.currentWgsLat,
                            snapshot.currentWgsLng,
                            snapshot.currentSpeedMps,
                            snapshot.currentDriftMeters,
                            (snapshot.progress * 100).toInt(),
                            snapshot.currentCadenceSpm,
                            snapshot.totalSimulatedSteps
                        )
                    )
                }

                delay(activeConfig.updateIntervalMs.coerceIn(200L, 2000L))
            }
        }
    }

    private fun tickSinglePoint(dtSec: Double): SimulationSnapshot {
        val jx = SimulationController.joystickX
        val jy = SimulationController.joystickY
        val mag = hypot(jx.toDouble(), jy.toDouble()).coerceAtMost(1.0)

        var speedMps = 0.0
        var cadenceSpm = 0

        if (!isPaused && mag > 0.08) {
            val minSpd = min(activeConfig.minSpeedMps, activeConfig.maxSpeedMps).coerceAtLeast(0.2)
            val maxSpd = max(activeConfig.minSpeedMps, activeConfig.maxSpeedMps).coerceAtLeast(minSpd)
            val baseSpeed = minSpd + (maxSpd - minSpd) * random.nextDouble()
            speedMps = baseSpeed * mag
            // Bearing: +jy is North (0°), +jx is East (90°)
            val angleDeg = ((Math.toDegrees(atan2(jx.toDouble(), jy.toDouble())) + 360.0) % 360.0)
            currentBearing = angleDeg.toFloat()

            val next = CoordinateConverter.offsetMeters(
                currentSingleBdPoint.lat,
                currentSingleBdPoint.lng,
                speedMps * dtSec,
                angleDeg
            )
            currentSingleBdPoint = GeoPoint(next.lat, next.lng)
            SimulationController.appendTrailPoint(currentSingleBdPoint)

            if (activeConfig.cadenceEnabled) {
                val cLo = min(activeConfig.minCadenceSpm, activeConfig.maxCadenceSpm)
                val cHi = max(activeConfig.minCadenceSpm, activeConfig.maxCadenceSpm)
                cadenceSpm = if (cHi > cLo) random.nextInt(cLo, cHi + 1) else cLo
                singleFractionalSteps += (cadenceSpm / 60.0) * dtSec
                val delta = singleFractionalSteps.toInt()
                if (delta > 0) {
                    singleFractionalSteps -= delta
                    singleModeSteps += delta
                }
            }
        }

        // Apply tiny natural GPS micro-drift if enabled even when stationary
        val bdOut = if (activeConfig.driftEnabled && activeConfig.maxDriftMeters > 0.0) {
            val jitterDist = random.nextDouble() * min(activeConfig.maxDriftMeters, 1.5)
            val jitterAngle = random.nextDouble() * 360.0
            val p = CoordinateConverter.offsetMeters(
                currentSingleBdPoint.lat,
                currentSingleBdPoint.lng,
                jitterDist,
                jitterAngle
            )
            GeoPoint(p.lat, p.lng)
        } else {
            currentSingleBdPoint
        }

        val wgs = CoordinateConverter.bd09ToWgs84(bdOut.lat, bdOut.lng)
        return SimulationSnapshot(
            isRunning = true,
            isPaused = isPaused,
            mode = SimulationMode.SINGLE_POINT,
            runMode = activeConfig.runMode,
            routeName = "单点模拟",
            currentBdLat = bdOut.lat,
            currentBdLng = bdOut.lng,
            currentWgsLat = wgs.lat,
            currentWgsLng = wgs.lng,
            bearing = currentBearing,
            currentSpeedMps = speedMps,
            currentDriftMeters = 0.0,
            distanceTraveledMeters = 0.0,
            totalDistanceMeters = 0.0,
            progress = 0f,
            currentCadenceSpm = cadenceSpm,
            totalSimulatedSteps = singleModeSteps,
            elapsedTimeMs = System.currentTimeMillis() - startedAtMs,
            errorMessage = null
        )
    }

    private fun tickRoute(dtSec: Double): SimulationSnapshot {
        val sim = simulator!!
        val prev = SimulationController.snapshot.value
        if (isPaused) {
            return prev.copy(
                isRunning = true,
                isPaused = true,
                currentSpeedMps = 0.0,
                currentCadenceSpm = 0,
                elapsedTimeMs = System.currentTimeMillis() - startedAtMs
            )
        }

        val res = sim.tick(dtSec)
        SimulationController.appendTrailPoint(res.bdPoint)

        return SimulationSnapshot(
            isRunning = true,
            isPaused = res.finished,
            mode = SimulationMode.ROUTE,
            runMode = activeConfig.runMode,
            routeName = SimulationController.pendingRouteName,
            currentBdLat = res.bdPoint.lat,
            currentBdLng = res.bdPoint.lng,
            currentWgsLat = res.wgsPoint.lat,
            currentWgsLng = res.wgsPoint.lng,
            bearing = res.bearing,
            currentSpeedMps = res.speedMps,
            currentDriftMeters = res.lateralDriftMeters,
            distanceTraveledMeters = res.distanceTraveledMeters,
            totalDistanceMeters = res.totalDistanceMeters,
            progress = res.progress,
            currentCadenceSpm = res.cadenceSpm,
            totalSimulatedSteps = res.totalSteps,
            elapsedTimeMs = System.currentTimeMillis() - startedAtMs,
            errorMessage = null
        )
    }

    private fun targetProviders(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.FUSED_PROVIDER
            )
        } else {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        }
    }

    private fun registerSingleProvider(provider: String) {
        try {
            locationManager.removeTestProvider(provider)
        } catch (_: Throwable) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            locationManager.addTestProvider(
                provider,
                false,
                false,
                false,
                false,
                true,
                true,
                true,
                ProviderProperties.POWER_USAGE_LOW,
                ProviderProperties.ACCURACY_FINE
            )
        } else {
            @Suppress("DEPRECATION")
            locationManager.addTestProvider(
                provider,
                false,
                false,
                false,
                false,
                true,
                true,
                true,
                Criteria.POWER_LOW,
                Criteria.ACCURACY_FINE
            )
        }
        locationManager.setTestProviderEnabled(provider, true)
    }

    private fun setupTestProvidersIfNeeded(): String? {
        val activeList = mutableListOf<String>()
        var securityErr: SecurityException? = null
        for (provider in targetProviders()) {
            try {
                registerSingleProvider(provider)
                activeList.add(provider)
            } catch (se: SecurityException) {
                securityErr = se
            } catch (t: Throwable) {
                StrideLogger.warn("MOCK", "Failed to add test provider '$provider': ${t.message}")
            }
        }
        if (activeList.isEmpty()) {
            return if (securityErr != null) {
                "请在系统「开发者选项 -> 选择模拟位置信息应用」中将 Stride 设为模拟位置应用"
            } else {
                "初始化模拟定位失败：未能注册任何 TestProvider"
            }
        }
        providersAdded = true
        StrideLogger.info("MOCK", "Registered test providers: ${activeList.joinToString(", ")}")
        return null
    }

    private fun injectLocation(wgsLat: Double, wgsLng: Double, speed: Float, bearing: Float) {
        if (!providersAdded) return
        val nowMs = System.currentTimeMillis()
        val elapsedNanos = SystemClock.elapsedRealtimeNanos()

        for (provider in targetProviders()) {
            val loc = Location(provider).apply {
                latitude = wgsLat
                longitude = wgsLng
                altitude = activeConfig.altitudeMeters + (random.nextDouble() - 0.5) * 0.6
                this.speed = speed
                this.bearing = bearing
                accuracy = activeConfig.accuracyMeters + random.nextFloat() * 1.2f
                time = nowMs
                elapsedRealtimeNanos = elapsedNanos
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    verticalAccuracyMeters = 3.0f
                    speedAccuracyMetersPerSecond = 0.2f
                    bearingAccuracyDegrees = 5.0f
                }
                extras = Bundle().apply {
                    putInt("satellites", 11)
                }
            }
            try {
                locationManager.setTestProviderLocation(provider, loc)
            } catch (iae: IllegalArgumentException) {
                // System / OEM ROM may reset test providers when switching to background; auto-recover immediately
                StrideLogger.warn("MOCK", "Provider '$provider' dropped by system, re-registering: ${iae.message}")
                runCatching {
                    registerSingleProvider(provider)
                    locationManager.setTestProviderLocation(provider, loc)
                }
            } catch (se: SecurityException) {
                StrideLogger.error("MOCK", "Mock permission revoked for '$provider'", se)
            } catch (_: Throwable) {}
        }
    }

    private fun teardownTestProviders() {
        if (!providersAdded) return
        for (provider in targetProviders()) {
            try {
                locationManager.setTestProviderEnabled(provider, false)
                locationManager.removeTestProvider(provider)
            } catch (_: Throwable) {}
        }
        providersAdded = false
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Stride::MockKeepAliveLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(12 * 60 * 60 * 1000L) // up to 12 hours keep-alive
                StrideLogger.info("KEEPALIVE", "Partial WakeLock acquired")
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                StrideLogger.info("KEEPALIVE", "Partial WakeLock released")
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (SimulationController.snapshot.value.isRunning) {
            StrideLogger.warn("KEEPALIVE", "App task removed from recents while running; keeping foreground service alive")
            updateNotification(SimulationController.snapshot.value)
        }
    }

    private fun stopSimulation() {
        StrideLogger.info("MOCK", "Stopping simulation")
        loopJob?.cancel()
        loopJob = null
        simulator = null
        releaseWakeLock()
        teardownTestProviders()
        StrideApplication.instance.prefs.clearHookState()
        val last = SimulationController.snapshot.value
        SimulationController.updateSnapshot(
            last.copy(
                isRunning = false,
                isPaused = false,
                currentSpeedMps = 0.0,
                currentCadenceSpm = 0
            )
        )
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        loopJob?.cancel()
        releaseWakeLock()
        teardownTestProviders()
        StrideApplication.instance.prefs.clearHookState()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Stride 位置模拟服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持 Stride 后台位置与路线模拟稳定运行"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun promoteToForeground(statusText: String) {
        val notification = buildNotification(statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(snap: SimulationSnapshot) {
        val text = if (snap.mode == SimulationMode.ROUTE) {
            val pct = (snap.progress * 100).toInt()
            val cadenceStr = if (snap.currentCadenceSpm > 0) " · ${snap.currentCadenceSpm}步/分" else ""
            String.format(
                Locale.US,
                "%s (%d%%) · %.1f m/s%s",
                snap.routeName,
                pct,
                snap.currentSpeedMps,
                cadenceStr
            )
        } else {
            String.format(Locale.US, "单点模拟 · %.5f, %.5f", snap.currentBdLat, snap.currentBdLng)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, MockLocationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_navigation)
            .setContentTitle("Stride 正在模拟位置")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "停止", stopPending)
            .build()
    }
}
