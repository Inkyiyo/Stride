package com.stride.location

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.baidu.location.BDAbstractLocationListener
import com.baidu.location.BDLocation
import com.baidu.location.LocationClient
import com.baidu.location.LocationClientOption
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.core.SearchResult
import com.baidu.mapapi.search.geocode.GeoCodeResult
import com.baidu.mapapi.search.geocode.GeoCoder
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult
import com.baidu.mapapi.search.route.BikingRouteResult
import com.baidu.mapapi.search.route.DrivingRoutePlanOption
import com.baidu.mapapi.search.route.DrivingRouteResult
import com.baidu.mapapi.search.route.IndoorRouteResult
import com.baidu.mapapi.search.route.IntegralRouteResult
import com.baidu.mapapi.search.route.MassTransitRouteResult
import com.baidu.mapapi.search.route.OnGetRoutePlanResultListener
import com.baidu.mapapi.search.route.PlanNode
import com.baidu.mapapi.search.route.RoutePlanSearch
import com.baidu.mapapi.search.route.TransitRouteResult
import com.baidu.mapapi.search.route.WalkingRoutePlanOption
import com.baidu.mapapi.search.route.WalkingRouteResult
import com.baidu.mapapi.search.sug.OnGetSuggestionResultListener
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import com.stride.location.data.SavedPlace
import com.stride.location.data.SavedRoute
import com.stride.location.engine.CoordinateConverter
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.LoopMode
import com.stride.location.engine.RunMode
import com.stride.location.engine.SimulationConfig
import com.stride.location.engine.SimulationMode
import com.stride.location.service.SimulationController
import com.stride.location.ui.JoystickOverlayManager
import com.stride.location.util.GpxUtils
import com.stride.location.util.RootUtils
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import android.content.Context
import android.location.LocationManager
import android.os.PowerManager
import com.stride.location.util.GithubUpdater
import com.stride.location.util.RootModuleDownloader
import com.stride.location.util.StrideLogger
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : FlutterActivity() {

    companion object {
        private const val METHOD_CHANNEL = "com.stride.location/bridge"
        private const val EVENT_CHANNEL = "com.stride.location/events"
        private const val MAP_VIEW_TYPE = "stride_baidu_map"
        private const val REQ_IMPORT_GPX = 2001
        private const val REQ_EXPORT_GPX = 2002
        private const val REQ_PERMISSIONS = 2003
        private const val REQ_EXPORT_LOG = 2004
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var snapshotJob: Job? = null

    private var eventSink: EventChannel.EventSink? = null
    private var mapPlatformView: BaiduMapPlatformView? = null
    private var joystickManager: JoystickOverlayManager? = null

    private var locationClient: LocationClient? = null
    private var suggestionSearch: SuggestionSearch? = null
    private var geoCoder: GeoCoder? = null
    private var routePlanSearch: RoutePlanSearch? = null

    private var pendingSuggestionResult: MethodChannel.Result? = null
    private var pendingReverseGeoResult: MethodChannel.Result? = null
    private var pendingRoutePlanResult: MethodChannel.Result? = null
    private var pendingImportResult: MethodChannel.Result? = null
    private var pendingExportResult: MethodChannel.Result? = null
    private var pendingExportLogResult: MethodChannel.Result? = null
    private var pendingExportRouteId: Long = -1L

    private var currentCity: String = "全国"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        joystickManager = JoystickOverlayManager(this)
        initBaiduServices()
        StrideLogger.info(
            "UI",
            "FlutterEngine configured (version=${getAppVersionName()}, abi=${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"})"
        )

        flutterEngine.platformViewsController.registry.registerViewFactory(
            MAP_VIEW_TYPE,
            BaiduMapPlatformViewFactory(
                onViewCreated = { view ->
                    mapPlatformView = view
                    StrideLogger.info("MAP", "Baidu TextureMapView attached")
                },
                onMapTapped = { lat, lng, poiName ->
                    StrideLogger.info("MAP", "Tap lat=${"%.5f".format(lat)} lng=${"%.5f".format(lng)} poi=${poiName ?: "-"}")
                    emitEvent(
                        mapOf(
                            "type" to "map_tap",
                            "lat" to lat,
                            "lng" to lng,
                            "poiName" to (poiName ?: "")
                        )
                    )
                }
            )
        )

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL)
            .setMethodCallHandler { call, result ->
                handleMethodCall(call, result)
            }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    eventSink = events
                    startObservingSimulation()
                }

                override fun onCancel(arguments: Any?) {
                    eventSink = null
                    snapshotJob?.cancel()
                }
            })
    }

    private fun getAppVersionName(): String {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "2.1.0"
        }.getOrDefault("2.1.0")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSIONS) {
            val granted = grantResults.isNotEmpty() && grantResults.any { it == PackageManager.PERMISSION_GRANTED }
            StrideLogger.info("PERM", "Permission dialog result: granted=$granted")
            if (granted) {
                emitEvent(mapOf("type" to "permissions_granted"))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mapPlatformView?.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapPlatformView?.onPause()
    }

    override fun onDestroy() {
        snapshotJob?.cancel()
        scope.cancel()
        locationClient?.stop()
        suggestionSearch?.destroy()
        geoCoder?.destroy()
        routePlanSearch?.destroy()
        joystickManager?.hide()
        super.onDestroy()
    }

    private fun emitEvent(payload: Map<String, Any?>) {
        mainHandler.post {
            eventSink?.success(payload)
        }
    }

    private fun startObservingSimulation() {
        snapshotJob?.cancel()
        snapshotJob = scope.launch {
            SimulationController.snapshot.collectLatest { snap ->
                mapPlatformView?.renderLiveOverlay(snap)
                emitEvent(
                    mapOf(
                        "type" to "snapshot",
                        "isRunning" to snap.isRunning,
                        "isPaused" to snap.isPaused,
                        "mode" to snap.mode.name,
                        "runMode" to snap.runMode.name,
                        "routeName" to snap.routeName,
                        "bdLat" to snap.currentBdLat,
                        "bdLng" to snap.currentBdLng,
                        "wgsLat" to snap.currentWgsLat,
                        "wgsLng" to snap.currentWgsLng,
                        "bearing" to snap.bearing.toDouble(),
                        "speedMps" to snap.currentSpeedMps,
                        "driftMeters" to snap.currentDriftMeters,
                        "distanceTraveledMeters" to snap.distanceTraveledMeters,
                        "totalDistanceMeters" to snap.totalDistanceMeters,
                        "progress" to snap.progress.toDouble(),
                        "cadenceSpm" to snap.currentCadenceSpm,
                        "totalSteps" to snap.totalSimulatedSteps,
                        "elapsedTimeMs" to snap.elapsedTimeMs,
                        "errorMessage" to (snap.errorMessage ?: "")
                    )
                )
            }
        }
    }

    private fun initBaiduServices() {
        suggestionSearch = SuggestionSearch.newInstance().apply {
            setOnGetSuggestionResultListener(OnGetSuggestionResultListener { res ->
                val callback = pendingSuggestionResult
                pendingSuggestionResult = null
                if (res == null || res.allSuggestions.isNullOrEmpty()) {
                    callback?.success(emptyList<Map<String, Any?>>())
                    return@OnGetSuggestionResultListener
                }
                val list = res.allSuggestions
                    .filter { it.pt != null && !it.key.isNullOrBlank() }
                    .take(10)
                    .map { info ->
                        mapOf(
                            "key" to (info.key ?: ""),
                            "city" to (info.city ?: ""),
                            "district" to (info.district ?: ""),
                            "address" to (info.address ?: ""),
                            "lat" to info.pt.latitude,
                            "lng" to info.pt.longitude
                        )
                    }
                callback?.success(list)
            })
        }

        geoCoder = GeoCoder.newInstance().apply {
            setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
                override fun onGetGeoCodeResult(p0: GeoCodeResult?) {}
                override fun onGetReverseGeoCodeResult(res: ReverseGeoCodeResult?) {
                    val callback = pendingReverseGeoResult
                    pendingReverseGeoResult = null
                    if (res != null && res.error == SearchResult.ERRORNO.NO_ERROR) {
                        res.addressDetail?.city?.takeIf { it.isNotBlank() }?.let { currentCity = it }
                        callback?.success(
                            mapOf(
                                "address" to (res.address ?: "已选位置"),
                                "city" to (res.addressDetail?.city ?: currentCity)
                            )
                        )
                    } else {
                        callback?.success(mapOf("address" to "已选位置", "city" to currentCity))
                    }
                }
            })
        }

        routePlanSearch = RoutePlanSearch.newInstance().apply {
            setOnGetRoutePlanResultListener(object : OnGetRoutePlanResultListener {
                override fun onGetWalkingRouteResult(result: WalkingRouteResult?) {
                    val cb = pendingRoutePlanResult
                    pendingRoutePlanResult = null
                    if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.routeLines.isNullOrEmpty()) {
                        cb?.success(emptyList<Map<String, Double>>())
                        return
                    }
                    val pts = mutableListOf<Map<String, Double>>()
                    result.routeLines[0].allStep?.forEach { step ->
                        step.wayPoints?.forEach { ll ->
                            pts.add(mapOf("lat" to ll.latitude, "lng" to ll.longitude))
                        }
                    }
                    cb?.success(pts)
                }

                override fun onGetDrivingRouteResult(result: DrivingRouteResult?) {
                    val cb = pendingRoutePlanResult
                    pendingRoutePlanResult = null
                    if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.routeLines.isNullOrEmpty()) {
                        cb?.success(emptyList<Map<String, Double>>())
                        return
                    }
                    val pts = mutableListOf<Map<String, Double>>()
                    result.routeLines[0].allStep?.forEach { step ->
                        step.wayPoints?.forEach { ll ->
                            pts.add(mapOf("lat" to ll.latitude, "lng" to ll.longitude))
                        }
                    }
                    cb?.success(pts)
                }

                override fun onGetTransitRouteResult(p0: TransitRouteResult?) {}
                override fun onGetMassTransitRouteResult(p0: MassTransitRouteResult?) {}
                override fun onGetIndoorRouteResult(p0: IndoorRouteResult?) {}
                override fun onGetBikingRouteResult(p0: BikingRouteResult?) {}
                override fun onGetIntegralRouteResult(p0: IntegralRouteResult?) {}
            })
        }
    }

    private fun handleMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "requestPermissions" -> {
                requestRuntimePermissions()
                result.success(true)
            }
            "searchSuggestions" -> {
                val query = call.argument<String>("query")?.trim().orEmpty()
                val city = call.argument<String>("city")?.takeIf { it.isNotBlank() } ?: currentCity
                if (query.isEmpty()) {
                    result.success(emptyList<Map<String, Any?>>())
                    return
                }
                pendingSuggestionResult?.success(emptyList<Map<String, Any?>>())
                pendingSuggestionResult = result
                suggestionSearch?.requestSuggestion(
                    SuggestionSearchOption()
                        .city(city)
                        .keyword(query)
                        .citylimit(false)
                )
            }
            "reverseGeocode" -> {
                val lat = call.argument<Double>("lat") ?: 39.90923
                val lng = call.argument<Double>("lng") ?: 116.397428
                pendingReverseGeoResult = result
                geoCoder?.reverseGeoCode(ReverseGeoCodeOption().location(LatLng(lat, lng)))
            }
            "bd09ToWgs84" -> {
                val lat = call.argument<Double>("lat") ?: 0.0
                val lng = call.argument<Double>("lng") ?: 0.0
                val wgs = CoordinateConverter.bd09ToWgs84(lat, lng)
                result.success(mapOf("lat" to wgs.lat, "lng" to wgs.lng))
            }
            "computeDistance" -> {
                val pts = parsePoints(call.argument<List<Map<String, Any>>>("points"))
                var total = 0.0
                for (i in 1 until pts.size) {
                    total += CoordinateConverter.distanceMeters(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng)
                }
                result.success(total)
            }
            "planRoute" -> {
                val startLat = call.argument<Double>("startLat") ?: 0.0
                val startLng = call.argument<Double>("startLng") ?: 0.0
                val endLat = call.argument<Double>("endLat") ?: 0.0
                val endLng = call.argument<Double>("endLng") ?: 0.0
                val walking = call.argument<Boolean>("walking") ?: true
                pendingRoutePlanResult?.success(emptyList<Map<String, Double>>())
                pendingRoutePlanResult = result
                val st = PlanNode.withLocation(LatLng(startLat, startLng))
                val en = PlanNode.withLocation(LatLng(endLat, endLng))
                if (walking) {
                    routePlanSearch?.walkingSearch(WalkingRoutePlanOption().from(st).to(en))
                } else {
                    routePlanSearch?.drivingSearch(DrivingRoutePlanOption().from(st).to(en))
                }
            }
            "locateMe" -> {
                locateOnce(result)
            }
            "moveCamera" -> {
                val lat = call.argument<Double>("lat") ?: 39.90923
                val lng = call.argument<Double>("lng") ?: 116.397428
                val zoom = (call.argument<Double>("zoom") ?: 16.5).toFloat()
                mapPlatformView?.moveCamera(lat, lng, zoom)
                result.success(true)
            }
            "fitRouteBounds" -> {
                val pts = parsePoints(call.argument<List<Map<String, Any>>>("points"))
                mapPlatformView?.fitRoute(pts)
                result.success(true)
            }
            "setSatellite" -> {
                val enabled = call.argument<Boolean>("enabled") ?: false
                mapPlatformView?.setSatellite(enabled)
                result.success(true)
            }
            "syncMapOverlays" -> {
                val modeStr = call.argument<String>("mode") ?: "SINGLE_POINT"
                val mode = if (modeStr == "ROUTE") SimulationMode.ROUTE else SimulationMode.SINGLE_POINT
                val singleLat = call.argument<Double>("singleLat") ?: 39.90923
                val singleLng = call.argument<Double>("singleLng") ?: 116.397428
                val routePts = parsePoints(call.argument<List<Map<String, Any>>>("routePoints"))
                if (mode == SimulationMode.ROUTE && routePts.isEmpty() && !SimulationController.snapshot.value.isRunning) {
                    SimulationController.clearTrail()
                }
                mapPlatformView?.updateMapData(mode, GeoPoint(singleLat, singleLng), routePts)
                result.success(true)
            }
            "loadConfig" -> {
                val cfg = StrideApplication.instance.prefs.loadConfig()
                result.success(configToMap(cfg))
            }
            "saveConfig" -> {
                val cfg = mapToConfig(call.arguments as? Map<*, *>)
                StrideApplication.instance.prefs.saveConfig(cfg)
                SimulationController.updateLiveConfig(this, cfg)
                result.success(true)
            }
            "startSingleMock" -> {
                val lat = call.argument<Double>("lat") ?: 39.90923
                val lng = call.argument<Double>("lng") ?: 116.397428
                val cfg = mapToConfig(call.argument<Map<*, *>>("config"))
                    .copy(mode = SimulationMode.SINGLE_POINT)
                StrideApplication.instance.prefs.saveConfig(cfg)
                SimulationController.startSinglePoint(this, GeoPoint(lat, lng), cfg)
                result.success(true)
            }
            "updateSinglePoint" -> {
                val lat = call.argument<Double>("lat") ?: 39.90923
                val lng = call.argument<Double>("lng") ?: 116.397428
                SimulationController.updateSinglePoint(this, GeoPoint(lat, lng))
                result.success(true)
            }
            "startRouteMock" -> {
                val name = call.argument<String>("routeName") ?: "自定义路线"
                val pts = parsePoints(call.argument<List<Map<String, Any>>>("points"))
                val cfg = mapToConfig(call.argument<Map<*, *>>("config"))
                    .copy(mode = SimulationMode.ROUTE)
                StrideApplication.instance.prefs.saveConfig(cfg)
                SimulationController.startRoute(this, name, pts, cfg)
                result.success(true)
            }
            "togglePause" -> {
                SimulationController.togglePause(this)
                result.success(true)
            }
            "seekRoute" -> {
                val progress = (call.argument<Double>("progress") ?: 0.0).toFloat()
                SimulationController.seekRoute(this, progress)
                result.success(true)
            }
            "stopMock" -> {
                SimulationController.stop(this)
                result.success(true)
            }
            "toggleJoystick" -> {
                val jm = joystickManager ?: return result.success(false)
                if (jm.isShowing) {
                    jm.hide()
                    result.success(false)
                } else if (!jm.canDrawOverlays()) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                    result.success(false)
                } else {
                    jm.show()
                    result.success(true)
                }
            }
            "listRoutes" -> {
                scope.launch(Dispatchers.IO) {
                    val routes = StrideApplication.instance.routeStore.getAll().map { it.toMap() }
                    withContext(Dispatchers.Main) { result.success(routes) }
                }
            }
            "saveRoute" -> {
                val name = call.argument<String>("name") ?: "未命名路线"
                val pts = parsePoints(call.argument<List<Map<String, Any>>>("points"))
                val cfg = mapToConfig(call.argument<Map<*, *>>("config"))
                var dist = 0.0
                for (i in 1 until pts.size) {
                    dist += CoordinateConverter.distanceMeters(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng)
                }
                val route = SavedRoute(
                    name = name,
                    points = pts,
                    totalDistanceMeters = dist,
                    minSpeedMps = cfg.minSpeedMps,
                    maxSpeedMps = cfg.maxSpeedMps,
                    driftEnabled = cfg.driftEnabled,
                    maxDriftMeters = cfg.maxDriftMeters,
                    cadenceEnabled = cfg.cadenceEnabled,
                    minCadenceSpm = cfg.minCadenceSpm,
                    maxCadenceSpm = cfg.maxCadenceSpm,
                    loopMode = cfg.loopMode.name
                )
                scope.launch(Dispatchers.IO) {
                    val id = StrideApplication.instance.routeStore.insert(route)
                    withContext(Dispatchers.Main) { result.success(id) }
                }
            }
            "deleteRoute" -> {
                val id = (call.argument<Number>("id"))?.toLong() ?: -1L
                scope.launch(Dispatchers.IO) {
                    StrideApplication.instance.routeStore.deleteById(id)
                    withContext(Dispatchers.Main) { result.success(true) }
                }
            }
            "importGpx" -> {
                pendingImportResult = result
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, REQ_IMPORT_GPX)
            }
            "exportGpx" -> {
                val id = (call.argument<Number>("id"))?.toLong() ?: -1L
                val name = call.argument<String>("name") ?: "stride_route"
                pendingExportRouteId = id
                pendingExportResult = result
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/gpx+xml"
                    putExtra(Intent.EXTRA_TITLE, "$name.gpx")
                }
                startActivityForResult(intent, REQ_EXPORT_GPX)
            }
            "checkRootStatus" -> {
                scope.launch(Dispatchers.IO) {
                    val hasSu = RootUtils.hasSuBinary()
                    val rootGranted = if (hasSu) RootUtils.checkRootAccess() else false
                    val xposedActive = RootUtils.isXposedModuleActive()
                    val worldReadable = StrideApplication.instance.prefs.isWorldReadableHookPrefs
                    StrideLogger.info("ROOT", "Check: hasSu=$hasSu root=$rootGranted xposed=$xposedActive worldReadable=$worldReadable")
                    withContext(Dispatchers.Main) {
                        result.success(
                            mapOf(
                                "hasSu" to hasSu,
                                "rootGranted" to rootGranted,
                                "xposedActive" to xposedActive,
                                "worldReadablePrefs" to worldReadable
                            )
                        )
                    }
                }
            }
            "openDeveloperOptions" -> {
                val ok = runCatching {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                    true
                }.getOrDefault(false)
                result.success(ok)
            }
            "getLogs" -> {
                result.success(StrideLogger.getRecentLogs(150))
            }
            "clearLogs" -> {
                StrideLogger.clear()
                result.success(true)
            }
            "exportLogs" -> {
                pendingExportLogResult = result
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TITLE, "stride_log_$stamp.txt")
                }
                startActivityForResult(intent, REQ_EXPORT_LOG)
            }
            "isIgnoringBatteryOptimizations" -> {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                result.success(pm.isIgnoringBatteryOptimizations(packageName))
            }
            "requestIgnoreBatteryOptimizations" -> {
                val ok = runCatching {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                    StrideLogger.info("KEEPALIVE", "Opened battery optimization exemption dialog")
                    true
                }.getOrElse {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        true
                    }.getOrDefault(false)
                }
                result.success(ok)
            }
            "getAppInfo" -> {
                result.success(
                    mapOf(
                        "versionName" to getAppVersionName(),
                        "repoUrl" to GithubUpdater.REPO_URL,
                        "gitlabRepoUrl" to GithubUpdater.GITLAB_REPO_URL,
                        "abi" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")
                    )
                )
            }
            "openUrl" -> {
                val url = call.argument<String>("url") ?: GithubUpdater.REPO_URL
                val ok = runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    true
                }.getOrDefault(false)
                result.success(ok)
            }
            "checkGithubUpdate" -> {
                scope.launch(Dispatchers.IO) {
                    try {
                        val info = GithubUpdater.checkLatestRelease(getAppVersionName())
                        withContext(Dispatchers.Main) { result.success(info.toMap()) }
                    } catch (t: Throwable) {
                        StrideLogger.error("UPDATE", "Check update failed", t)
                        withContext(Dispatchers.Main) {
                            result.error("UPDATE_ERR", t.message ?: "检查更新失败", null)
                        }
                    }
                }
            }
            "downloadAndInstallUpdate" -> {
                val url = call.argument<String>("url").orEmpty()
                if (url.isBlank()) {
                    result.error("UPDATE_ERR", "下载地址为空", null)
                    return
                }
                scope.launch(Dispatchers.IO) {
                    try {
                        GithubUpdater.downloadAndInstall(this@MainActivity, url) { done, total, pct ->
                            emitEvent(
                                mapOf(
                                    "type" to "update_progress",
                                    "downloadedBytes" to done,
                                    "totalBytes" to total,
                                    "percent" to pct
                                )
                            )
                        }
                        withContext(Dispatchers.Main) { result.success(true) }
                    } catch (t: Throwable) {
                        StrideLogger.error("UPDATE", "Download/install failed", t)
                        withContext(Dispatchers.Main) {
                            result.error("UPDATE_ERR", t.message ?: "下载更新失败", null)
                        }
                    }
                }
            }
            "isOnboardingDone" -> {
                result.success(StrideApplication.instance.prefs.isOnboardingDone())
            }
            "setOnboardingDone" -> {
                val done = call.argument<Boolean>("done") ?: true
                StrideApplication.instance.prefs.setOnboardingDone(done)
                result.success(true)
            }
            "getPermissionsStatus" -> {
                val locGranted = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        this, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        this, Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                } else true
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)
                result.success(
                    mapOf(
                        "locationGranted" to locGranted,
                        "notificationGranted" to notifGranted,
                        "batteryWhitelisted" to batteryOk
                    )
                )
            }
            "getLastLocation" -> {
                val saved = StrideApplication.instance.prefs.loadLastLocation()
                if (saved != null) {
                    result.success(mapOf("lat" to saved.first, "lng" to saved.second, "address" to saved.third))
                } else {
                    result.success(null)
                }
            }
            "openAppDetails" -> {
                val ok = runCatching {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                    StrideLogger.info("KEEPALIVE", "Opened system app details for background battery settings")
                    true
                }.getOrDefault(false)
                result.success(ok)
            }
            "listPlaces" -> {
                scope.launch(Dispatchers.IO) {
                    val places = StrideApplication.instance.routeStore.getAllPlaces().map { it.toMap() }
                    withContext(Dispatchers.Main) { result.success(places) }
                }
            }
            "savePlace" -> {
                val name = call.argument<String>("name") ?: "收藏地点"
                val address = call.argument<String>("address") ?: ""
                val lat = call.argument<Double>("lat") ?: 39.90923
                val lng = call.argument<Double>("lng") ?: 116.397428
                val place = SavedPlace(name = name, address = address, bdLat = lat, bdLng = lng)
                scope.launch(Dispatchers.IO) {
                    val id = StrideApplication.instance.routeStore.insertPlace(place)
                    withContext(Dispatchers.Main) { result.success(id) }
                }
            }
            "deletePlace" -> {
                val id = (call.argument<Number>("id"))?.toLong() ?: -1L
                scope.launch(Dispatchers.IO) {
                    StrideApplication.instance.routeStore.deletePlaceById(id)
                    withContext(Dispatchers.Main) { result.success(true) }
                }
            }
            "getRootEnvSummary" -> {
                result.success(RootModuleDownloader.getEnvironmentSummary(this))
            }
            "fetchRootModules" -> {
                scope.launch(Dispatchers.IO) {
                    try {
                        val list = RootModuleDownloader.fetchMatchedModules(this@MainActivity)
                        withContext(Dispatchers.Main) { result.success(list) }
                    } catch (t: Throwable) {
                        StrideLogger.error("MODULE", "Fetch root modules failed", t)
                        withContext(Dispatchers.Main) {
                            result.error("MODULE_ERR", t.message ?: "获取模块信息失败", null)
                        }
                    }
                }
            }
            "downloadRootModule" -> {
                val moduleId = call.argument<String>("id").orEmpty()
                val fileName = call.argument<String>("fileName").orEmpty()
                val url = call.argument<String>("url").orEmpty()
                if (fileName.isBlank() || url.isBlank()) {
                    result.error("MODULE_ERR", "模块下载参数无效", null)
                    return
                }
                scope.launch(Dispatchers.IO) {
                    try {
                        val savedPath = RootModuleDownloader.downloadModuleZip(
                            this@MainActivity,
                            fileName,
                            url
                        ) { done, total, pct ->
                            emitEvent(
                                mapOf(
                                    "type" to "module_download_progress",
                                    "id" to moduleId,
                                    "fileName" to fileName,
                                    "downloadedBytes" to done,
                                    "totalBytes" to total,
                                    "percent" to pct
                                )
                            )
                        }
                        withContext(Dispatchers.Main) { result.success(savedPath) }
                    } catch (t: Throwable) {
                        StrideLogger.error("MODULE", "Download $fileName failed", t)
                        withContext(Dispatchers.Main) {
                            result.error("MODULE_ERR", t.message ?: "下载模块失败", null)
                        }
                    }
                }
            }
            "openRootManager" -> {
                result.success(RootModuleDownloader.openRootManager(this))
            }
            else -> result.notImplemented()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQ_IMPORT_GPX) {
            val cb = pendingImportResult
            pendingImportResult = null
            if (resultCode != Activity.RESULT_OK || uri == null) {
                cb?.success(false)
                return
            }
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val parsed = contentResolver.openInputStream(uri)?.use { GpxUtils.parseGpxToBd09(it) }
                    if (parsed != null && parsed.second.size >= 2) {
                        val (name, pts) = parsed
                        var dist = 0.0
                        for (i in 1 until pts.size) {
                            dist += CoordinateConverter.distanceMeters(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng)
                        }
                        val cfg = StrideApplication.instance.prefs.loadConfig()
                        StrideApplication.instance.routeStore.insert(
                            SavedRoute(
                                name = name,
                                points = pts,
                                totalDistanceMeters = dist,
                                minSpeedMps = cfg.minSpeedMps,
                                maxSpeedMps = cfg.maxSpeedMps,
                                driftEnabled = cfg.driftEnabled,
                                maxDriftMeters = cfg.maxDriftMeters,
                                cadenceEnabled = cfg.cadenceEnabled,
                                minCadenceSpm = cfg.minCadenceSpm,
                                maxCadenceSpm = cfg.maxCadenceSpm,
                                loopMode = cfg.loopMode.name
                            )
                        )
                        true
                    } else false
                }.getOrDefault(false)
                withContext(Dispatchers.Main) { cb?.success(ok) }
            }
        } else if (requestCode == REQ_EXPORT_GPX) {
            val cb = pendingExportResult
            val routeId = pendingExportRouteId
            pendingExportResult = null
            pendingExportRouteId = -1L
            if (resultCode != Activity.RESULT_OK || uri == null || routeId <= 0) {
                cb?.success(false)
                return
            }
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val route = StrideApplication.instance.routeStore.getById(routeId) ?: return@runCatching false
                    val gpx = GpxUtils.exportToGpx(route.name, route.points)
                    contentResolver.openOutputStream(uri)?.use { it.write(gpx.toByteArray(Charsets.UTF_8)) }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) { cb?.success(ok) }
            }
        } else if (requestCode == REQ_EXPORT_LOG) {
            val cb = pendingExportLogResult
            pendingExportLogResult = null
            if (resultCode != Activity.RESULT_OK || uri == null) {
                cb?.success(false)
                return
            }
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val content = StrideLogger.getAllLogs()
                    contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) { cb?.success(ok) }
            }
        }
    }

    private fun locateOnce(result: MethodChannel.Result) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            StrideLogger.warn("LOC", "locateMe skipped: location permission not granted yet")
            requestRuntimePermissions()
            result.success(null)
            return
        }

        StrideLogger.info("LOC", "Starting real location fix (Baidu + System fallback)")
        var replied = false

        fun deliverLocation(bdLat: Double, bdLng: Double, address: String, city: String, source: String) {
            if (replied) return
            replied = true
            if (city.isNotBlank()) currentCity = city
            StrideApplication.instance.prefs.saveLastLocation(bdLat, bdLng, address)
            StrideLogger.info("LOC", "Fix success [$source]: bdLat=${"%.5f".format(bdLat)}, bdLng=${"%.5f".format(bdLng)}, addr=$address")
            mainHandler.post {
                mapPlatformView?.moveCamera(bdLat, bdLng, 16.5f)
                result.success(
                    mapOf(
                        "lat" to bdLat,
                        "lng" to bdLng,
                        "address" to address,
                        "city" to currentCity
                    )
                )
            }
            runCatching { locationClient?.stop() }
        }

        fun fallbackToSystemLocation() {
            if (replied) return
            try {
                val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                )
                var bestLoc: android.location.Location? = null
                for (p in providers) {
                    val l = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
                    if (bestLoc == null || l.time > bestLoc.time) {
                        bestLoc = l
                    }
                }
                if (bestLoc != null && (bestLoc.latitude != 0.0 || bestLoc.longitude != 0.0)) {
                    val bd = CoordinateConverter.wgs84ToBd09(bestLoc.latitude, bestLoc.longitude)
                    deliverLocation(bd.lat, bd.lng, "当前位置 (系统定位)", currentCity, "System:${bestLoc.provider}")
                    return
                }
                StrideLogger.warn("LOC", "System LocationManager also has no lastKnownLocation")
            } catch (t: Throwable) {
                StrideLogger.error("LOC", "System fallback failed", t)
            }
            if (!replied) {
                replied = true
                runCatching { locationClient?.stop() }
                mainHandler.post { result.success(null) }
            }
        }

        // Timeout guard: if Baidu doesn't return a valid fix within 4.5s, fall back to system LocationManager
        mainHandler.postDelayed({
            if (!replied) {
                StrideLogger.warn("LOC", "Baidu LocationClient timed out after 4.5s, trying system fallback")
                fallbackToSystemLocation()
            }
        }, 4500L)

        try {
            locationClient?.stop()
            locationClient = LocationClient(applicationContext).apply {
                locOption = LocationClientOption().apply {
                    setCoorType("bd09ll")
                    setIsNeedAddress(true)
                    setScanSpan(1000)
                    setOpenGnss(true)
                    setLocationMode(LocationClientOption.LocationMode.Hight_Accuracy)
                }
                registerLocationListener(object : BDAbstractLocationListener() {
                    override fun onReceiveLocation(loc: BDLocation?) {
                        if (replied) return
                        if (loc == null) {
                            StrideLogger.warn("LOC", "Baidu callback: null location")
                            return
                        }
                        val validType = loc.locType == BDLocation.TypeGpsLocation ||
                            loc.locType == BDLocation.TypeNetWorkLocation ||
                            loc.locType == BDLocation.TypeOffLineLocation
                        val validCoord = loc.latitude != 0.0 &&
                            loc.longitude != 0.0 &&
                            loc.latitude != 4.9E-324 &&
                            loc.longitude != 4.9E-324 &&
                            !loc.latitude.isNaN() &&
                            !loc.longitude.isNaN()

                        StrideLogger.info(
                            "LOC",
                            "Baidu callback: locType=${loc.locType} (${loc.locTypeDescription ?: ""}) lat=${loc.latitude} lng=${loc.longitude}"
                        )
                        if (validType && validCoord) {
                            deliverLocation(
                                loc.latitude,
                                loc.longitude,
                                loc.addrStr ?: "当前位置",
                                loc.city ?: currentCity,
                                "Baidu:${loc.locType}"
                            )
                        } else if (loc.locType == 162 || loc.locType == 167 || loc.locType == 505 || loc.locType == 62 || loc.locType == 63) {
                            // Immediate fallback on Baidu SDK decrypt/network/GPS failure
                            fallbackToSystemLocation()
                        }
                    }
                })
                start()
            }
        } catch (t: Throwable) {
            StrideLogger.error("LOC", "Baidu LocationClient start failed", t)
            fallbackToSystemLocation()
        }
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQ_PERMISSIONS)
        }
    }

    private fun parsePoints(raw: List<Map<String, Any>>?): List<GeoPoint> {
        if (raw == null) return emptyList()
        return raw.mapNotNull { m ->
            val lat = (m["lat"] as? Number)?.toDouble()
            val lng = (m["lng"] as? Number)?.toDouble()
            if (lat != null && lng != null) GeoPoint(lat, lng) else null
        }
    }

    private fun configToMap(c: SimulationConfig): Map<String, Any> = mapOf(
        "runMode" to c.runMode.name,
        "minSpeedMps" to c.minSpeedMps,
        "maxSpeedMps" to c.maxSpeedMps,
        "driftEnabled" to c.driftEnabled,
        "maxDriftMeters" to c.maxDriftMeters,
        "cadenceEnabled" to c.cadenceEnabled,
        "minCadenceSpm" to c.minCadenceSpm,
        "maxCadenceSpm" to c.maxCadenceSpm,
        "linkCadenceToSpeed" to c.linkCadenceToSpeed,
        "loopMode" to c.loopMode.name,
        "altitudeMeters" to c.altitudeMeters,
        "updateIntervalMs" to c.updateIntervalMs
    )

    private fun mapToConfig(m: Map<*, *>?): SimulationConfig {
        val base = StrideApplication.instance.prefs.loadConfig()
        if (m == null) return base
        return base.copy(
            runMode = runCatching { RunMode.valueOf(m["runMode"]?.toString() ?: base.runMode.name) }
                .getOrDefault(base.runMode),
            minSpeedMps = (m["minSpeedMps"] as? Number)?.toDouble() ?: base.minSpeedMps,
            maxSpeedMps = (m["maxSpeedMps"] as? Number)?.toDouble() ?: base.maxSpeedMps,
            driftEnabled = (m["driftEnabled"] as? Boolean) ?: base.driftEnabled,
            maxDriftMeters = (m["maxDriftMeters"] as? Number)?.toDouble() ?: base.maxDriftMeters,
            cadenceEnabled = (m["cadenceEnabled"] as? Boolean) ?: base.cadenceEnabled,
            minCadenceSpm = (m["minCadenceSpm"] as? Number)?.toInt() ?: base.minCadenceSpm,
            maxCadenceSpm = (m["maxCadenceSpm"] as? Number)?.toInt() ?: base.maxCadenceSpm,
            linkCadenceToSpeed = (m["linkCadenceToSpeed"] as? Boolean) ?: base.linkCadenceToSpeed,
            loopMode = runCatching { LoopMode.valueOf(m["loopMode"]?.toString() ?: base.loopMode.name) }
                .getOrDefault(base.loopMode),
            altitudeMeters = (m["altitudeMeters"] as? Number)?.toDouble() ?: base.altitudeMeters,
            updateIntervalMs = (m["updateIntervalMs"] as? Number)?.toLong() ?: base.updateIntervalMs
        )
    }
}
