# Stride

基于 **Flutter (Material 3 毛玻璃风格)** + **百度地图 Android SDK** 开发的 Android 模拟位置、路线仿真与步频模拟工具，支持免 Root（NOROOT）与 ROOT / LSPosed 双模式。

## 主要功能
- **首次启动引导**：引导完成位置与通知权限、后台保活（电池优化白名单）与开发者选项模拟位置设置，开箱即用。
- **单点模拟位置**：全屏百度地图选点、搜索框实时联想推荐（`SuggestionSearch`）、直接输入 `纬度,经度`、自动 BD09 ↔ WGS84 坐标转换、全新半透明玻璃罗盘悬浮摇杆 360° 移动。
- **模拟路线**：地图依次点击添加途经点（撤销 / 清空 / 保存），实时同屏显示计划路线（蓝）与实际带偏移轨迹（橙）。
- **速度范围浮动**：支持自定义速度区间（内置步行 / 慢跑 / 快跑 / 骑行 / 驾车预设），运行中在区间内平滑自然变速。
- **路线小幅度随机偏移**：在基本跟随路线的前提下，沿航向法线方向施加平滑低频随机摆动（可调 0.5–15 m），起终点平滑收拢，贴近真实 GPS 轨迹。
- **模拟步频（ROOT / LSPosed 模式）**：支持自定义步频范围（80–220 步/分）及随速度自动联动，通过 LSPosed Hook 系统传感器分发注入 `TYPE_STEP_COUNTER` / `TYPE_STEP_DETECTOR`，并隐藏 `isFromMockProvider` / `isMock`。
- **路线保存、回放与 GPX 导入导出**：本地 SQLite 持久化路线库，支持暂停/继续/进度条拖动/单次/循环/往返，兼容标准 GPX 1.1。
- **后台保活、日志导出与在线更新**：模拟期间自动持有前台定位通知 + `PARTIAL_WAKE_LOCK` 唤醒锁，支持运行日志导出以及应用内按设备架构（`arm64-v8a` / `x86_64`）严格匹配下载 GitHub Release 更新。

## 安装包说明（GitHub Releases）
- **`Stride-vX.Y.Z-arm64-v8a.apk`**：适用于绝大多数常规 Android 手机（应用内更新时仅匹配下载 `arm64-v8a` 包）。
- **`Stride-vX.Y.Z-emulator-x86_64.apk`**：适用于电脑 Android 模拟器（MuMu / 雷电 / Android Studio AVD 等）。

## 快速上手
1. **NOROOT 模式**：首次启动按引导授予位置、通知与电池优化白名单权限，并在「设置 → 开发者选项 → 选择模拟位置信息应用」中选择 `Stride`。
2. **ROOT / LSPosed 模式**：在 LSPosed 中启用 `Stride`，作用域勾选「系统框架 (`android`)」、「Stride」以及目标应用，重启目标应用后在 Stride 设置页切换为 ROOT 模式并开启模拟步频。

## 开源项目与致谢
本项目在架构设计、交互风格与底层实现中引用或参考了以下优秀开源项目与 SDK，特此致谢：

| 项目 / 库 | 用途说明 | 开源协议 |
| --- | --- | --- |
| [Flutter](https://github.com/flutter/flutter) | 跨平台 Material 3 与毛玻璃 UI 框架 | BSD-3-Clause |
| [FlClash](https://github.com/chen08209/FlClash) | Material 3 卡片布局、状态概览与底部导航交互风格参考 | GPL-3.0 |
| [GoGoGo (影梭)](https://github.com/ZCShou/GoGoGo) | Android Mock Location API、BD09↔WGS84 坐标转换、GPX 轨迹与悬浮摇杆思路参考 | GPL-3.0 |
| [XposedBridge / LSPosed API](https://github.com/LSPosed/LSPosed) | ROOT 模式下隐藏 Mock 标记与步频传感器事件 Hook 接口 | Apache-2.0 / GPL-3.0 |
| [Google Gson](https://github.com/google/gson) | 轨迹点与 GitHub Release JSON 解析 | Apache-2.0 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 模拟循环、异步定位与后台文件/网络任务调度 | Apache-2.0 |
| [AndroidX](https://developer.android.com/jetpack/androidx) | `core-ktx`、`lifecycle-service`、`FileProvider` 等系统兼容组件 | Apache-2.0 |
| [百度地图 Android SDK](https://lbsyun.baidu.com/) | 地图渲染（`TextureMapView`）、地点联想搜索（`SuggestionSearch`）与逆地理编码 | 百度地图开放平台协议 |
