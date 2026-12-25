package com.stride.location

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.BitmapDescriptor
import com.baidu.mapapi.map.BitmapDescriptorFactory
import com.baidu.mapapi.map.MapPoi
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.map.Marker
import com.baidu.mapapi.map.MarkerOptions
import com.baidu.mapapi.map.Overlay
import com.baidu.mapapi.map.Polyline
import com.baidu.mapapi.map.PolylineOptions
import com.baidu.mapapi.map.TextureMapView
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.model.LatLngBounds
import com.stride.location.engine.GeoPoint
import com.stride.location.engine.SimulationMode
import com.stride.location.engine.SimulationSnapshot
import com.stride.location.service.SimulationController
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

class BaiduMapPlatformViewFactory(
    private val onViewCreated: (BaiduMapPlatformView) -> Unit,
    private val onMapTapped: (Double, Double, String?) -> Unit
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

    override fun create(context: Context, viewId: Int, args: Any?): PlatformView {
        val view = BaiduMapPlatformView(context, onMapTapped)
        onViewCreated(view)
        return view
    }
}

class BaiduMapPlatformView(
    private val context: Context,
    private val onMapTapped: (Double, Double, String?) -> Unit
) : PlatformView {

    val mapView: TextureMapView = TextureMapView(context)
    val baiduMap: BaiduMap = mapView.map

    private var currentMode: SimulationMode = SimulationMode.SINGLE_POINT
    private var singlePoint: GeoPoint = GeoPoint(39.90923, 116.397428)
    private var routeWaypoints: List<GeoPoint> = emptyList()

    private val markerCache = HashMap<String, BitmapDescriptor>()
    private val staticOverlays = mutableListOf<Overlay>()
    private var liveMarker: Marker? = null
    private var trailPolyline: Polyline? = null
    private var lastTrailSize = 0

    init {
        mapView.showZoomControls(false)
        baiduMap.mapType = BaiduMap.MAP_TYPE_NORMAL
        val saved = StrideApplication.instance.prefs.loadLastLocation()
        if (saved != null) {
            singlePoint = GeoPoint(saved.first, saved.second)
        }
        baiduMap.setMapStatus(
            MapStatusUpdateFactory.newLatLngZoom(LatLng(singlePoint.lat, singlePoint.lng), 16f)
        )
        baiduMap.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
            override fun onMapClick(latLng: LatLng) {
                onMapTapped(latLng.latitude, latLng.longitude, null)
            }

            override fun onMapPoiClick(poi: MapPoi) {
                onMapTapped(poi.position.latitude, poi.position.longitude, poi.name)
            }
        })
        rebuildStaticOverlays()
        renderLiveOverlay(SimulationController.snapshot.value)
        // Crucial for Flutter PlatformView: Activity.onResume() fires before PlatformView.create(),
        // so calling onResume() here renders map tiles immediately on frame 1!
        mapView.onResume()
    }

    override fun getView(): View = mapView

    override fun dispose() {
        markerCache.values.forEach { runCatching { it.recycle() } }
        markerCache.clear()
        runCatching { mapView.onDestroy() }
    }

    fun onResume() = runCatching { mapView.onResume() }

    fun onPause() = runCatching { mapView.onPause() }

    fun moveCamera(lat: Double, lng: Double, zoom: Float = 16.5f) {
        baiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom))
    }

    fun fitRoute(points: List<GeoPoint>) {
        if (points.size < 2) return
        val builder = LatLngBounds.Builder()
        points.forEach { builder.include(LatLng(it.lat, it.lng)) }
        baiduMap.animateMapStatus(
            MapStatusUpdateFactory.newLatLngBounds(builder.build(), 120, 240, 120, 320)
        )
    }

    fun setSatellite(enabled: Boolean) {
        baiduMap.mapType = if (enabled) BaiduMap.MAP_TYPE_SATELLITE else BaiduMap.MAP_TYPE_NORMAL
    }

    fun updateMapData(mode: SimulationMode, single: GeoPoint, waypoints: List<GeoPoint>) {
        currentMode = mode
        singlePoint = single
        routeWaypoints = waypoints
        rebuildStaticOverlays()
        renderLiveOverlay(SimulationController.snapshot.value)
    }

    private fun rebuildStaticOverlays() {
        baiduMap.clear()
        staticOverlays.clear()
        liveMarker = null
        trailPolyline = null
        lastTrailSize = 0

        if (currentMode == SimulationMode.SINGLE_POINT) {
            val ov = baiduMap.addOverlay(
                MarkerOptions()
                    .position(LatLng(singlePoint.lat, singlePoint.lng))
                    .icon(getCachedMarker(Color.parseColor("#2563EB"), "定"))
                    .anchor(0.5f, 0.5f)
            )
            if (ov != null) staticOverlays.add(ov)
        } else {
            if (routeWaypoints.size >= 2) {
                val latLngs = routeWaypoints.map { LatLng(it.lat, it.lng) }
                val line = baiduMap.addOverlay(
                    PolylineOptions()
                        .width(10f)
                        .color(Color.parseColor("#2563EB"))
                        .points(latLngs)
                )
                if (line != null) staticOverlays.add(line)
            }
            if (routeWaypoints.isNotEmpty()) {
                val step = (routeWaypoints.size / 14).coerceAtLeast(1)
                routeWaypoints.forEachIndexed { idx, p ->
                    val isEndpoint = idx == 0 || idx == routeWaypoints.lastIndex
                    if (isEndpoint || idx % step == 0) {
                        val label = when (idx) {
                            0 -> "起"
                            routeWaypoints.lastIndex -> "终"
                            else -> "${idx + 1}"
                        }
                        val color = when (idx) {
                            0 -> Color.parseColor("#16A34A")
                            routeWaypoints.lastIndex -> Color.parseColor("#DC2626")
                            else -> Color.parseColor("#2563EB")
                        }
                        val ov = baiduMap.addOverlay(
                            MarkerOptions()
                                .position(LatLng(p.lat, p.lng))
                                .icon(getCachedMarker(color, label))
                                .anchor(0.5f, 0.5f)
                        )
                        if (ov != null) staticOverlays.add(ov)
                    }
                }
            }
        }
    }

    /**
     * Fast incremental update for live simulated dot & trail without clearing static overlays.
     */
    fun renderLiveOverlay(snap: SimulationSnapshot) {
        val trail = SimulationController.actualTrail.value
        if (trail.size < 2) {
            trailPolyline?.remove()
            trailPolyline = null
            lastTrailSize = 0
        } else if (trail.size != lastTrailSize) {
            lastTrailSize = trail.size
            val pts = trail.map { LatLng(it.lat, it.lng) }
            val existing = trailPolyline
            if (existing != null) {
                existing.points = pts
            } else {
                trailPolyline = baiduMap.addOverlay(
                    PolylineOptions()
                        .width(7f)
                        .color(Color.parseColor("#F97316"))
                        .points(pts)
                ) as? Polyline
            }
        }

        if (snap.isRunning) {
            val pos = LatLng(snap.currentBdLat, snap.currentBdLng)
            val existing = liveMarker
            if (existing != null) {
                existing.position = pos
            } else {
                liveMarker = baiduMap.addOverlay(
                    MarkerOptions()
                        .position(pos)
                        .icon(getCachedMarker(Color.parseColor("#F97316"), "●"))
                        .anchor(0.5f, 0.5f)
                        .zIndex(99)
                ) as? Marker
            }
        } else {
            liveMarker?.remove()
            liveMarker = null
        }
    }

    private fun getCachedMarker(bgColor: Int, label: String): BitmapDescriptor {
        val key = "$bgColor:$label"
        return markerCache.getOrPut(key) {
            val density = context.resources.displayMetrics.density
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
            BitmapDescriptorFactory.fromBitmap(bmp)
        }
    }
}
