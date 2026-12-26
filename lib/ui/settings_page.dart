import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

class SettingsPage extends StatefulWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final bool batteryWhitelisted;
  final ValueNotifier<UpdateProgress> updateProgress;
  final ValueNotifier<ModuleDownloadProgress> moduleProgress;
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
    required this.updateProgress,
    required this.moduleProgress,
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
  String _versionName = '2.4.2';
  String _githubRepoUrl = 'https://github.com/Inkyiyo/Stride';
  String _gitlabRepoUrl = 'https://gitlab.com/inkyiyo/stride';
  String _deviceAbi = 'arm64-v8a';
  bool _checkingUpdate = false;

  RootEnvSummary _envSummary = const RootEnvSummary();
  List<RootModuleRelease> _rootModules = [];
  bool _loadingModules = false;
  String? _moduleError;
  final Map<String, String> _downloadedModulePaths = {};

  @override
  void initState() {
    super.initState();
    _loadLogs();
    _loadAppInfo();
    _loadRootEnv();
  }

  Future<void> _loadRootEnv() async {
    try {
      final env = await StrideBridge.getRootEnvSummary();
      if (mounted) setState(() => _envSummary = env);
    } catch (_) {}
  }

  Future<void> _fetchMatchedRootModules() async {
    setState(() {
      _loadingModules = true;
      _moduleError = null;
    });
    try {
      final list = await StrideBridge.fetchRootModules();
      if (!mounted) return;
      setState(() {
        _rootModules = list;
        _loadingModules = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _loadingModules = false;
        _moduleError = e.toString().replaceFirst('PlatformException(MODULE_ERR, ', '').replaceFirst(', null, null)', '');
      });
    }
  }

  void _showModuleDownloadProgressDialog() {
    showDialog<void>(
      context: context,
      barrierDismissible: true,
      builder: (ctx) => ValueListenableBuilder<ModuleDownloadProgress>(
        valueListenable: widget.moduleProgress,
        builder: (ctx, prog, _) {
          final cs = Theme.of(ctx).colorScheme;
          final doneMb = (prog.downloadedBytes / 1024 / 1024).toStringAsFixed(2);
          final totalMb = prog.totalBytes > 0
              ? (prog.totalBytes / 1024 / 1024).toStringAsFixed(2)
              : '--';
          return AlertDialog(
            icon: Icon(
              prog.percent >= 100 ? Icons.check_circle_rounded : Icons.downloading_rounded,
              color: prog.percent >= 100 ? Colors.green : cs.primary,
              size: 32,
            ),
            title: Text(prog.percent >= 100 ? '${prog.title} 下载完成' : '正在下载 ${prog.title}'),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '文件：${prog.fileName}\n目录：Download/Stride/',
                  style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant, height: 1.45),
                ),
                const SizedBox(height: 14),
                ClipRRect(
                  borderRadius: BorderRadius.circular(8),
                  child: LinearProgressIndicator(
                    minHeight: 8,
                    value: prog.percent > 0 ? prog.percent / 100.0 : null,
                  ),
                ),
                const SizedBox(height: 8),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '$doneMb MB / $totalMb MB',
                      style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                    ),
                    Text(
                      '${prog.percent}%',
                      style: TextStyle(
                        fontSize: 13,
                        fontWeight: FontWeight.w800,
                        color: cs.primary,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  '可关闭此弹窗，下载将在后台继续并在完成后提示刷入。',
                  style: TextStyle(fontSize: 11, color: cs.onSurfaceVariant),
                ),
              ],
            ),
            actions: [
              FilledButton.tonal(
                onPressed: () => Navigator.pop(ctx),
                child: const Text('关闭弹窗'),
              ),
            ],
          );
        },
      ),
    );
  }

  Future<void> _downloadRootModule(RootModuleRelease mod) async {
    if (widget.moduleProgress.value.isDownloading) {
      _showModuleDownloadProgressDialog();
      return;
    }
    widget.moduleProgress.value = ModuleDownloadProgress(
      isDownloading: true,
      id: mod.id,
      title: mod.title,
      fileName: mod.fileName,
      downloadedBytes: 0,
      totalBytes: mod.sizeBytes,
      percent: 0,
    );
    if (mounted) _showModuleDownloadProgressDialog();
    try {
      final savedPath = await StrideBridge.downloadRootModule(
        id: mod.id,
        fileName: mod.fileName,
        url: mod.downloadUrl,
      );
      if (!mounted) return;
      setState(() => _downloadedModulePaths[mod.id] = savedPath);
      widget.moduleProgress.value = widget.moduleProgress.value.copyWith(
        isDownloading: false,
        percent: 100,
      );
      await showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          icon: const Icon(Icons.check_circle_rounded, color: Colors.green, size: 34),
          title: Text('${mod.title} 已下载'),
          content: Text(
            '刷入包已保存到系统公共下载目录：\n$savedPath\n\n'
            '刷入步骤：\n'
            '1. 打开 ${_envSummary.hasRootManager ? _envSummary.rootManagerName : 'KernelSU / Magisk'} →「模块」→「安装」\n'
            '2. 在「Download/Stride」目录中选择该 ZIP 文件刷入\n'
            '3. 先后刷入 Zygisk Next 与 LSPosed 后重启手机\n'
            '4. 在 LSPosed 中启用 Stride，勾选「系统框架」「Stride」与目标应用',
            style: const TextStyle(fontSize: 13, height: 1.5),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('稍后'),
            ),
            if (_envSummary.hasRootManager)
              FilledButton.icon(
                onPressed: () {
                  Navigator.pop(ctx);
                  StrideBridge.openRootManager();
                },
                icon: const Icon(Icons.launch_rounded, size: 17),
                label: Text('打开 ${_envSummary.rootManagerName}'),
              ),
          ],
        ),
      );
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('下载 ${mod.title} 失败：$e')),
        );
      }
    } finally {
      widget.moduleProgress.value =
          widget.moduleProgress.value.copyWith(isDownloading: false);
    }
  }

  Future<void> _loadAppInfo() async {
    final info = await StrideBridge.getAppInfo();
    if (!mounted) return;
    setState(() {
      _versionName = info['versionName'] ?? '2.4.2';
      _githubRepoUrl = info['repoUrl'] ?? 'https://github.com/Inkyiyo/Stride';
      _gitlabRepoUrl = info['gitlabRepoUrl'] ?? 'https://gitlab.com/inkyiyo/stride';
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

  void _showDownloadProgressDialog() {
    showDialog<void>(
      context: context,
      barrierDismissible: true,
      builder: (ctx) => ValueListenableBuilder<UpdateProgress>(
        valueListenable: widget.updateProgress,
        builder: (ctx, prog, _) {
          final cs = Theme.of(ctx).colorScheme;
          final doneMb = (prog.downloadedBytes / 1024 / 1024).toStringAsFixed(1);
          final totalMb = prog.totalBytes > 0
              ? (prog.totalBytes / 1024 / 1024).toStringAsFixed(1)
              : '--';
          return AlertDialog(
            icon: Icon(
              prog.percent >= 100 ? Icons.check_circle_rounded : Icons.downloading_rounded,
              color: prog.percent >= 100 ? Colors.green : cs.primary,
              size: 32,
            ),
            title: Text(prog.percent >= 100 ? '下载完成，正在调起安装' : '正在应用内下载更新'),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (prog.source.isNotEmpty || prog.assetName.isNotEmpty)
                  Text(
                    '来源：${prog.source} 源\n文件：${prog.assetName}',
                    style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant, height: 1.45),
                  ),
                const SizedBox(height: 14),
                ClipRRect(
                  borderRadius: BorderRadius.circular(8),
                  child: LinearProgressIndicator(
                    minHeight: 8,
                    value: prog.percent > 0 ? prog.percent / 100.0 : null,
                  ),
                ),
                const SizedBox(height: 8),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '$doneMb MB / $totalMb MB',
                      style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                    ),
                    Text(
                      '${prog.percent}%',
                      style: TextStyle(
                        fontSize: 13,
                        fontWeight: FontWeight.w800,
                        color: cs.primary,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  '可关闭此弹窗，下载将在后台继续并在完成后自动调起安装。',
                  style: TextStyle(fontSize: 11, color: cs.onSurfaceVariant),
                ),
              ],
            ),
            actions: [
              FilledButton.tonal(
                onPressed: () => Navigator.pop(ctx),
                child: const Text('关闭弹窗'),
              ),
            ],
          );
        },
      ),
    );
  }

  Future<void> _checkUpdate() async {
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
      final source = info['source']?.toString() ?? 'GitHub';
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
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                    decoration: BoxDecoration(
                      color: cs.primaryContainer.withValues(alpha: 0.55),
                      borderRadius: BorderRadius.circular(10),
                    ),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(Icons.bolt_rounded, size: 14, color: cs.primary),
                        const SizedBox(width: 4),
                        Text(
                          '已自动选择最快节点：$source 源',
                          style: TextStyle(
                            fontSize: 11.5,
                            fontWeight: FontWeight.w700,
                            color: cs.onPrimaryContainer,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 8),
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
                label: const Text('应用内下载更新'),
              ),
          ],
        ),
      );

      if (hasUpdate && startDownload == true && downloadUrl.isNotEmpty) {
        widget.updateProgress.value = UpdateProgress(
          isDownloading: true,
          downloadedBytes: 0,
          totalBytes: sizeBytes,
          percent: 0,
          source: source,
          assetName: assetName,
        );
        if (mounted) _showDownloadProgressDialog();
        try {
          await StrideBridge.downloadAndInstallUpdate(downloadUrl);
        } catch (e) {
          if (mounted) {
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(content: Text('下载失败：$e')),
            );
          }
        } finally {
          widget.updateProgress.value =
              widget.updateProgress.value.copyWith(isDownloading: false);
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
                  value: widget.rootStatus.xposedActive
                      ? (widget.rootStatus.worldReadablePrefs ? '已激活 · 跨进程就绪' : '已激活')
                      : '未激活',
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
                  '模拟运行时自动持有前台定位通知 + CPU 唤醒锁 (Partial WakeLock)，建议同时开启「忽略电池优化」和「完全后台行为」。',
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
                subtitle: const Text('支持隐藏 Mock 标记并向目标 App 注入模拟步频（静止可合成步数）', style: TextStyle(fontSize: 12)),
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

          // Root Module Auto-Matched Downloader Card (Zygisk Next + LSPosed)
          _GroupCard(
            title: 'ROOT 步频环境模块下载（Zygisk Next / LSPosed）',
            children: [
              // Auto-detected device environment summary strip
              Container(
                margin: const EdgeInsets.fromLTRB(14, 4, 14, 8),
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                decoration: BoxDecoration(
                  color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
                  borderRadius: BorderRadius.circular(14),
                ),
                child: Row(
                  children: [
                    Icon(Icons.memory_rounded, size: 18, color: cs.primary),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        _envSummary.androidRelease.isNotEmpty
                            ? '当前系统：Android ${_envSummary.androidRelease} (API ${_envSummary.sdkInt}) · ${_envSummary.abi} · ${_envSummary.rootManagerName}'
                            : '正在识别设备系统版本、架构与 Root 管理器...',
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w600,
                          color: cs.onSurface,
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 0, 14, 10),
                child: Text(
                  '模拟步频依赖 LSPosed 注入传感器事件。下方会自动按当前 Android 版本与架构匹配最新的 Zygisk Next 与 LSPosed 刷入包，下载至 Download/Stride/ 后在管理器内刷入重启即可。',
                  style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant, height: 1.45),
                ),
              ),

              if (_moduleError != null)
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 0, 14, 10),
                  child: Container(
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                      color: cs.errorContainer.withValues(alpha: 0.55),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Row(
                      children: [
                        Icon(Icons.error_outline_rounded, size: 18, color: cs.error),
                        const SizedBox(width: 8),
                        Expanded(
                          child: Text(
                            _moduleError!,
                            style: TextStyle(fontSize: 12, color: cs.onErrorContainer),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),

              // Active background module download banner
              ValueListenableBuilder<ModuleDownloadProgress>(
                valueListenable: widget.moduleProgress,
                builder: (_, prog, __) {
                  if (!prog.isDownloading) return const SizedBox.shrink();
                  return Padding(
                    padding: const EdgeInsets.fromLTRB(14, 0, 14, 10),
                    child: InkWell(
                      borderRadius: BorderRadius.circular(14),
                      onTap: _showModuleDownloadProgressDialog,
                      child: Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: cs.primaryContainer.withValues(alpha: 0.55),
                          borderRadius: BorderRadius.circular(14),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Icon(Icons.downloading_rounded, size: 18, color: cs.primary),
                                const SizedBox(width: 8),
                                Expanded(
                                  child: Text(
                                    '正在下载 ${prog.title} (${prog.percent}%) · 点击查看',
                                    style: TextStyle(
                                      fontSize: 12.5,
                                      fontWeight: FontWeight.w700,
                                      color: cs.onPrimaryContainer,
                                    ),
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 8),
                            ClipRRect(
                              borderRadius: BorderRadius.circular(6),
                              child: LinearProgressIndicator(
                                value: prog.percent > 0 ? prog.percent / 100.0 : null,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  );
                },
              ),

              if (_rootModules.isNotEmpty)
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 0, 14, 10),
                  child: Column(
                    children: _rootModules.map((mod) {
                      final savedPath = _downloadedModulePaths[mod.id];
                      final sizeMb = mod.sizeBytes > 0
                          ? '${(mod.sizeBytes / 1024 / 1024).toStringAsFixed(1)} MB'
                          : '';
                      return Container(
                        margin: const EdgeInsets.only(bottom: 8),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: cs.surface,
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.5)),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Container(
                                  width: 34,
                                  height: 34,
                                  decoration: BoxDecoration(
                                    color: (mod.id == 'zygisk_next'
                                            ? const Color(0xFF0D9488)
                                            : const Color(0xFF7C3AED))
                                        .withValues(alpha: 0.14),
                                    borderRadius: BorderRadius.circular(10),
                                  ),
                                  child: Icon(
                                    mod.id == 'zygisk_next'
                                        ? Icons.layers_rounded
                                        : Icons.extension_rounded,
                                    size: 18,
                                    color: mod.id == 'zygisk_next'
                                        ? const Color(0xFF0D9488)
                                        : const Color(0xFF7C3AED),
                                  ),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      Row(
                                        children: [
                                          Text(
                                            mod.title,
                                            style: const TextStyle(
                                              fontSize: 13.5,
                                              fontWeight: FontWeight.w700,
                                            ),
                                          ),
                                          const SizedBox(width: 6),
                                          _MiniBadge(text: mod.tagName, color: cs.primary),
                                          if (sizeMb.isNotEmpty) ...[
                                            const SizedBox(width: 5),
                                            Text(
                                              sizeMb,
                                              style: TextStyle(
                                                fontSize: 11,
                                                color: cs.onSurfaceVariant,
                                              ),
                                            ),
                                          ],
                                        ],
                                      ),
                                      const SizedBox(height: 2),
                                      Text(
                                        mod.fileName,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: TextStyle(
                                          fontSize: 11,
                                          color: cs.onSurfaceVariant,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                                const SizedBox(width: 6),
                                FilledButton.tonalIcon(
                                  onPressed: () => _downloadRootModule(mod),
                                  icon: Icon(
                                    savedPath != null
                                        ? Icons.check_circle_rounded
                                        : Icons.download_rounded,
                                    size: 16,
                                    color: savedPath != null ? Colors.green : null,
                                  ),
                                  label: Text(savedPath != null ? '已下载' : '下载'),
                                  style: FilledButton.styleFrom(
                                    visualDensity: VisualDensity.compact,
                                    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 6),
                            Text(
                              savedPath != null ? '已保存至：$savedPath' : mod.matchReason,
                              style: TextStyle(
                                fontSize: 11,
                                color: savedPath != null ? Colors.green.shade700 : cs.primary,
                              ),
                            ),
                          ],
                        ),
                      );
                    }).toList(),
                  ),
                ),

              Padding(
                padding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
                child: Wrap(
                  spacing: 10,
                  runSpacing: 8,
                  children: [
                    FilledButton.icon(
                      onPressed: _loadingModules ? null : _fetchMatchedRootModules,
                      icon: _loadingModules
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white),
                            )
                          : const Icon(Icons.auto_fix_high_rounded, size: 18),
                      label: Text(
                        _loadingModules
                            ? '正在获取系统匹配版本...'
                            : (_rootModules.isEmpty ? '获取匹配模块版本' : '重新检查最新版本'),
                      ),
                    ),
                    if (_envSummary.hasRootManager)
                      OutlinedButton.icon(
                        onPressed: () => StrideBridge.openRootManager(),
                        icon: const Icon(Icons.launch_rounded, size: 17),
                        label: Text('打开 ${_envSummary.rootManagerName}'),
                      ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Redesigned Modern About & Dual-Mirror (GitHub + GitLab) Updater Card
          _GroupCard(
            title: '关于项目与双源在线更新',
            children: [
              // App Identity Banner
              Container(
                margin: const EdgeInsets.fromLTRB(14, 4, 14, 10),
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: [
                      cs.primaryContainer.withValues(alpha: 0.72),
                      cs.secondaryContainer.withValues(alpha: 0.45),
                    ],
                  ),
                  borderRadius: BorderRadius.circular(16),
                ),
                child: Row(
                  children: [
                    Container(
                      width: 46,
                      height: 46,
                      decoration: BoxDecoration(
                        color: cs.primary,
                        borderRadius: BorderRadius.circular(14),
                      ),
                      child: Icon(Icons.explore_rounded, color: cs.onPrimary, size: 26),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              const Text(
                                'Stride',
                                style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800),
                              ),
                              const SizedBox(width: 8),
                              _MiniBadge(text: 'v$_versionName', color: cs.primary),
                              const SizedBox(width: 5),
                              _MiniBadge(text: _deviceAbi, color: cs.secondary),
                            ],
                          ),
                          const SizedBox(height: 4),
                          Text(
                            '开源模拟位置、路线仿真与步频模拟工具',
                            style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),

              // Repository Links (GitHub + GitLab)
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 14),
                child: Column(
                  children: [
                    _RepoLinkTile(
                      badge: 'GH',
                      badgeColor: const Color(0xFF24292F),
                      title: 'GitHub 开源主仓库',
                      url: _githubRepoUrl,
                      onOpen: () => StrideBridge.openUrl(_githubRepoUrl),
                      onCopy: () async {
                        await Clipboard.setData(ClipboardData(text: _githubRepoUrl));
                        if (!context.mounted) return;
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(content: Text('已复制 GitHub 仓库地址')),
                        );
                      },
                    ),
                    const SizedBox(height: 8),
                    _RepoLinkTile(
                      badge: 'GL',
                      badgeColor: const Color(0xFFFC6D26),
                      title: 'GitLab 镜像仓库（国内优选）',
                      url: _gitlabRepoUrl,
                      onOpen: () => StrideBridge.openUrl(_gitlabRepoUrl),
                      onCopy: () async {
                        await Clipboard.setData(ClipboardData(text: _gitlabRepoUrl));
                        if (!context.mounted) return;
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(content: Text('已复制 GitLab 镜像地址')),
                        );
                      },
                    ),
                  ],
                ),
              ),

              const SizedBox(height: 10),

              // Live background download banner (tap to reopen progress dialog)
              ValueListenableBuilder<UpdateProgress>(
                valueListenable: widget.updateProgress,
                builder: (_, prog, __) {
                  if (!prog.isDownloading) {
                    return Padding(
                      padding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
                      child: SizedBox(
                        width: double.infinity,
                        child: FilledButton.icon(
                          onPressed: _checkingUpdate ? null : _checkUpdate,
                          icon: _checkingUpdate
                              ? const SizedBox(
                                  width: 16,
                                  height: 16,
                                  child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white),
                                )
                              : const Icon(Icons.system_update_rounded, size: 18),
                          label: Text(
                            _checkingUpdate ? '正在测速检测 GitHub / GitLab...' : '检查更新（自动选择最快源）',
                          ),
                        ),
                      ),
                    );
                  }
                  return Padding(
                    padding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
                    child: InkWell(
                      borderRadius: BorderRadius.circular(14),
                      onTap: _showDownloadProgressDialog,
                      child: Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: cs.primaryContainer.withValues(alpha: 0.55),
                          borderRadius: BorderRadius.circular(14),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Icon(Icons.downloading_rounded, size: 18, color: cs.primary),
                                const SizedBox(width: 8),
                                Expanded(
                                  child: Text(
                                    '正在后台下载 (${prog.source} 源) ${prog.percent}% · 点击查看',
                                    style: TextStyle(
                                      fontSize: 12.5,
                                      fontWeight: FontWeight.w700,
                                      color: cs.onPrimaryContainer,
                                    ),
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 8),
                            ClipRRect(
                              borderRadius: BorderRadius.circular(6),
                              child: LinearProgressIndicator(
                                value: prog.percent > 0 ? prog.percent / 100.0 : null,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  );
                },
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Appearance Card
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

class _MiniBadge extends StatelessWidget {
  final String text;
  final Color color;

  const _MiniBadge({required this.text, required this.color});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(8),
      ),
      child: Text(
        text,
        style: TextStyle(fontSize: 10.5, fontWeight: FontWeight.w700, color: color),
      ),
    );
  }
}

class _RepoLinkTile extends StatelessWidget {
  final String badge;
  final Color badgeColor;
  final String title;
  final String url;
  final VoidCallback onOpen;
  final VoidCallback onCopy;

  const _RepoLinkTile({
    required this.badge,
    required this.badgeColor,
    required this.title,
    required this.url,
    required this.onOpen,
    required this.onCopy,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Material(
      color: cs.surface,
      borderRadius: BorderRadius.circular(14),
      child: InkWell(
        borderRadius: BorderRadius.circular(14),
        onTap: onOpen,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
          ),
          child: Row(
            children: [
              Container(
                width: 34,
                height: 34,
                alignment: Alignment.center,
                decoration: BoxDecoration(
                  color: badgeColor,
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Text(
                  badge,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 12,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w700)),
                    Text(
                      url.replaceFirst('https://', ''),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 11.5, color: cs.primary),
                    ),
                  ],
                ),
              ),
              IconButton(
                tooltip: '复制链接',
                visualDensity: VisualDensity.compact,
                icon: const Icon(Icons.copy_rounded, size: 17),
                onPressed: onCopy,
              ),
              Icon(Icons.open_in_new_rounded, size: 16, color: cs.onSurfaceVariant),
            ],
          ),
        ),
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
