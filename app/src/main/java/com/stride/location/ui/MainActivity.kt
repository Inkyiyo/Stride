package com.stride.location.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.baidu.location.BDAbstractLocationListener
import com.baidu.location.BDLocation
import com.baidu.location.LocationClient
import com.baidu.location.LocationClientOption
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.BitmapDescriptor
import com.baidu.mapapi.map.BitmapDescriptorFactory
import com.baidu.mapapi.map.MapPoi
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.map.MarkerOptions
import com.baidu.mapapi.map.PolylineOptions
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.model.LatLngBounds
import com.baidu.mapapi.search.core.SearchResult
import com.baidu.mapapi.search.geocode.GeoCodeResult
import com.baidu.mapapi.search.geocode.GeoCoder
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult
import com.baidu.mapapi.search.poi.OnGetPoiSearchResultListener
import com.baidu.mapapi.search.poi.PoiCitySearchOption
import com.baidu.mapapi.search.poi.PoiDetailResult
import com.baidu.mapapi.search.poi.PoiDetailSearchResult
import com.baidu.mapapi.search.poi.PoiIndoorResult
import com.baidu.mapapi.search.poi.PoiResult
import com.baidu.mapapi.search.poi.PoiSearch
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
import com.stride.location.R
import com.stride.location.StrideApplication
import com.stride.location.data.SavedRouteEntity
import com.stride.location.databinding.ActivityMainBinding
import com.stride.location.engine.CoordinateConverter
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.LoopMode
import com.stride.location.engine.RunMode
import com.stride.location.engine.SimulationConfig
import com.stride.location.engine.SimulationMode
import com.stride.location.engine.SimulationSnapshot
import com.stride.location.service.SimulationController
import com.stride.location.util.RootUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var baiduMap: BaiduMap
    private lateinit var joystickManager: JoystickOverlayManager

    private var locationClient: LocationClient? = null
    private var geoCoder: GeoCoder? = null
    private var poiSearch: PoiSearch? = null
    private var routePlanSearch: RoutePlanSearch? = null

    private var currentMode: SimulationMode = SimulationMode.SINGLE_POINT
    private var config: SimulationConfig = SimulationConfig()
    private var selectedSinglePoint: GeoPoint = GeoPoint(39.90923, 116.397428)
    private var selectedAddress: String = "北京市东城区"
    private val routeWaypoints = mutableListOf<GeoPoint>()
    private var currentRouteName: String = "自定义路线"
    private var currentCity: String = "北京"
    private var isSatellite = false
    private var isParamsExpanded = false
    private var isUserSeeking = false
    private var lastErrorShown: String? = null

    private val singlePinDescriptor: BitmapDescriptor by lazy {
        createCircleMarker(Color.parseColor("#1A73E8"), "定")
    }
    private val liveDotDescriptor: BitmapDescriptor by lazy {
        createCircleMarker(Color.parseColor("#FF6D00"), "●")
    }

    private val savedRoutesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val routeId = result.data?.getLongExtra(SavedRoutesActivity.EXTRA_ROUTE_ID, -1L) ?: -1L
            val autoPlay = result.data?.getBooleanExtra(SavedRoutesActivity.EXTRA_AUTO_PLAY, false) ?: false
            if (routeId > 0L) {
                loadSavedRoute(routeId, autoPlay)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        startLocateOnce()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        joystickManager = JoystickOverlayManager(this)
        config = StrideApplication.instance.prefs.loadConfig()

        initBaiduMap()
        initSearchTools()
        initUiBindings()
        observeSimulationState()
        requestRuntimePermissions()
    }

    override fun onResume() {
        super.onResume()
        binding.baiduMapView.onResume()
        // Reload config in case SettingsActivity updated runMode / interval / altitude
        val latest = StrideApplication.instance.prefs.loadConfig()
        config = config.copy(
            runMode = latest.runMode,
            linkCadenceToSpeed = latest.linkCadenceToSpeed,
            updateIntervalMs = latest.updateIntervalMs,
            altitudeMeters = latest.altitudeMeters
        )
        refreshRunModeBadge()
    }

    override fun onPause() {
        super.onPause()
        binding.baiduMapView.onPause()
    }

    override fun onDestroy() {
        locationClient?.stop()
        geoCoder?.destroy()
        poiSearch?.destroy()
        routePlanSearch?.destroy()
        joystickManager.hide()
        binding.baiduMapView.onDestroy()
        super.onDestroy()
    }

    private fun initBaiduMap() {
        baiduMap = binding.baiduMapView.map
        baiduMap.mapType = BaiduMap.MAP_TYPE_NORMAL
        baiduMap.isMyLocationEnabled = false

        val defaultPos = LatLng(selectedSinglePoint.lat, selectedSinglePoint.lng)
        baiduMap.setMapStatus(MapStatusUpdateFactory.newLatLngZoom(defaultPos, 16f))

        baiduMap.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
            override fun onMapClick(latLng: LatLng) {
                handleMapTap(latLng)
            }

            override fun onMapPoiClick(poi: MapPoi) {
                selectedAddress = poi.name ?: selectedAddress
                handleMapTap(poi.position)
            }
        })

        renderMapOverlays()
    }

    private fun initSearchTools() {
        geoCoder = GeoCoder.newInstance().apply {
            setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
                override fun onGetGeoCodeResult(result: GeoCodeResult?) {}
                override fun onGetReverseGeoCodeResult(result: ReverseGeoCodeResult?) {
                    if (result != null && result.error == SearchResult.ERRORNO.NO_ERROR) {
                        selectedAddress = result.address ?: "已选位置"
                        result.addressDetail?.city?.takeIf { it.isNotBlank() }?.let {
                            currentCity = it
                        }
                        if (currentMode == SimulationMode.SINGLE_POINT) {
                            binding.tvPanelTitle.text = selectedAddress
                        }
                    }
                }
            })
        }

        poiSearch = PoiSearch.newInstance().apply {
            setOnGetPoiSearchResultListener(object : OnGetPoiSearchResultListener {
                override fun onGetPoiResult(result: PoiResult?) {
                    if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.allPoi.isNullOrEmpty()) {
                        Toast.makeText(this@MainActivity, "未找到相关地点", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val pois = result.allPoi.take(8)
                    val labels = pois.map { "${it.name}\n${it.address ?: ""}" }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("选择地点")
                        .setItems(labels) { _, which ->
                            val chosen = pois[which]
                            chosen.location?.let { loc ->
                                selectedAddress = chosen.name ?: "搜索地点"
                                baiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(loc, 16.5f))
                                handleMapTap(loc)
                            }
                        }
                        .show()
                }

                override fun onGetPoiDetailResult(p0: PoiDetailResult?) {}
                override fun onGetPoiDetailResult(p0: PoiDetailSearchResult?) {}
                override fun onGetPoiIndoorResult(p0: PoiIndoorResult?) {}
            })
        }

        routePlanSearch = RoutePlanSearch.newInstance().apply {
            setOnGetRoutePlanResultListener(object : OnGetRoutePlanResultListener {
                override fun onGetWalkingRouteResult(result: WalkingRouteResult?) {
                    if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.routeLines.isNullOrEmpty()) {
                        Toast.makeText(this@MainActivity, "步行路线规划失败，请确认起终点在合理范围内", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val line = result.routeLines[0]
                    val planned = mutableListOf<GeoPoint>()
                    line.allStep?.forEach { step ->
                        step.wayPoints?.forEach { ll ->
                            planned.add(GeoPoint(ll.latitude, ll.longitude))
                        }
                    }
                    if (planned.size >= 2) {
                        routeWaypoints.clear()
                        routeWaypoints.addAll(planned)
                        renderMapOverlays()
                        updatePanelHeader()
                        Toast.makeText(this@MainActivity, "已贴合步行道路（${planned.size} 个轨迹点）", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onGetDrivingRouteResult(result: DrivingRouteResult?) {
                    if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.routeLines.isNullOrEmpty()) {
                        Toast.makeText(this@MainActivity, "驾车路线规划失败", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val line = result.routeLines[0]
                    val planned = mutableListOf<GeoPoint>()
                    line.allStep?.forEach { step ->
                        step.wayPoints?.forEach { ll ->
                            planned.add(GeoPoint(ll.latitude, ll.longitude))
                        }
                    }
                    if (planned.size >= 2) {
                        routeWaypoints.clear()
                        routeWaypoints.addAll(planned)
                        renderMapOverlays()
                        updatePanelHeader()
                        Toast.makeText(this@MainActivity, "已贴合驾车道路（${planned.size} 个轨迹点）", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onGetTransitRouteResult(p0: TransitRouteResult?) {}
                override fun onGetMassTransitRouteResult(p0: MassTransitRouteResult?) {}
                override fun onGetIndoorRouteResult(p0: IndoorRouteResult?) {}
                override fun onGetBikingRouteResult(p0: BikingRouteResult?) {}
                override fun onGetIntegralRouteResult(p0: IntegralRouteResult?) {}
            })
        }
    }

    private fun initUiBindings() {
        // Initialize sliders from saved config
        binding.sliderSpeedRange.setValues(
            config.minSpeedMps.toFloat().coerceIn(0.4f, 20.0f),
            config.maxSpeedMps.toFloat().coerceIn(0.4f, 20.0f)
        )
        updateSpeedLabel()

        binding.switchDrift.isChecked = config.driftEnabled
        binding.sliderDrift.value = config.maxDriftMeters.toFloat().coerceIn(0.5f, 15.0f)
        binding.sliderDrift.isEnabled = config.driftEnabled
        updateDriftLabel()

        binding.switchCadence.isChecked = config.cadenceEnabled
        binding.sliderCadenceRange.setValues(
            config.minCadenceSpm.toFloat().coerceIn(80f, 220f),
            config.maxCadenceSpm.toFloat().coerceIn(80f, 220f)
        )
        binding.sliderCadenceRange.isEnabled = config.cadenceEnabled
        updateCadenceLabel()

        when (config.loopMode) {
            LoopMode.ONCE -> binding.chipGroupLoop.check(R.id.chipLoopOnce)
            LoopMode.LOOP -> binding.chipGroupLoop.check(R.id.chipLoopRepeat)
            LoopMode.PING_PONG -> binding.chipGroupLoop.check(R.id.chipLoopPingPong)
        }

        // Search
        binding.btnSearch.setOnClickListener { performSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else {
                false
            }
        }

        // Navigation buttons
        binding.btnSavedRoutes.setOnClickListener {
            savedRoutesLauncher.launch(Intent(this, SavedRoutesActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.tvRunModeBadge.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Mode toggle
        binding.toggleMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            currentMode = if (checkedId == R.id.btnModeRoute) {
                SimulationMode.ROUTE
            } else {
                SimulationMode.SINGLE_POINT
            }
            binding.layoutRouteActions.visibility =
                if (currentMode == SimulationMode.ROUTE) View.VISIBLE else View.GONE
            updatePanelHeader()
            renderMapOverlays()
        }

        // Map right-side buttons
        binding.btnLocateMe.setOnClickListener { startLocateOnce() }
        binding.btnMapType.setOnClickListener {
            isSatellite = !isSatellite
            baiduMap.mapType = if (isSatellite) BaiduMap.MAP_TYPE_SATELLITE else BaiduMap.MAP_TYPE_NORMAL
            binding.btnMapType.text = if (isSatellite) "普通" else "卫星"
        }
        binding.btnJoystick.setOnClickListener { toggleJoystick() }

        // Expand/collapse params panel
        binding.btnExpandCollapse.setOnClickListener {
            isParamsExpanded = !isParamsExpanded
            binding.scrollParams.visibility = if (isParamsExpanded) View.VISIBLE else View.GONE
            binding.btnExpandCollapse.text = if (isParamsExpanded) "收起▴" else "参数▾"
        }

        // Start / Stop Simulation
        binding.btnStartStop.setOnClickListener {
            if (SimulationController.snapshot.value.isRunning) {
                SimulationController.stop(this)
            } else {
                startSimulation()
            }
        }

        // HUD Pause & Seek
        binding.btnHudPause.setOnClickListener {
            SimulationController.togglePause(this)
        }
        binding.seekRouteProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {}
            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                val frac = (seekBar?.progress ?: 0) / 1000f
                SimulationController.seekRoute(this@MainActivity, frac)
            }
        })

        // Route editing controls
        binding.btnUndoPoint.setOnClickListener {
            if (routeWaypoints.isNotEmpty()) {
                routeWaypoints.removeAt(routeWaypoints.lastIndex)
                renderMapOverlays()
                updatePanelHeader()
            }
        }
        binding.btnClearRoute.setOnClickListener {
            routeWaypoints.clear()
            currentRouteName = "自定义路线"
            renderMapOverlays()
            updatePanelHeader()
        }
        binding.btnSnapWalk.setOnClickListener { requestRoadSnap(walking = true) }
        binding.btnSnapDrive.setOnClickListener { requestRoadSnap(walking = false) }
        binding.btnSaveRoute.setOnClickListener { showSaveRouteDialog() }

        // Speed range slider & presets
        binding.sliderSpeedRange.addOnChangeListener { slider, _, _ ->
            val vals = slider.values
            config = config.copy(minSpeedMps = vals[0].toDouble(), maxSpeedMps = vals[1].toDouble())
            updateSpeedLabel()
            persistAndPushConfig()
        }
        binding.chipWalk.setOnClickListener { applySpeedPreset(1.0f, 1.6f) }
        binding.chipJog.setOnClickListener { applySpeedPreset(2.4f, 3.4f) }
        binding.chipRun.setOnClickListener { applySpeedPreset(3.6f, 4.8f) }
        binding.chipBike.setOnClickListener { applySpeedPreset(5.0f, 7.6f) }
        binding.chipDrive.setOnClickListener { applySpeedPreset(11.0f, 16.0f) }

        // Drift controls
        binding.switchDrift.setOnCheckedChangeListener { _, checked ->
            binding.sliderDrift.isEnabled = checked
            config = config.copy(driftEnabled = checked)
            updateDriftLabel()
            persistAndPushConfig()
        }
        binding.sliderDrift.addOnChangeListener { _, value, _ ->
            config = config.copy(maxDriftMeters = value.toDouble())
            updateDriftLabel()
            persistAndPushConfig()
        }

        // Cadence controls (ROOT mode)
        binding.switchCadence.setOnCheckedChangeListener { _, checked ->
            if (checked && config.runMode != RunMode.ROOT) {
                Toast.makeText(
                    this,
                    "模拟步频需在「设置」中开启 ROOT / LSPosed 模式才能向其他应用注入传感器事件",
                    Toast.LENGTH_LONG
                ).show()
            }
            binding.sliderCadenceRange.isEnabled = checked
            config = config.copy(cadenceEnabled = checked)
            updateCadenceLabel()
            persistAndPushConfig()
        }
        binding.sliderCadenceRange.addOnChangeListener { slider, _, _ ->
            val vals = slider.values
            config = config.copy(minCadenceSpm = vals[0].toInt(), maxCadenceSpm = vals[1].toInt())
            updateCadenceLabel()
            persistAndPushConfig()
        }

        // Loop mode chips
        binding.chipGroupLoop.setOnCheckedStateChangeListener { _, checkedIds ->
            val loop = when (checkedIds.firstOrNull()) {
                R.id.chipLoopRepeat -> LoopMode.LOOP
                R.id.chipLoopPingPong -> LoopMode.PING_PONG
                else -> LoopMode.ONCE
            }
            config = config.copy(loopMode = loop)
            persistAndPushConfig()
        }

        refreshRunModeBadge()
        updatePanelHeader()
    }

    private fun observeSimulationState() {
        lifecycleScope.launch {
            SimulationController.snapshot.collectLatest { snap ->
                renderLiveTelemetry(snap)
                renderMapOverlays(snap)
            }
        }
    }

    private fun renderLiveTelemetry(snap: SimulationSnapshot) {
        if (snap.errorMessage != null && snap.errorMessage != lastErrorShown) {
            lastErrorShown = snap.errorMessage
            AlertDialog.Builder(this)
                .setTitle("需要模拟位置权限")
                .setMessage(snap.errorMessage)
                .setPositiveButton("打开开发者选项") { _, _ ->
                    runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                }
                .setNegativeButton("取消", null)
                .show()
        }

        if (snap.isRunning) {
            binding.btnStartStop.text = getString(R.string.stop_mock)
            binding.btnStartStop.setBackgroundColor(ContextCompat.getColor(this, R.color.stride_danger))
            binding.cardLiveHud.visibility = View.VISIBLE
            binding.btnHudPause.text = if (snap.isPaused) getString(R.string.resume_mock) else getString(R.string.pause_mock)

            if (snap.mode == SimulationMode.ROUTE) {
                val pct = (snap.progress * 100).toInt()
                binding.tvHudTitle.text = "${snap.routeName} · $pct% (${formatDist(snap.distanceTraveledMeters)} / ${formatDist(snap.totalDistanceMeters)})"
                binding.seekRouteProgress.visibility = View.VISIBLE
                if (!isUserSeeking) {
                    binding.seekRouteProgress.progress = (snap.progress * 1000).toInt()
                }
            } else {
                binding.tvHudTitle.text = "单点模拟运行中 (${snap.runMode.label})"
                binding.seekRouteProgress.visibility = View.GONE
            }

            val paceStr = formatPace(snap.currentSpeedMps)
            val cadencePart = if (snap.currentCadenceSpm > 0) {
                " · 步频 ${snap.currentCadenceSpm} spm (${snap.totalSimulatedSteps}步)"
            } else ""
            binding.tvHudMetrics.text = String.format(
                Locale.US,
                "速度 %.2f m/s (%s) · 偏移 %+.1fm%s",
                snap.currentSpeedMps,
                paceStr,
                snap.currentDriftMeters,
                cadencePart
            )
        } else {
            lastErrorShown = null
            binding.btnStartStop.text = getString(R.string.start_mock)
            binding.btnStartStop.setBackgroundColor(ContextCompat.getColor(this, R.color.stride_primary))
            binding.cardLiveHud.visibility = View.GONE
        }
    }

    private fun handleMapTap(latLng: LatLng) {
        val pt = GeoPoint(latLng.latitude, latLng.longitude)
        if (currentMode == SimulationMode.SINGLE_POINT) {
            selectedSinglePoint = pt
            geoCoder?.reverseGeoCode(ReverseGeoCodeOption().location(latLng))
            if (SimulationController.snapshot.value.isRunning &&
                SimulationController.snapshot.value.mode == SimulationMode.SINGLE_POINT
            ) {
                SimulationController.updateSinglePoint(this, pt)
            }
        } else {
            routeWaypoints.add(pt)
        }
        updatePanelHeader()
        renderMapOverlays()
    }

    private fun renderMapOverlays(snap: SimulationSnapshot = SimulationController.snapshot.value) {
        baiduMap.clear()

        if (currentMode == SimulationMode.SINGLE_POINT) {
            val pt = LatLng(selectedSinglePoint.lat, selectedSinglePoint.lng)
            baiduMap.addOverlay(
                MarkerOptions()
                    .position(pt)
                    .icon(singlePinDescriptor)
                    .anchor(0.5f, 0.5f)
            )
        } else {
            // Draw planned route polyline
            if (routeWaypoints.size >= 2) {
                val latLngs = routeWaypoints.map { LatLng(it.lat, it.lng) }
                baiduMap.addOverlay(
                    PolylineOptions()
                        .width(10f)
                        .color(ContextCompat.getColor(this, R.color.route_line_primary))
                        .points(latLngs)
                )
            }
            // Draw start / end / sparse waypoint markers
            if (routeWaypoints.isNotEmpty()) {
                val step = (routeWaypoints.size / 12).coerceAtLeast(1)
                routeWaypoints.forEachIndexed { idx, p ->
                    val isEndpoint = idx == 0 || idx == routeWaypoints.lastIndex
                    if (isEndpoint || idx % step == 0) {
                        val label = when (idx) {
                            0 -> "起"
                            routeWaypoints.lastIndex -> "终"
                            else -> "${idx + 1}"
                        }
                        val color = when (idx) {
                            0 -> Color.parseColor("#1E8E3E")
                            routeWaypoints.lastIndex -> Color.parseColor("#D93025")
                            else -> Color.parseColor("#1A73E8")
                        }
                        baiduMap.addOverlay(
                            MarkerOptions()
                                .position(LatLng(p.lat, p.lng))
                                .icon(createCircleMarker(color, label))
                                .anchor(0.5f, 0.5f)
                        )
                    }
                }
            }
        }

        // Draw actual simulated trail (showing real-time random lateral drift)
        val trail = SimulationController.actualTrail.value
        if (trail.size >= 2) {
            val trailPts = trail.map { LatLng(it.lat, it.lng) }
            baiduMap.addOverlay(
                PolylineOptions()
                    .width(7f)
                    .color(ContextCompat.getColor(this, R.color.route_line_actual))
                    .points(trailPts)
            )
        }

        // Draw live simulated position dot
        if (snap.isRunning) {
            baiduMap.addOverlay(
                MarkerOptions()
                    .position(LatLng(snap.currentBdLat, snap.currentBdLng))
                    .icon(liveDotDescriptor)
                    .anchor(0.5f, 0.5f)
                    .zIndex(99)
            )
        }
    }

    private fun startSimulation() {
        persistAndPushConfig()
        if (currentMode == SimulationMode.SINGLE_POINT) {
            SimulationController.startSinglePoint(this, selectedSinglePoint, config)
        } else {
            if (routeWaypoints.size < 2) {
                Toast.makeText(this, "请在地图上至少点击添加 2 个路线途经点", Toast.LENGTH_SHORT).show()
                return
            }
            SimulationController.startRoute(this, currentRouteName, routeWaypoints, config)
        }
    }

    private fun performSearch() {
        val query = binding.etSearch.text?.toString()?.trim().orEmpty()
        if (query.isEmpty()) return

        // Support direct "lat,lng" coordinate input (BD09)
        val parts = query.split(",", "，", " ").filter { it.isNotBlank() }
        if (parts.size == 2) {
            val lat = parts[0].toDoubleOrNull()
            val lng = parts[1].toDoubleOrNull()
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                val ll = LatLng(lat, lng)
                baiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(ll, 16.5f))
                handleMapTap(ll)
                return
            }
        }

        poiSearch?.searchInCity(
            PoiCitySearchOption()
                .city(currentCity)
                .keyword(query)
                .pageCapacity(10)
        )
    }

    private fun requestRoadSnap(walking: Boolean) {
        if (routeWaypoints.size < 2) {
            Toast.makeText(this, "请先在地图上点选起点和终点", Toast.LENGTH_SHORT).show()
            return
        }
        val start = routeWaypoints.first()
        val end = routeWaypoints.last()
        val stNode = PlanNode.withLocation(LatLng(start.lat, start.lng))
        val enNode = PlanNode.withLocation(LatLng(end.lat, end.lng))
        if (walking) {
            routePlanSearch?.walkingSearch(WalkingRoutePlanOption().from(stNode).to(enNode))
        } else {
            routePlanSearch?.drivingSearch(DrivingRoutePlanOption().from(stNode).to(enNode))
        }
    }

    private fun showSaveRouteDialog() {
        if (routeWaypoints.size < 2) {
            Toast.makeText(this, "至少需要 2 个点才能保存路线", Toast.LENGTH_SHORT).show()
            return
        }
        val input = EditText(this).apply {
            hint = "例如：奥森 5 公里晨跑"
            setText(currentRouteName)
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("保存模拟路线")
            .setView(input)
            .setPositiveButton("保存") { _, _ ->
                val name = input.text.toString().trim().ifBlank { "路线_${System.currentTimeMillis() % 10000}" }
                currentRouteName = name
                val dist = computeRouteDistance(routeWaypoints)
                val entity = SavedRouteEntity(
                    name = name,
                    pointsJson = SavedRouteEntity.encodePoints(routeWaypoints),
                    totalDistanceMeters = dist,
                    pointCount = routeWaypoints.size,
                    minSpeedMps = config.minSpeedMps,
                    maxSpeedMps = config.maxSpeedMps,
                    driftEnabled = config.driftEnabled,
                    maxDriftMeters = config.maxDriftMeters,
                    cadenceEnabled = config.cadenceEnabled,
                    minCadenceSpm = config.minCadenceSpm,
                    maxCadenceSpm = config.maxCadenceSpm,
                    loopMode = config.loopMode.name
                )
                lifecycleScope.launch(Dispatchers.IO) {
                    StrideApplication.instance.database.savedRouteDao().insert(entity)
                    withContext(Dispatchers.Main) {
                        updatePanelHeader()
                        Toast.makeText(this@MainActivity, "已保存路线：$name", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun loadSavedRoute(routeId: Long, autoPlay: Boolean) {
        lifecycleScope.launch(Dispatchers.IO) {
            val entity = StrideApplication.instance.database.savedRouteDao().getById(routeId)
            withContext(Dispatchers.Main) {
                if (entity == null) return@withContext
                val pts = entity.decodePoints()
                if (pts.size < 2) return@withContext

                currentMode = SimulationMode.ROUTE
                binding.toggleMode.check(R.id.btnModeRoute)
                binding.layoutRouteActions.visibility = View.VISIBLE

                currentRouteName = entity.name
                routeWaypoints.clear()
                routeWaypoints.addAll(pts)

                config = config.copy(
                    minSpeedMps = entity.minSpeedMps,
                    maxSpeedMps = entity.maxSpeedMps,
                    driftEnabled = entity.driftEnabled,
                    maxDriftMeters = entity.maxDriftMeters,
                    cadenceEnabled = entity.cadenceEnabled,
                    minCadenceSpm = entity.minCadenceSpm,
                    maxCadenceSpm = entity.maxCadenceSpm,
                    loopMode = runCatching { LoopMode.valueOf(entity.loopMode) }.getOrDefault(LoopMode.ONCE)
                )

                binding.sliderSpeedRange.setValues(
                    config.minSpeedMps.toFloat().coerceIn(0.4f, 20f),
                    config.maxSpeedMps.toFloat().coerceIn(0.4f, 20f)
                )
                binding.switchDrift.isChecked = config.driftEnabled
                binding.sliderDrift.value = config.maxDriftMeters.toFloat().coerceIn(0.5f, 15f)
                binding.switchCadence.isChecked = config.cadenceEnabled
                binding.sliderCadenceRange.setValues(
                    config.minCadenceSpm.toFloat().coerceIn(80f, 220f),
                    config.maxCadenceSpm.toFloat().coerceIn(80f, 220f)
                )
                updateSpeedLabel()
                updateDriftLabel()
                updateCadenceLabel()
                updatePanelHeader()
                renderMapOverlays()

                // Fit map camera to loaded route
                val boundsBuilder = LatLngBounds.Builder()
                pts.forEach { boundsBuilder.include(LatLng(it.lat, it.lng)) }
                baiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngBounds(boundsBuilder.build(), 120, 220, 120, 320))

                if (autoPlay) {
                    startSimulation()
                }
            }
        }
    }

    private fun toggleJoystick() {
        if (joystickManager.isShowing) {
            joystickManager.hide()
            return
        }
        if (!joystickManager.canDrawOverlays()) {
            Toast.makeText(this, "请授予 Stride「悬浮窗」权限以使用悬浮摇杆", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        joystickManager.show()
    }

    private fun startLocateOnce() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            locationClient?.stop()
            locationClient = LocationClient(applicationContext).apply {
                locOption = LocationClientOption().apply {
                    setCoorType("bd09ll")
                    setIsNeedAddress(true)
                    setScanSpan(0)
                    setOpenGps(true)
                }
                registerLocationListener(object : BDAbstractLocationListener() {
                    override fun onReceiveLocation(loc: BDLocation?) {
                        if (loc == null || (loc.latitude == 0.0 && loc.longitude == 0.0) || loc.latitude == 4.9E-324) {
                            return
                        }
                        loc.city?.takeIf { it.isNotBlank() }?.let { currentCity = it }
                        val ll = LatLng(loc.latitude, loc.longitude)
                        baiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(ll, 16.5f))
                        if (!SimulationController.snapshot.value.isRunning && currentMode == SimulationMode.SINGLE_POINT) {
                            selectedSinglePoint = GeoPoint(loc.latitude, loc.longitude)
                            selectedAddress = loc.addrStr ?: "当前位置"
                            updatePanelHeader()
                            renderMapOverlays()
                        }
                        stop()
                    }
                })
                start()
            }
        } catch (_: Throwable) {}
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
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            startLocateOnce()
        }
    }

    private fun applySpeedPreset(minSpd: Float, maxSpd: Float) {
        binding.sliderSpeedRange.setValues(minSpd, maxSpd)
        config = config.copy(minSpeedMps = minSpd.toDouble(), maxSpeedMps = maxSpd.toDouble())
        updateSpeedLabel()
        persistAndPushConfig()
    }

    private fun updateSpeedLabel() {
        val fastPace = formatPace(config.maxSpeedMps)
        val slowPace = formatPace(config.minSpeedMps)
        binding.tvSpeedLabel.text = String.format(
            Locale.US,
            "速度浮动范围: %.1f ~ %.1f m/s (%s ~ %s)",
            config.minSpeedMps,
            config.maxSpeedMps,
            fastPace,
            slowPace
        )
    }

    private fun updateDriftLabel() {
        binding.tvDriftLabel.text = if (config.driftEnabled) {
            String.format(Locale.US, "路线随机小幅偏移: ±%.1f 米", config.maxDriftMeters)
        } else {
            "路线随机小幅偏移: 已关闭"
        }
    }

    private fun updateCadenceLabel() {
        val rootTag = if (config.runMode == RunMode.ROOT) "ROOT已启用" else "需ROOT模式"
        binding.tvCadenceLabel.text = if (config.cadenceEnabled) {
            "模拟步频 ($rootTag): ${config.minCadenceSpm} ~ ${config.maxCadenceSpm} 步/分"
        } else {
            "模拟步频 ($rootTag): 已关闭"
        }
    }

    private fun refreshRunModeBadge() {
        val activeHook = RootUtils.isXposedModuleActive()
        binding.tvRunModeBadge.text = when {
            config.runMode == RunMode.ROOT && activeHook -> "ROOT · LSPosed已激活"
            config.runMode == RunMode.ROOT -> "ROOT模式"
            else -> "NOROOT"
        }
        updateCadenceLabel()
    }

    private fun updatePanelHeader() {
        if (currentMode == SimulationMode.SINGLE_POINT) {
            val wgs = CoordinateConverter.bd09ToWgs84(selectedSinglePoint.lat, selectedSinglePoint.lng)
            binding.tvPanelTitle.text = selectedAddress
            binding.tvPanelSubtitle.text = String.format(
                Locale.US,
                "BD09: %.5f, %.5f | WGS84: %.5f, %.5f",
                selectedSinglePoint.lat, selectedSinglePoint.lng, wgs.lat, wgs.lng
            )
        } else {
            val dist = computeRouteDistance(routeWaypoints)
            binding.tvPanelTitle.text = "$currentRouteName (${routeWaypoints.size} 个点)"
            binding.tvPanelSubtitle.text = "总里程 ${formatDist(dist)} · 点击地图继续添加途经点"
        }
    }

    private fun persistAndPushConfig() {
        StrideApplication.instance.prefs.saveConfig(config)
        SimulationController.updateLiveConfig(this, config)
    }

    private fun computeRouteDistance(points: List<GeoPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            total += CoordinateConverter.distanceMeters(
                points[i - 1].lat, points[i - 1].lng,
                points[i].lat, points[i].lng
            )
        }
        return total
    }

    private fun formatDist(meters: Double): String {
        return if (meters >= 1000.0) {
            String.format(Locale.US, "%.2f km", meters / 1000.0)
        } else {
            String.format(Locale.US, "%.0f m", meters)
        }
    }

    private fun formatPace(mps: Double): String {
        if (mps <= 0.1) return "--"
        val secPerKm = (1000.0 / mps).toInt()
        val mins = secPerKm / 60
        val secs = secPerKm % 60
        return String.format(Locale.US, "%d'%02d\"/km", mins, secs)
    }

    private fun createCircleMarker(bgColor: Int, label: String): BitmapDescriptor {
        val density = resources.displayMetrics.density
        val size = (28 * density).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val r = size / 2f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f * density
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }

        canvas.drawCircle(r, r, r - 2f * density, fillPaint)
        canvas.drawCircle(r, r, r - 2f * density, borderPaint)
        val fm = textPaint.fontMetrics
        val baseline = r - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, r, baseline, textPaint)
        return BitmapDescriptorFactory.fromBitmap(bmp)
    }
}
