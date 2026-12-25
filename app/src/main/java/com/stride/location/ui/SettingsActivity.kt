package com.stride.location.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.stride.location.R
import com.stride.location.StrideApplication
import com.stride.location.databinding.ActivitySettingsBinding
import com.stride.location.engine.RunMode
import com.stride.location.engine.SimulationConfig
import com.stride.location.service.SimulationController
import com.stride.location.util.RootUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var config: SimulationConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        config = StrideApplication.instance.prefs.loadConfig()

        when (config.runMode) {
            RunMode.ROOT -> binding.rgRunMode.check(R.id.rbRoot)
            RunMode.NOROOT -> binding.rgRunMode.check(R.id.rbNoroot)
        }

        binding.switchLinkCadence.isChecked = config.linkCadenceToSpeed
        binding.sliderInterval.value = config.updateIntervalMs.toFloat().coerceIn(200f, 2000f)
        binding.tvIntervalLabel.text = "位置刷新间隔: ${config.updateIntervalMs} ms"
        binding.sliderAltitude.value = config.altitudeMeters.toFloat().coerceIn(0f, 2000f)
        binding.tvAltitudeLabel.text = "模拟海拔: ${config.altitudeMeters.toInt()} m"

        binding.rgRunMode.setOnCheckedChangeListener { _, checkedId ->
            val mode = if (checkedId == R.id.rbRoot) RunMode.ROOT else RunMode.NOROOT
            config = config.copy(runMode = mode)
            saveAndSync()
        }

        binding.switchLinkCadence.setOnCheckedChangeListener { _, checked ->
            config = config.copy(linkCadenceToSpeed = checked)
            saveAndSync()
        }

        binding.sliderInterval.addOnChangeListener { _, value, _ ->
            val ms = value.toLong()
            config = config.copy(updateIntervalMs = ms)
            binding.tvIntervalLabel.text = "位置刷新间隔: $ms ms"
            saveAndSync()
        }

        binding.sliderAltitude.addOnChangeListener { _, value, _ ->
            config = config.copy(altitudeMeters = value.toDouble())
            binding.tvAltitudeLabel.text = "模拟海拔: ${value.toInt()} m"
            saveAndSync()
        }

        binding.btnCheckRoot.setOnClickListener { checkRootAndLsp() }
        binding.btnOpenDevOptions.setOnClickListener {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }.onFailure {
                Toast.makeText(this, "无法直接打开，请手动进入系统设置 -> 开发者选项", Toast.LENGTH_SHORT).show()
            }
        }

        checkRootAndLsp()
    }

    private fun checkRootAndLsp() {
        binding.tvRootStatus.text = "正在检测 Root 与 LSPosed 环境..."
        lifecycleScope.launch(Dispatchers.IO) {
            val hasSu = RootUtils.hasSuBinary()
            val rootGranted = if (hasSu) RootUtils.checkRootAccess() else false
            val xposedActive = RootUtils.isXposedModuleActive()

            withContext(Dispatchers.Main) {
                val suStr = when {
                    rootGranted -> "Root 权限：已授权 (uid=0)"
                    hasSu -> "Root 权限：检测到 su，但未授权"
                    else -> "Root 权限：未检测到 Root"
                }
                val lspStr = if (xposedActive) {
                    "LSPosed 模块：已激活（可隐藏 Mock 并注入步频）"
                } else {
                    "LSPosed 模块：未激活（步频注入需在 LSPosed 中启用）"
                }
                binding.tvRootStatus.text = "$suStr\n$lspStr"
            }
        }
    }

    private fun saveAndSync() {
        StrideApplication.instance.prefs.saveConfig(config)
        SimulationController.updateLiveConfig(this, config)
    }
}
