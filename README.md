# Stride

基于 **Flutter (Material 3 毛玻璃风格)** + **百度地图 Android SDK** 开发的 Android 模拟位置、路线仿真与步频模拟工具，支持免 Root（NOROOT）与 ROOT / LSPosed 双模式。

## 主要功能
- **单点模拟位置**：全屏百度地图选点、搜索框实时联想推荐（`SuggestionSearch`）、直接输入 `纬度,经度`、自动 BD09 ↔ WGS84 坐标转换、全局悬浮摇杆 360° 移动。
- **模拟路线与自动贴路**：地图依次点击添加途经点，支持百度「步行贴路 / 驾车贴路」沿真实道路自动生成轨迹，实时同屏显示计划路线（蓝）与实际带偏移轨迹（橙）。
- **速度范围浮动**：支持自定义速度区间（内置步行 / 慢跑 / 快跑 / 骑行 / 驾车预设），运行中在区间内平滑自然变速。
- **路线小幅度随机偏移**：在基本跟随路线的前提下，沿航向法线方向施加平滑低频随机摆动（可调 0.5–15 m），起终点平滑收拢，贴近真实 GPS 轨迹。
- **模拟步频（ROOT / LSPosed 模式）**：支持自定义步频范围（80–220 步/分）及随速度自动联动，通过 LSPosed Hook 系统传感器分发注入 `TYPE_STEP_COUNTER` / `TYPE_STEP_DETECTOR`，并隐藏 `isFromMockProvider` / `isMock`。
- **路线保存、回放与 GPX 导入导出**：本地 SQLite 持久化路线库，支持暂停/继续/进度条拖动/单次/循环/往返，兼容标准 GPX 1.1（如影梭 GoGoGo）。
- **后台保活与在线更新**：模拟期间自动持有前台定位通知 + `PARTIAL_WAKE_LOCK` 唤醒锁，支持一键申请电池优化白名单、运行日志导出以及应用内 GitHub Release 自动匹配架构下载更新。

## 安装包说明（GitHub Releases）
- **`Stride-vX.Y.Z-arm64-v8a.apk`**：适用于绝大多数常规 Android 手机。
- **`Stride-vX.Y.Z-emulator-x86_64.apk`**：适用于电脑 Android 模拟器（MuMu / 雷电 / Android Studio AVD 等）。

## 快速上手
1. **NOROOT 模式**：在手机「设置 → 开发者选项 → 选择模拟位置信息应用」中选择 `Stride`。
2. **ROOT / LSPosed 模式**：在 LSPosed 中启用 `Stride`，作用域勾选「系统框架 (`android`)」、「Stride」以及目标应用，重启目标应用后在 Stride 设置页切换为 ROOT 模式并开启模拟步频。
