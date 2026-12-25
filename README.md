# Stride

Android 模拟位置与路线回放工具（基于百度地图 SDK，支持 NOROOT 与 ROOT / LSPosed 模式）。

## 核心功能
- **单点模拟位置**：百度地图选点、POI 搜索、直接输入 `纬度,经度`、自动 BD09 ↔ WGS84 坐标转换、全局悬浮摇杆移动。
- **模拟路线**：地图自由点选途经点、支持百度步行/驾车路线规划自动贴合道路、实时显示计划路线（蓝）与实际带偏移轨迹（橙）。
- **速度范围浮动**：支持自定义速度区间（内置步行 / 慢跑 / 快跑 / 骑行 / 驾车预设），运行中平滑随机变速。
- **路线随机小幅偏移**：垂直于航向的平滑低频随机摆动，在保持基本跟随路线的前提下贴近真实 GPS 轨迹。
- **模拟步频（ROOT / LSPosed 模式）**：支持自定义步频区间（80–220 步/分）及随速度自动联动，通过 LSPosed Hook `SystemSensorManager$SensorEventQueue` 注入 `TYPE_STEP_COUNTER` / `TYPE_STEP_DETECTOR`，同时支持隐藏 `isFromMockProvider` / `isMock`。
- **路线保存与回放**：Room 本地持久化存储、暂停/继续/进度条拖动/单次/循环/往返，支持标准 GPX 1.1（兼容影梭 GoGoGo）导入与导出。

## 使用说明
1. **NOROOT 模式**：在手机「设置 → 开发者选项 → 选择模拟位置信息应用」中选择 `Stride`。
2. **ROOT / LSPosed 模式**：在 LSPosed 中启用 `Stride`，作用域勾选「系统框架 (`android`)」、「Stride」以及目标应用，重启目标应用后在 Stride 设置中切换为 ROOT 模式并开启模拟步频。
