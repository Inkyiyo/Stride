import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

class SettingsPage extends StatefulWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final bool batteryWhitelisted;
  final int updateProgressPercent;
  final ThemeMode themeMode;
  final Color seedColor;
  final ValueChanged<SimConfig> onConfigChanged;
  final Future<RootStatus> Function() onRefreshRoot;
  final VoidCallback onRefreshBattery;
  final ValueChanged<ThemeMode> onThemeModeChanged;
  final ValueChanged<Color> onSeedColorChanged;

  const SettingsPage({
    super.key,
    required this.config,
    required this.snapshot,
    required this.rootStatus,
    required this.batteryWhitelisted,
    required this.updateProgressPercent,
    required this.themeMode,
    required this.seedColor,
    required this.onConfigChanged,
    required this.onRefreshRoot,
    required this.onRefreshBattery,
    required this.onThemeModeChanged,
    required this.onSeedColorChanged,
  });

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  static const List<Color> _accentColors = [
    Color(0xFF2563EB), // Blue
    Color(0xFF0D9488), // Teal
    Color(0xFF7C3AED), // Purple
    Color(0xFF059669), // Emerald
    Color(0xFFEA580C), // Orange
    Color(0xFFDB2777), // Pink
  ];

  String _logPreview = '';
  bool _loadingLogs = false;
  String _versionName = '2.1.0';
  String _repoUrl = 'https://github.com/Inkyiyo/Stride';
  String _deviceAbi = 'arm64-v8a';
  bool _checkingUpdate = false;
  bool _downloadingUpdate = false;

  @override
  void initState() {
    super.initState();
    _loadLogs();
    _loadAppInfo();
  }

  Future<void> _loadAppInfo() async {
    final info = await StrideBridge.getAppInfo();
    if (!mounted) return;
    setState(() {
      _versionName = info['versionName'] ?? '2.1.0';
      _repoUrl = info['repoUrl'] ?? 'https://github.com/Inkyiyo/Stride';
      _deviceAbi = info['abi'] ?? 'arm64-v8a';
    });
  }

  Future<void> _loadLogs() async {
    setState(() => _loadingLogs = true);
    final text = await StrideBridge.getLogs();
    if (!mounted) return;
    setState(() {
      _logPreview = text;
      _loadingLogs = false;
    });
  }

  Future<void> _handleSelectRootMode() async {
    final status = await widget.onRefreshRoot();
    if (!mounted) return;
    if (!status.rootGranted) {
      await showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          icon: const Icon(Icons.gpp_bad_rounded, color: Colors.orange, size: 36),
          title: const Text('未检测到 Root 权限'),
          content: Text(
            status.hasSu
                ? '检测到设备存在 su 文件，但 Stride 未获得 Root 授权（uid=0）。\n\n请在 Magisk / KernelSU 中为 Stride 授予超级用户权限后再开启 ROOT 模式。'
                : '当前设备未 Root，无法启用 ROOT / LSPosed 模式及步频传感器注入。\n\n你可以继续使用免 Root 的「NOROOT 模拟位置」模式。',
          ),
          actions: [
            FilledButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('知道了'),
            ),
          ],
        ),
      );
      return;
    }
    widget.onConfigChanged(widget.config.copyWith(runMode: RunModeType.root));
  }

  Future<void> _checkGithubUpdate() async {
    setState(() => _checkingUpdate = true);
    try {
      final info = await StrideBridge.checkGithubUpdate();
      if (!mounted) return;
      setState(() => _checkingUpdate = false);

      final hasUpdate = (info['hasUpdate'] as bool?) ?? false;
      final latestTag = info['latestTag']?.toString() ?? '';
      final releaseNotes = info['releaseNotes']?.toString() ?? '';
      final assetName = info['assetName']?.toString() ?? '';
      final downloadUrl = info['downloadUrl']?.toString() ?? '';
      final sizeBytes = (info['assetSizeBytes'] as num?)?.toInt() ?? 0;
      final sizeMb = sizeBytes > 0 ? '${(sizeBytes / 1024 / 1024).toStringAsFixed(1)} MB' : '';

      final cs = Theme.of(context).colorScheme;
      final startDownload = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          icon: Icon(
            hasUpdate ? Icons.new_releases_rounded : Icons.verified_rounded,
            color: hasUpdate ? cs.primary : Colors.green,
            size: 32,
          ),
          title: Text(hasUpdate ? '发现新版本 $latestTag' : '已是最新版本 ($latestTag)'),
          content: ConstrainedBox(
            constraints: const BoxConstraints(maxHeight: 360),
            child: SingleChildScrollView(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    hasUpdate
                        ? '当前 v$_versionName → 最新 $latestTag\n匹配架构 ($_deviceAbi)：${assetName.isNotEmpty ? assetName : '未找到对应架构包'} ${sizeMb.isNotEmpty ? '($sizeMb)' : ''}'
                        : '当前版本 v$_versionName 已是最新（设备架构 $_deviceAbi）',
                    style: TextStyle(fontSize: 12.5, color: cs.onSurfaceVariant),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    '更新公告',
                    style: TextStyle(
                      fontSize: 13,
                      fontWeight: FontWeight.w700,
                      color: cs.primary,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Container(
                    width: double.infinity,
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: cs.surfaceContainerHighest.withValues(alpha: 0.6),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Text(
                      releaseNotes.isNotEmpty ? releaseNotes : '暂无更新公告',
                      style: const TextStyle(fontSize: 12.5, height: 1.55),
                    ),
                  ),
                ],
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(hasUpdate ? '稍后' : '关闭'),
            ),
            if (hasUpdate)
              FilledButton.icon(
                onPressed: downloadUrl.isNotEmpty ? () => Navigator.pop(ctx, true) : null,
                icon: const Icon(Icons.download_rounded, size: 18),
                label: const Text('立即下载更新'),
              ),
          ],
        ),
      );

      if (hasUpdate && startDownload == true && downloadUrl.isNotEmpty) {
        setState(() => _downloadingUpdate = true);
        try {
          await StrideBridge.downloadAndInstallUpdate(downloadUrl);
        } catch (e) {
          if (mounted) {
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(content: Text('下载失败：$e')),
            );
          }
        } finally {
          if (mounted) setState(() => _downloadingUpdate = false);
        }
      }
    } catch (e) {
      if (!mounted) return;
      setState(() => _checkingUpdate = false);
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('检查更新失败：$e')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final bottomClearance = MediaQuery.of(context).padding.bottom + 16.0;

    return Scaffold(
      appBar: AppBar(
        title: const Text('设置与环境', style: TextStyle(fontWeight: FontWeight.bold)),
      ),
      body: ListView(
        padding: EdgeInsets.fromLTRB(14, 8, 14, bottomClearance),
        children: [
          // FlClash-style 2x2 Status Overview Grid
          Row(
            children: [
              Expanded(
                child: _StatusTile(
                  icon: Icons.security_rounded,
                  label: '运行模式',
                  value: widget.config.runMode == RunModeType.root ? 'ROOT / LSPosed' : 'NOROOT 模式',
                  highlight: widget.config.runMode == RunModeType.root,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  icon: Icons.terminal_rounded,
                  label: 'Root 权限',
                  value: widget.rootStatus.rootGranted
                      ? '已授权 (uid=0)'
                      : (widget.rootStatus.hasSu ? '未授权' : '未检测到'),
                  highlight: widget.rootStatus.rootGranted,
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
                  value: widget.rootStatus.xposedActive ? '已激活' : '未激活',
                  highlight: widget.rootStatus.xposedActive,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  icon: Icons.battery_charging_full_rounded,
                  label: '后台保活白名单',
                  value: widget.batteryWhitelisted ? '已开启保护' : '未加入白名单',
                  highlight: widget.batteryWhitelisted,
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Background Keep-Alive Card
          _GroupCard(
            title: '后台保活与防杀保护',
            children: [
              ListTile(
                leading: Icon(
                  widget.batteryWhitelisted ? Icons.verified_rounded : Icons.warning_amber_rounded,
                  color: widget.batteryWhitelisted ? Colors.green : Colors.orange,
                ),
                title: Text(
                  widget.batteryWhitelisted ? '已忽略电池优化（后台保活就绪）' : '建议加入系统电池优化白名单',
                  style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 14),
                ),
                subtitle: const Text(
                  '模拟运行时自动持有前台定位通知 + CPU 唤醒锁 (Partial WakeLock)，加入白名单可防止锁屏或切后台后轨迹中断。',
                  style: TextStyle(fontSize: 12),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 0, 14, 12),
                child: Row(
                  children: [
                    FilledButton.tonalIcon(
                      onPressed: () async {
                        await StrideBridge.requestIgnoreBatteryOptimizations();
                        await Future.delayed(const Duration(milliseconds: 500));
                        widget.onRefreshBattery();
                      },
                      icon: const Icon(Icons.bolt_rounded, size: 18),
                      label: Text(widget.batteryWhitelisted ? '白名单已开' : '忽略电池优化'),
                    ),
                    const SizedBox(width: 10),
                    OutlinedButton.icon(
                      onPressed: () => StrideBridge.openAppDetails(),
                      icon: const Icon(Icons.settings_applications_rounded, size: 18),
                      label: const Text('完全后台行为'),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Run Mode Card
          _GroupCard(
            title: '定位运行模式',
            children: [
              RadioListTile<RunModeType>(
                value: RunModeType.noroot,
                groupValue: widget.config.runMode,
                title: const Text('NOROOT 模拟位置', style: TextStyle(fontWeight: FontWeight.w600)),
                subtitle: const Text('免 Root，通过开发者选项模拟位置 API 注入', style: TextStyle(fontSize: 12)),
                onChanged: (v) {
                  if (v != null) widget.onConfigChanged(widget.config.copyWith(runMode: v));
                },
              ),
              RadioListTile<RunModeType>(
                value: RunModeType.root,
                groupValue: widget.config.runMode,
                title: const Text('ROOT / LSPosed 模式', style: TextStyle(fontWeight: FontWeight.w600)),
                subtitle: const Text('支持隐藏 Mock 标记并向目标 App 注入模拟步频', style: TextStyle(fontSize: 12)),
                onChanged: (_) => _handleSelectRootMode(),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 4, 14, 12),
                child: Row(
                  children: [
                    FilledButton.tonalIcon(
                      onPressed: widget.onRefreshRoot,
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

          // GitHub Repository & In-App Updater Card
          _GroupCard(
            title: '关于与 GitHub 在线更新',
            children: [
              ListTile(
                leading: CircleAvatar(
                  backgroundColor: cs.primaryContainer,
                  child: Icon(Icons.code_rounded, color: cs.onPrimaryContainer, size: 20),
                ),
                title: Text('Stride v$_versionName ($_deviceAbi)',
                    style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14)),
                subtitle: Text(_repoUrl, style: TextStyle(fontSize: 12, color: cs.primary)),
                trailing: IconButton(
                  tooltip: '复制仓库地址',
                  icon: const Icon(Icons.copy_rounded, size: 18),
                  onPressed: () async {
                    await Clipboard.setData(ClipboardData(text: _repoUrl));
                    if (!context.mounted) return;
                    ScaffoldMessenger.of(context).showSnackBar(
                      const SnackBar(content: Text('已复制 GitHub 项目地址')),
                    );
                  },
                ),
                onTap: () => StrideBridge.openUrl(_repoUrl),
              ),
              if (_downloadingUpdate)
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      LinearProgressIndicator(
                        value: widget.updateProgressPercent > 0
                            ? widget.updateProgressPercent / 100.0
                            : null,
                      ),
                      const SizedBox(height: 4),
                      Text(
                        '正在从 GitHub 下载安装包... ${widget.updateProgressPercent}%',
                        style: TextStyle(fontSize: 11.5, color: cs.onSurfaceVariant),
                      ),
                    ],
                  ),
                ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 0, 14, 12),
                child: Row(
                  children: [
                    FilledButton.icon(
                      onPressed: (_checkingUpdate || _downloadingUpdate) ? null : _checkGithubUpdate,
                      icon: _checkingUpdate
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white),
                            )
                          : const Icon(Icons.system_update_rounded, size: 18),
                      label: Text(_checkingUpdate ? '检查中...' : '检查更新'),
                    ),
                    const SizedBox(width: 10),
                    OutlinedButton.icon(
                      onPressed: () => StrideBridge.openUrl(_repoUrl),
                      icon: const Icon(Icons.open_in_new_rounded, size: 16),
                      label: const Text('打开 GitHub'),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // FlClash-style Appearance Card
          _GroupCard(
            title: '外观与毛玻璃主题',
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 6, 14, 10),
                child: SegmentedButton<ThemeMode>(
                  segments: const [
                    ButtonSegment(value: ThemeMode.system, label: Text('跟随系统')),
                    ButtonSegment(value: ThemeMode.light, label: Text('浅色')),
                    ButtonSegment(value: ThemeMode.dark, label: Text('深色')),
                  ],
                  selected: {widget.themeMode},
                  onSelectionChanged: (s) => widget.onThemeModeChanged(s.first),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 2, 14, 14),
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: _accentColors.map((c) {
                    final selected = c.toARGB32() == widget.seedColor.toARGB32();
                    return GestureDetector(
                      onTap: () => widget.onSeedColorChanged(c),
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
                value: widget.config.linkCadenceToSpeed,
                onChanged: (v) => widget.onConfigChanged(widget.config.copyWith(linkCadenceToSpeed: v)),
              ),
              ListTile(
                title: Text('位置刷新间隔：${widget.config.updateIntervalMs} ms', style: const TextStyle(fontSize: 14)),
                subtitle: Slider(
                  min: 200,
                  max: 2000,
                  divisions: 18,
                  value: widget.config.updateIntervalMs.toDouble().clamp(200, 2000),
                  onChanged: (v) => widget.onConfigChanged(widget.config.copyWith(updateIntervalMs: v.round())),
                ),
              ),
              ListTile(
                title: Text('模拟海拔高度：${widget.config.altitudeMeters.round()} m', style: const TextStyle(fontSize: 14)),
                subtitle: Slider(
                  min: 0,
                  max: 2000,
                  divisions: 40,
                  value: widget.config.altitudeMeters.clamp(0, 2000),
                  onChanged: (v) => widget.onConfigChanged(widget.config.copyWith(altitudeMeters: v)),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Diagnostics & Log Export Card
          _GroupCard(
            title: '运行日志与排查导出',
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 4, 14, 8),
                child: Wrap(
                  spacing: 8,
                  runSpacing: 6,
                  children: [
                    FilledButton.icon(
                      onPressed: () async {
                        final ok = await StrideBridge.exportLogs();
                        if (!context.mounted) return;
                        ScaffoldMessenger.of(context).showSnackBar(
                          SnackBar(content: Text(ok ? '日志已导出保存' : '已取消导出')),
                        );
                      },
                      icon: const Icon(Icons.file_download_outlined, size: 18),
                      label: const Text('导出日志'),
                    ),
                    FilledButton.tonalIcon(
                      onPressed: () async {
                        await _loadLogs();
                        if (_logPreview.isNotEmpty) {
                          await Clipboard.setData(ClipboardData(text: _logPreview));
                          if (!context.mounted) return;
                          ScaffoldMessenger.of(context).showSnackBar(
                            const SnackBar(content: Text('已复制最近日志到剪贴板')),
                          );
                        }
                      },
                      icon: const Icon(Icons.copy_rounded, size: 16),
                      label: const Text('复制'),
                    ),
                    OutlinedButton.icon(
                      onPressed: _loadLogs,
                      icon: const Icon(Icons.refresh_rounded, size: 16),
                      label: const Text('刷新'),
                    ),
                    TextButton.icon(
                      onPressed: () async {
                        await StrideBridge.clearLogs();
                        await _loadLogs();
                      },
                      icon: Icon(Icons.delete_outline_rounded, size: 16, color: cs.error),
                      label: Text('清空', style: TextStyle(color: cs.error)),
                    ),
                  ],
                ),
              ),
              Container(
                margin: const EdgeInsets.fromLTRB(14, 0, 14, 14),
                padding: const EdgeInsets.all(10),
                height: 170,
                width: double.infinity,
                decoration: BoxDecoration(
                  color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: _loadingLogs
                    ? const Center(child: CircularProgressIndicator(strokeWidth: 2))
                    : SingleChildScrollView(
                        reverse: true,
                        child: SelectableText(
                          _logPreview.isEmpty ? '暂无运行日志' : _logPreview,
                          style: TextStyle(
                            fontFamily: 'monospace',
                            fontSize: 10.5,
                            color: cs.onSurfaceVariant,
                            height: 1.4,
                          ),
                        ),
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
