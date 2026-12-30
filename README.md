# Stride

基于 **Flutter + FlClash [`prism_ui`](https://github.com/chen08209/prism_ui) 液态玻璃组件库** + **百度地图 Android SDK** 开发的 Android 模拟位置、路线仿真与步频模拟工具，支持免 Root（NOROOT）与 ROOT / LSPosed 双模式（当前为 `prism-ui` 分支）。

- **GitHub 主仓库**：https://github.com/Inkyiyo/Stride
- **GitLab 镜像仓库（国内优选）**：https://gitlab.com/inkyiyo/stride

## 主要功能
- **首次启动引导**：引导完成位置与通知权限、后台保活（忽略电池优化 + 允许完全后台行为）与开发者选项模拟位置设置，开箱即用。
- **单点模拟与常用地点库**：全屏百度地图选点、搜索框实时联想推荐（`SuggestionSearch`）、直接输入 `纬度,经度`、自动 BD09 ↔ WGS84 坐标转换、半透明玻璃罗盘悬浮摇杆 360° 移动，支持收藏常用地点并在主页底部一键切换。
- **模拟路线与平滑拐角**：地图依次点击添加途经点（撤销 / 清空 / 平滑拐角 / 保存），支持 Chaikin 切角曲线自动圆滑折线拐角，实时同屏显示计划路线（蓝）与实际带偏移轨迹（橙）。
- **速度范围浮动**：支持自定义速度区间（内置步行 / 慢跑 / 快跑 / 骑行 / 驾车预设），运行中在区间内平滑自然变速。
- **路线小幅度随机偏移**：在基本跟随路线的前提下，沿航向法线方向施加平滑低频随机摆动（可调 0.5–15 m），起终点平滑收拢，贴近真实 GPS 轨迹。
- **模拟步频（ROOT / LSPosed 模式，含模拟器虚拟计步传感器）**：支持自定义步频范围（80–220 步/分）及随速度自动联动，通过 LSPosed `New XSharedPreferences` (`xposedminversion=93`) + 主动传感器合成线程，**手机静止平放也能持续派发** `TYPE_STEP_COUNTER`、`TYPE_STEP_DETECTOR` 与跑步波形 `TYPE_ACCELEROMETER` 事件；在无硬件计步器的模拟器（如 MuMu）上自动虚拟硬件计步特性与传感器，解决支付宝等应用提示「无运动权限」的问题，并隐藏 `isFromMockProvider` / `isMock`。
- **一键下载系统匹配的 Zygisk Next & LSPosed 模块**：设置页内置环境识别（Android 版本 / API / ABI / KernelSU·Magisk·APatch），自动匹配下载最新的 `Zygisk Next` 与 `LSPosed` 刷入包到 `Download/Stride/`，下载完成后可一键拉起 Root 管理器刷入。
- **路线与地点库 + GPX 导入导出**：本地 SQLite 持久化路线与收藏地点，主页底部可直接选用路线/地点并快捷修改速度与参数，支持暂停/继续/进度条拖动/单次/循环/往返与标准 GPX 1.1。
- **后台保活、详细日志与双源在线更新**：模拟期间自动持有前台定位通知 + `PARTIAL_WAKE_LOCK` 唤醒锁，支持 `GPS / NETWORK / FUSED` 三源同步注入与自动自愈重连；应用内检查更新时自动测速选择 GitHub 或 GitLab 最快源，支持可关闭弹窗的后台进度下载并严格按架构匹配安装包。

## 安装包说明（GitHub / GitLab Releases）
- **`Stride-vX.Y.Z-arm64-v8a.apk`**：适用于绝大多数常规 Android 手机（应用内更新严格只匹配下载 `arm64-v8a` 包）。
- **`Stride-vX.Y.Z-emulator-x86_64.apk`**：适用于电脑 Android 模拟器（MuMu / 雷电 / Android Studio AVD 等）。

## 快速上手
1. **NOROOT 模式**：首次启动按引导授予位置、通知与后台保活权限（建议同时开启「忽略电池优化」与「允许完全后台行为」），并在「设置 → 开发者选项 → 选择模拟位置信息应用」中选择 `Stride`。
2. **ROOT / LSPosed 模式（步频模拟）**：
   - 若设备仅有 KernelSU / Magisk 而未安装 LSPosed，可在 Stride **「设置 → ROOT 步频环境模块下载」** 中直接获取并下载与当前系统自动匹配的 **Zygisk Next** 与 **LSPosed** ZIP 刷入包（保存至 `Download/Stride/`）。
   - 在 KernelSU / Magisk 的「模块」页先后刷入 Zygisk Next 与 LSPosed 并重启手机。
   - 打开 LSPosed 管理器启用 `Stride` 模块，作用域勾选 **「系统框架 (`android`)」**、**「Stride」** 以及目标跑步/计步应用，强行停止并重开目标应用即可生效。

## 开源项目与致谢
本项目在架构设计、交互风格与底层实现中引用或参考了以下优秀开源项目与 SDK，特此致谢：

| 项目 / 库 | 用途说明 | 开源协议 |
| --- | --- | --- |
| [Flutter](https://github.com/flutter/flutter) | 跨平台 UI 渲染引擎 | BSD-3-Clause |
| [prism_ui](https://github.com/chen08209/prism_ui) | FlClash 同款液态玻璃（Liquid Glass）、弹簧底栏与 iOS 风格组件库 | GPL-3.0 |
| [FlClash](https://github.com/chen08209/FlClash) | 卡片布局、状态概览与液态玻璃交互范式参考 | GPL-3.0 |
| [GoGoGo (影梭)](https://github.com/ZCShou/GoGoGo) | Android Mock Location API、BD09↔WGS84 坐标转换、GPX 轨迹与悬浮摇杆思路参考 | GPL-3.0 |
| [LSPosed](https://github.com/LSPosed/LSPosed) | ROOT 模式下隐藏 Mock 标记、步频传感器主动合成 Hook 接口及模块在线获取 | GPL-3.0 |
| [Zygisk Next](https://github.com/Dr-TSNG/ZygiskNext) | KernelSU / APatch / Magisk 环境下独立 Zygisk 运行时模块在线获取 | Proprietary / Release |
| [Google Gson](https://github.com/google/gson) | 轨迹点与 GitHub/GitLab Release JSON 解析 | Apache-2.0 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 模拟循环、异步定位与后台文件/网络任务调度 | Apache-2.0 |
| [AndroidX](https://developer.android.com/jetpack/androidx) | `core-ktx`、`lifecycle-service`、`FileProvider` 等系统兼容组件 | Apache-2.0 |
| [百度地图 Android SDK](https://lbsyun.baidu.com/) | 地图渲染（`TextureMapView`）、地点联想搜索（`SuggestionSearch`）与逆地理编码 | 百度地图开放平台协议 |
