import 'package:flutter/material.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

class SettingsPage extends StatelessWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final ThemeMode themeMode;
  final Color seedColor;
  final ValueChanged<SimConfig> onConfigChanged;
  final VoidCallback onRefreshRoot;
  final ValueChanged<ThemeMode> onThemeModeChanged;
  final ValueChanged<Color> onSeedColorChanged;

  const SettingsPage({
    super.key,
    required this.config,
    required this.snapshot,
    required this.rootStatus,
    required this.themeMode,
    required this.seedColor,
    required this.onConfigChanged,
    required this.onRefreshRoot,
    required this.onThemeModeChanged,
    required this.onSeedColorChanged,
  });

  static const List<Color> _accentColors = [
    Color(0xFF2563EB), // Blue (FlClash default)
    Color(0xFF0D9488), // Teal
    Color(0xFF7C3AED), // Purple
    Color(0xFF059669), // Emerald
    Color(0xFFEA580C), // Orange
    Color(0xFFDB2777), // Pink
  ];

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;

    return Scaffold(
      appBar: AppBar(
        title: const Text('设置与环境', style: TextStyle(fontWeight: FontWeight.bold)),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(14, 8, 14, 28),
        children: [
          // FlClash-style 2x2 Status Overview Grid
          Row(
            children: [
              Expanded(
                child: _StatusTile(
                  icon: Icons.security_rounded,
                  label: '运行模式',
                  value: config.runMode == RunModeType.root ? 'ROOT / LSPosed' : 'NOROOT 模式',
                  highlight: config.runMode == RunModeType.root,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  icon: Icons.terminal_rounded,
                  label: 'Root 权限',
                  value: rootStatus.rootGranted
                      ? '已授权 (uid=0)'
                      : (rootStatus.hasSu ? '未授权' : '未检测到'),
                  highlight: rootStatus.rootGranted,
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
          Row(
            children: [
              Expanded(
                child: _StatusTile(
                  icon: Icons.extension_rounded,
                  label: 'LSPosed 模块',
                  value: rootStatus.xposedActive ? '已激活' : '未激活',
                  highlight: rootStatus.xposedActive,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  icon: Icons.radar_rounded,
                  label: '模拟状态',
                  value: snapshot.isRunning ? '运行中' : '待机',
                  highlight: snapshot.isRunning,
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Run Mode Card
          _GroupCard(
            title: '定位运行模式',
            children: [
              RadioListTile<RunModeType>(
                value: RunModeType.noroot,
                groupValue: config.runMode,
                title: const Text('NOROOT 模拟位置', style: TextStyle(fontWeight: FontWeight.w600)),
                subtitle: const Text('免 Root，通过开发者选项模拟位置 API 注入', style: TextStyle(fontSize: 12)),
                onChanged: (v) {
                  if (v != null) onConfigChanged(config.copyWith(runMode: v));
                },
              ),
              RadioListTile<RunModeType>(
                value: RunModeType.root,
                groupValue: config.runMode,
                title: const Text('ROOT / LSPosed 模式', style: TextStyle(fontWeight: FontWeight.w600)),
                subtitle: const Text('支持隐藏 Mock 标记并向目标 App 注入模拟步频', style: TextStyle(fontSize: 12)),
                onChanged: (v) {
                  if (v != null) onConfigChanged(config.copyWith(runMode: v));
                },
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 4, 14, 12),
                child: Row(
                  children: [
                    FilledButton.tonalIcon(
                      onPressed: onRefreshRoot,
                      icon: const Icon(Icons.refresh_rounded, size: 18),
                      label: const Text('检测 Root'),
                    ),
                    const SizedBox(width: 10),
                    OutlinedButton.icon(
                      onPressed: () => StrideBridge.openDeveloperOptions(),
                      icon: const Icon(Icons.developer_mode_rounded, size: 18),
                      label: const Text('开发者选项'),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // FlClash-style Appearance Card
          _GroupCard(
            title: '外观与主题（FlClash 风格）',
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 6, 14, 10),
                child: SegmentedButton<ThemeMode>(
                  segments: const [
                    ButtonSegment(value: ThemeMode.system, label: Text('跟随系统')),
                    ButtonSegment(value: ThemeMode.light, label: Text('浅色')),
                    ButtonSegment(value: ThemeMode.dark, label: Text('深色')),
                  ],
                  selected: {themeMode},
                  onSelectionChanged: (s) => onThemeModeChanged(s.first),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 2, 14, 14),
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: _accentColors.map((c) {
                    final selected = c.toARGB32() == seedColor.toARGB32();
                    return GestureDetector(
                      onTap: () => onSeedColorChanged(c),
                      child: Container(
                        width: 34,
                        height: 34,
                        decoration: BoxDecoration(
                          color: c,
                          shape: BoxShape.circle,
                          border: selected ? Border.all(color: cs.onSurface, width: 3) : null,
                        ),
                        child: selected
                            ? const Icon(Icons.check_rounded, color: Colors.white, size: 18)
                            : null,
                      ),
                    );
                  }).toList(),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Advanced GPS Card
          _GroupCard(
            title: '高级 GPS 与步频设置',
            children: [
              SwitchListTile(
                title: const Text('步频随模拟速度自动联动', style: TextStyle(fontSize: 14)),
                subtitle: const Text('速度变快时步频同步升高，更贴近真实跑姿', style: TextStyle(fontSize: 12)),
                value: config.linkCadenceToSpeed,
                onChanged: (v) => onConfigChanged(config.copyWith(linkCadenceToSpeed: v)),
              ),
              ListTile(
                title: Text('位置刷新间隔：${config.updateIntervalMs} ms', style: const TextStyle(fontSize: 14)),
                subtitle: Slider(
                  min: 200,
                  max: 2000,
                  divisions: 18,
                  value: config.updateIntervalMs.toDouble().clamp(200, 2000),
                  onChanged: (v) => onConfigChanged(config.copyWith(updateIntervalMs: v.round())),
                ),
              ),
              ListTile(
                title: Text('模拟海拔高度：${config.altitudeMeters.round()} m', style: const TextStyle(fontSize: 14)),
                subtitle: Slider(
                  min: 0,
                  max: 2000,
                  divisions: 40,
                  value: config.altitudeMeters.clamp(0, 2000),
                  onChanged: (v) => onConfigChanged(config.copyWith(altitudeMeters: v)),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Quick Start Guide Card
          _GroupCard(
            title: '快速上手指南',
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 14),
                child: Text(
                  '1. NOROOT 模式：点击上方「开发者选项」→「选择模拟位置信息应用」→ 选中 Stride。\n'
                  '2. 模拟路线：在地图页切换顶部「路线模拟」，依次点击地图标点，可使用「步行贴路」自动沿道路生成轨迹，点右下角调参设置速度浮动与随机偏移。\n'
                  '3. ROOT 步频：在 LSPosed 启用 Stride 并勾选系统框架与目标 App，重启目标 App 后切换为 ROOT 模式并开启模拟步频。',
                  style: TextStyle(fontSize: 12.5, height: 1.6, color: cs.onSurfaceVariant),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _StatusTile extends StatelessWidget {
  final IconData icon;
  final String label;
  final String value;
  final bool highlight;

  const _StatusTile({
    required this.icon,
    required this.label,
    required this.value,
    required this.highlight,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: highlight ? cs.primaryContainer.withValues(alpha: 0.65) : cs.surfaceContainerLow,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(
          color: highlight
              ? cs.primary.withValues(alpha: 0.4)
              : cs.outlineVariant.withValues(alpha: 0.45),
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, size: 20, color: highlight ? cs.primary : cs.onSurfaceVariant),
          const SizedBox(height: 8),
          Text(label, style: TextStyle(fontSize: 11.5, color: cs.onSurfaceVariant)),
          const SizedBox(height: 2),
          Text(
            value,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w700,
              color: highlight ? cs.onPrimaryContainer : cs.onSurface,
            ),
          ),
        ],
      ),
    );
  }
}

class _GroupCard extends StatelessWidget {
  final String title;
  final List<Widget> children;

  const _GroupCard({required this.title, required this.children});

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Container(
      decoration: BoxDecoration(
        color: cs.surfaceContainerLow,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
            child: Text(
              title,
              style: TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w700,
                color: cs.primary,
              ),
            ),
          ),
          ...children,
        ],
      ),
    );
  }
}
