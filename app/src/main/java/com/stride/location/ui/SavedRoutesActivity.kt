package com.stride.location.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.stride.location.StrideApplication
import com.stride.location.data.SavedRouteEntity
import com.stride.location.databinding.ActivitySavedRoutesBinding
import com.stride.location.databinding.ItemSavedRouteBinding
import com.stride.location.engine.CoordinateConverter
import com.stride.location.util.GpxUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class SavedRoutesActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROUTE_ID = "extra_route_id"
        const val EXTRA_AUTO_PLAY = "extra_auto_play"
    }

    private lateinit var binding: ActivitySavedRoutesBinding
    private lateinit var adapter: SavedRouteAdapter
    private var pendingExportRoute: SavedRouteEntity? = null

    private val importGpxLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val parsed = contentResolver.openInputStream(uri)?.use { GpxUtils.parseGpxToBd09(it) }
                if (parsed == null || parsed.second.size < 2) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@SavedRoutesActivity, "GPX 文件无效或轨迹点不足", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val (name, pts) = parsed
                var dist = 0.0
                for (i in 1 until pts.size) {
                    dist += CoordinateConverter.distanceMeters(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng)
                }
                val cfg = StrideApplication.instance.prefs.loadConfig()
                val entity = SavedRouteEntity(
                    name = name,
                    pointsJson = SavedRouteEntity.encodePoints(pts),
                    totalDistanceMeters = dist,
                    pointCount = pts.size,
                    minSpeedMps = cfg.minSpeedMps,
                    maxSpeedMps = cfg.maxSpeedMps,
                    driftEnabled = cfg.driftEnabled,
                    maxDriftMeters = cfg.maxDriftMeters,
                    cadenceEnabled = cfg.cadenceEnabled,
                    minCadenceSpm = cfg.minCadenceSpm,
                    maxCadenceSpm = cfg.maxCadenceSpm,
                    loopMode = cfg.loopMode.name
                )
                StrideApplication.instance.database.savedRouteDao().insert(entity)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SavedRoutesActivity, "成功导入路线：$name (${pts.size}点)", Toast.LENGTH_SHORT).show()
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SavedRoutesActivity, "导入失败: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val exportGpxLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        val route = pendingExportRoute
        pendingExportRoute = null
        if (uri == null || route == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val gpx = GpxUtils.exportToGpx(route.name, route.decodePoints())
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(gpx.toByteArray(Charsets.UTF_8))
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SavedRoutesActivity, "已导出 GPX 轨迹", Toast.LENGTH_SHORT).show()
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SavedRoutesActivity, "导出失败: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavedRoutesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = SavedRouteAdapter(
            onPlay = { route ->
                val data = Intent().apply {
                    putExtra(EXTRA_ROUTE_ID, route.id)
                    putExtra(EXTRA_AUTO_PLAY, true)
                }
                setResult(RESULT_OK, data)
                finish()
            },
            onExport = { route ->
                pendingExportRoute = route
                exportGpxLauncher.launch("${route.name}.gpx")
            },
            onDelete = { route ->
                AlertDialog.Builder(this)
                    .setTitle("删除路线")
                    .setMessage("确定要删除「${route.name}」吗？")
                    .setPositiveButton("删除") { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            StrideApplication.instance.database.savedRouteDao().delete(route)
                        }
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        )

        binding.rvRoutes.layoutManager = LinearLayoutManager(this)
        binding.rvRoutes.adapter = adapter

        binding.btnImportGpx.setOnClickListener {
            importGpxLauncher.launch(arrayOf("*/*"))
        }

        lifecycleScope.launch {
            StrideApplication.instance.database.savedRouteDao().observeAll().collectLatest { list ->
                adapter.submitList(list)
                binding.tvRouteCount.text = "共 ${list.size} 条已保存路线"
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                binding.rvRoutes.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
            }
        }
    }

    private class SavedRouteAdapter(
        private val onPlay: (SavedRouteEntity) -> Unit,
        private val onExport: (SavedRouteEntity) -> Unit,
        private val onDelete: (SavedRouteEntity) -> Unit
    ) : RecyclerView.Adapter<SavedRouteAdapter.VH>() {

        private var items: List<SavedRouteEntity> = emptyList()

        fun submitList(list: List<SavedRouteEntity>) {
            items = list
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemSavedRouteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val distStr = if (item.totalDistanceMeters >= 1000) {
                String.format(Locale.US, "%.2f km", item.totalDistanceMeters / 1000.0)
            } else {
                String.format(Locale.US, "%.0f m", item.totalDistanceMeters)
            }
            holder.binding.tvRouteName.text = item.name
            holder.binding.tvRouteMeta.text = String.format(
                Locale.US,
                "%s · %d 个轨迹点 · 速度 %.1f~%.1f m/s",
                distStr,
                item.pointCount,
                item.minSpeedMps,
                item.maxSpeedMps
            )
            val driftText = if (item.driftEnabled) String.format(Locale.US, "随机偏移 ±%.1fm", item.maxDriftMeters) else "无偏移"
            val cadenceText = if (item.cadenceEnabled) "步频 ${item.minCadenceSpm}~${item.maxCadenceSpm} spm" else "步频关闭"
            holder.binding.tvRouteExtras.text = "$driftText · $cadenceText"

            holder.binding.btnPlayRoute.setOnClickListener { onPlay(item) }
            holder.binding.btnExportGpx.setOnClickListener { onExport(item) }
            holder.binding.btnDeleteRoute.setOnClickListener { onDelete(item) }
        }

        class VH(val binding: ItemSavedRouteBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
