import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';
import 'glass_widgets.dart';
import 'stride_glyphs.dart';

class SettingsPage extends StatefulWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final bool batteryWhitelisted;
  final ValueNotifier<UpdateProgress> updateProgress;
  final ValueNotifier<ModuleDownloadProgress> moduleProgress;
  final ThemeMode themeMode;
  final Color seedColor;
  final ColorStyle colorStyle;
  final LiquidGlassQuality? liquidGlass;
  final ValueChanged<SimConfig> onConfigChanged;
  final Future<RootStatus> Function() onRefreshRoot;
  final VoidCallback onRefreshBattery;
  final ValueChanged<ThemeMode> onThemeModeChanged;
  final ValueChanged<Color> onSeedColorChanged;
  final ValueChanged<ColorStyle> onColorStyleChanged;
  final ValueChanged<LiquidGlassQuality?> onLiquidGlassChanged;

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
    required this.colorStyle,
    required this.liquidGlass,
    required this.onConfigChanged,
    required this.onRefreshRoot,
    required this.onRefreshBattery,
    required this.onThemeModeChanged,
    required this.onSeedColorChanged,
    required this.onColorStyleChanged,
    required this.onLiquidGlassChanged,
  });

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  static const List<Color> _accentColors = [
    Color(0xFF007AFF), // Prism Blue
    Color(0xFF0D9488), // Teal
    Color(0xFF7C3AED), // Violet
    Color(0xFF059669), // Emerald
    Color(0xFFEA580C), // Orange
    Color(0xFFDB2777), // Rose
  ];

  static final _noChange = Listenable.merge(const []);
  final ValueNotifier<bool> _barLoading = ValueNotifier<bool>(false);

  String _logPreview = '';
  bool _loadingLogs = false;
  String _versionName = '2.4.3';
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

  @override
  void dispose() {
    _barLoading.dispose();
    super.dispose();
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
    _barLoading.value = true;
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
        _moduleError = e
            .toString()
            .replaceFirst('PlatformException(MODULE_ERR, ', '')
            .replaceFirst(', null, null)', '');
      });
    } finally {
      _barLoading.value = false;
    }
  }

  void _showModuleDownloadProgressDialog() {
    showFloatingDialog<void>(
      context: context,
      child: ValueListenableBuilder<ModuleDownloadProgress>(
        valueListenable: widget.moduleProgress,
        builder: (ctx, prog, _) {
          final cs = ctx.colorScheme;
          final doneMb =
              (prog.downloadedBytes / 1024 / 1024).toStringAsFixed(2);
          final totalMb = prog.totalBytes > 0
              ? (prog.totalBytes / 1024 / 1024).toStringAsFixed(2)
              : '--';
          return AlertDialog(
            title: prog.percent >= 100
                ? '${prog.title} 下载完成'
                : '正在下载 ${prog.title}',
            actions: [
              TextButton(
                onPressed: () => Navigator.of(ctx).pop(),
                child: const Text('关闭弹窗'),
              ),
            ],
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '文件：${prog.fileName}\n目录：Download/Stride/',
                  style: AppTextStyle.caption1
                      .of(ctx)
                      .copyWith(color: cs.onSurfaceVariant, height: 1.45),
                ),
                const SizedBox(height: 14),
                LinearProgressIndicator(
                  minHeight: 7,
                  value: prog.percent > 0 ? prog.percent / 100.0 : null,
                ),
                const SizedBox(height: 8),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '$doneMb MB / $totalMb MB',
                      style: AppTextStyle.caption1
                          .of(ctx)
                          .copyWith(color: cs.onSurfaceVariant),
                    ),
                    Text(
                      '${prog.percent}%',
                      style: AppTextStyle.footnote
                          .of(ctx, emphasized: true)
                          .copyWith(color: cs.primary),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  '可关闭此弹窗，下载将在后台继续并在完成后提示刷入。',
                  style: AppTextStyle.caption2
                      .of(ctx)
                      .copyWith(color: cs.onSurfaceVariant),
                ),
              ],
            ),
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
      await showFloatingDialog<void>(
        context: context,
        child: AlertDialog(
          title: '${mod.title} 已下载',
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('稍后'),
            ),
            if (_envSummary.hasRootManager)
              TextButton(
                onPressed: () {
                  Navigator.of(context).pop();
                  StrideBridge.openRootManager();
                },
                child: Text('打开 ${_envSummary.rootManagerName}'),
              ),
          ],
          child: Text(
            '刷入包已保存到系统公共下载目录：\n$savedPath\n\n'
            '刷入步骤：\n'
            '1. 打开 ${_envSummary.hasRootManager ? _envSummary.rootManagerName : 'KernelSU / Magisk'} →「模块」→「安装」\n'
            '2. 在「Download/Stride」目录中选择该 ZIP 文件刷入\n'
            '3. 先后刷入 Zygisk Next 与 LSPosed 后重启手机\n'
            '4. 在 LSPosed 中启用 Stride，勾选「系统框架」「Stride」与目标应用',
            style: AppTextStyle.footnote.of(context).copyWith(height: 1.5),
          ),
        ),
      );
    } catch (e) {
      if (mounted) {
        showStrideBanner(
          context,
          '下载 ${mod.title} 失败：$e',
          level: BannerLevel.error,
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
      _versionName = info['versionName'] ?? '2.4.3';
      _githubRepoUrl = info['repoUrl'] ?? 'https://github.com/Inkyiyo/Stride';
      _gitlabRepoUrl =
          info['gitlabRepoUrl'] ?? 'https://gitlab.com/inkyiyo/stride';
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
      await showFloatingDialog<void>(
        context: context,
        child: AlertDialog(
          title: '未检测到 Root 权限',
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('知道了'),
            ),
          ],
          child: Text(
            status.hasSu
                ? '检测到设备存在 su 文件，但 Stride 未获得 Root 授权（uid=0）。\n\n请在 Magisk / KernelSU 中为 Stride 授予超级用户权限后再开启 ROOT 模式。'
                : '当前设备未 Root，无法启用 ROOT / LSPosed 模式及步频传感器注入。\n\n你可以继续使用免 Root 的「NOROOT 模拟位置」模式。',
            style: AppTextStyle.footnote.of(context).copyWith(height: 1.5),
          ),
        ),
      );
      return;
    }
    widget.onConfigChanged(widget.config.copyWith(runMode: RunModeType.root));
  }

  void _showDownloadProgressDialog() {
    showFloatingDialog<void>(
      context: context,
      child: ValueListenableBuilder<UpdateProgress>(
        valueListenable: widget.updateProgress,
        builder: (ctx, prog, _) {
          final cs = ctx.colorScheme;
          final doneMb =
              (prog.downloadedBytes / 1024 / 1024).toStringAsFixed(1);
          final totalMb = prog.totalBytes > 0
              ? (prog.totalBytes / 1024 / 1024).toStringAsFixed(1)
              : '--';
          return AlertDialog(
            title: prog.percent >= 100 ? '下载完成，正在调起安装' : '正在应用内下载更新',
            actions: [
              TextButton(
                onPressed: () => Navigator.of(ctx).pop(),
                child: const Text('关闭弹窗'),
              ),
            ],
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (prog.source.isNotEmpty || prog.assetName.isNotEmpty)
                  Text(
                    '来源：${prog.source} 源\n文件：${prog.assetName}',
                    style: AppTextStyle.caption1
                        .of(ctx)
                        .copyWith(color: cs.onSurfaceVariant, height: 1.45),
                  ),
                const SizedBox(height: 14),
                LinearProgressIndicator(
                  minHeight: 7,
                  value: prog.percent > 0 ? prog.percent / 100.0 : null,
                ),
                const SizedBox(height: 8),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '$doneMb MB / $totalMb MB',
                      style: AppTextStyle.caption1
                          .of(ctx)
                          .copyWith(color: cs.onSurfaceVariant),
                    ),
                    Text(
                      '${prog.percent}%',
                      style: AppTextStyle.footnote
                          .of(ctx, emphasized: true)
                          .copyWith(color: cs.primary),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  '可关闭此弹窗，下载将在后台继续并在完成后自动调起安装。',
                  style: AppTextStyle.caption2
                      .of(ctx)
                      .copyWith(color: cs.onSurfaceVariant),
                ),
              ],
            ),
          );
        },
      ),
    );
  }

  Future<void> _checkUpdate() async {
    setState(() => _checkingUpdate = true);
    _barLoading.value = true;
    try {
      final info = await StrideBridge.checkGithubUpdate();
      if (!mounted) return;
      setState(() => _checkingUpdate = false);
      _barLoading.value = false;

      final hasUpdate = (info['hasUpdate'] as bool?) ?? false;
      final latestTag = info['latestTag']?.toString() ?? '';
      final releaseNotes = info['releaseNotes']?.toString() ?? '';
      final assetName = info['assetName']?.toString() ?? '';
      final downloadUrl = info['downloadUrl']?.toString() ?? '';
      final source = info['source']?.toString() ?? 'GitHub';
      final sizeBytes = (info['assetSizeBytes'] as num?)?.toInt() ?? 0;
      final sizeMb = sizeBytes > 0
          ? '${(sizeBytes / 1024 / 1024).toStringAsFixed(1)} MB'
          : '';

      final cs = context.colorScheme;
      final startDownload = await showFloatingDialog<bool>(
        context: context,
        child: AlertDialog(
          title: hasUpdate ? '发现新版本 $latestTag' : '已是最新版本 ($latestTag)',
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(false),
              child: Text(hasUpdate ? '稍后' : '关闭'),
            ),
            if (hasUpdate && downloadUrl.isNotEmpty)
              TextButton(
                onPressed: () => Navigator.of(context).pop(true),
                child: const Text('应用内下载更新'),
              ),
          ],
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxHeight: 340),
            child: SingleChildScrollView(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  PrismBadge(
                    text: '已自动选择最快节点：$source 源',
                    color: cs.primary,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    hasUpdate
                        ? '当前 v$_versionName → 最新 $latestTag\n匹配架构 ($_deviceAbi)：${assetName.isNotEmpty ? assetName : '未找到对应架构包'} ${sizeMb.isNotEmpty ? '($sizeMb)' : ''}'
                        : '当前版本 v$_versionName 已是最新（设备架构 $_deviceAbi）',
                    style: AppTextStyle.caption1
                        .of(context)
                        .copyWith(color: cs.onSurfaceVariant, height: 1.45),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    '更新公告',
                    style: AppTextStyle.footnote
                        .of(context, emphasized: true)
                        .copyWith(color: cs.primary),
                  ),
                  const SizedBox(height: 6),
                  DecoratedBox(
                    decoration: ShapeDecoration(
                      color: SurfaceLevel.inset.colorOf(cs),
                      shape: AppShape.sm,
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(10),
                      child: Text(
                        releaseNotes.isNotEmpty ? releaseNotes : '暂无更新公告',
                        style: AppTextStyle.caption1
                            .of(context)
                            .copyWith(height: 1.5),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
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
            showStrideBanner(
              context,
              '下载失败：$e',
              level: BannerLevel.error,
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
      _barLoading.value = false;
      showStrideBanner(context, '检查更新失败：$e', level: BannerLevel.error);
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;

    return PrismScaffold(
      bar: ScaffoldBar(
        isCompact: false,
        listenable: _noChange,
        loading: _barLoading,
        builder: (ctx) => const AppBar(
          title: Text('设置与环境'),
        ),
      ),
      body: SectionsView(
        children: [
          // 2x2 Status Overview Grid (FlClash Dashboard style)
          Row(
            children: [
              Expanded(
                child: _StatusTile(
                  glyph: StrideGlyphs.shield,
                  label: '运行模式',
                  value: widget.config.runMode == RunModeType.root
                      ? 'ROOT / LSPosed'
                      : 'NOROOT 模式',
                  highlight: widget.config.runMode == RunModeType.root,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  glyph: StrideGlyphs.settings,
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
                  glyph: StrideGlyphs.layers,
                  label: 'LSPosed 模块',
                  value: widget.rootStatus.xposedActive
                      ? (widget.rootStatus.worldReadablePrefs
                          ? '已激活 · 跨进程就绪'
                          : '已激活')
                      : '未激活',
                  highlight: widget.rootStatus.xposedActive,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _StatusTile(
                  glyph: StrideGlyphs.bolt,
                  label: '后台保活白名单',
                  value: widget.batteryWhitelisted ? '已开启保护' : '未加入白名单',
                  highlight: widget.batteryWhitelisted,
                ),
              ),
            ],
          ),

          // FlClash Prism UI Appearance Customization
          generateSection(
            title: '外观与 Prism UI 液态玻璃',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('明暗外观', style: context.listCaptionStyle),
                    const SizedBox(height: 6),
                    SegmentedControl<ThemeMode>(
                      segments: const [
                        (ThemeMode.system, '跟随系统'),
                        (ThemeMode.light, '浅色'),
                        (ThemeMode.dark, '深色'),
                      ],
                      value: widget.themeMode,
                      onChanged: widget.onThemeModeChanged,
                    ),
                    const SizedBox(height: 14),
                    Text('Prism 配色风格', style: context.listCaptionStyle),
                    const SizedBox(height: 6),
                    SegmentedControl<ColorStyle>(
                      segments: const [
                        (ColorStyle.vivid, '鲜明'),
                        (ColorStyle.tinted, '微染'),
                        (ColorStyle.soft, '柔和'),
                        (ColorStyle.monochrome, '单色'),
                      ],
                      value: widget.colorStyle,
                      onChanged: widget.onColorStyleChanged,
                    ),
                    const SizedBox(height: 14),
                    Text('液态玻璃渲染质量', style: context.listCaptionStyle),
                    const SizedBox(height: 6),
                    SegmentedControl<LiquidGlassQuality?>(
                      segments: const [
                        (null, '关闭'),
                        (LiquidGlassQuality.standard, '标准'),
                        (LiquidGlassQuality.ultra, '超清'),
                      ],
                      value: widget.liquidGlass,
                      onChanged: widget.onLiquidGlassChanged,
                    ),
                    const SizedBox(height: 14),
                    Text('主题种子色', style: context.listCaptionStyle),
                    const SizedBox(height: 10),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: _accentColors.map((c) {
                        final selected =
                            c.toARGB32() == widget.seedColor.toARGB32();
                        return PressRegion(
                          onTap: () => widget.onSeedColorChanged(c),
                          child: DecoratedBox(
                            decoration: ShapeDecoration(
                              color: c,
                              shape: CircleBorder(
                                side: selected
                                    ? BorderSide(color: cs.onSurface, width: 3)
                                    : BorderSide.none,
                              ),
                            ),
                            child: SizedBox.square(
                              dimension: 34,
                              child: selected
                                  ? const Center(
                                      child: GlyphIcon(
                                        Glyphs.check,
                                        size: 18,
                                        fill: 1,
                                        color: Color(0xFFFFFFFF),
                                      ),
                                    )
                                  : null,
                            ),
                          ),
                        );
                      }).toList(),
                    ),
                  ],
                ),
              ),
            ],
          ),

          // Background Keep-Alive Section
          generateSection(
            title: '后台保活与防杀保护',
            items: [
              Card(
                inert: true,
                child: ListRow(
                  leading: GlyphIcon(
                    StrideGlyphs.bolt,
                    fill: 1,
                    color: widget.batteryWhitelisted ? cs.success : cs.warning,
                  ),
                  title: Text(
                    widget.batteryWhitelisted
                        ? '已忽略电池优化（后台保活就绪）'
                        : '建议加入系统电池优化白名单',
                  ),
                  subtitle: const Text(
                    '模拟运行时自动持有前台定位通知 + CPU 唤醒锁，建议同时开启「忽略电池优化」和「完全后台行为」。',
                  ),
                ),
              ),
              Card(
                inert: true,
                padding: const EdgeInsets.fromLTRB(14, 10, 14, 12),
                child: Wrap(
                  spacing: 10,
                  runSpacing: 8,
                  children: [
                    FilledButton.icon(
                      onPressed: () async {
                        await StrideBridge.requestIgnoreBatteryOptimizations();
                        await Future.delayed(const Duration(milliseconds: 500));
                        widget.onRefreshBattery();
                      },
                      icon: GlyphIcon(
                        StrideGlyphs.bolt,
                        size: 16,
                        color: cs.onPrimary,
                      ),
                      label: Text(
                        widget.batteryWhitelisted ? '白名单已开' : '忽略电池优化',
                      ),
                    ),
                    OutlinedButton.icon(
                      onPressed: () => StrideBridge.openAppDetails(),
                      icon: GlyphIcon(
                        StrideGlyphs.settings,
                        size: 16,
                        color: cs.primary,
                      ),
                      label: const Text('完全后台行为'),
                    ),
                  ],
                ),
              ),
            ],
          ),

          // Run Mode Section
          generateSection(
            title: '定位运行模式',
            items: [
              Card(
                onPressed: () => widget.onConfigChanged(
                  widget.config.copyWith(runMode: RunModeType.noroot),
                ),
                child: ListRow(
                  leading: SelectionCheck(
                    visible: widget.config.runMode == RunModeType.noroot,
                  ),
                  title: const Text('NOROOT 模拟位置'),
                  subtitle: const Text('免 Root，通过开发者选项模拟位置 API 注入'),
                ),
              ),
              Card(
                onPressed: _handleSelectRootMode,
                child: ListRow(
                  leading: SelectionCheck(
                    visible: widget.config.runMode == RunModeType.root,
                  ),
                  title: const Text('ROOT / LSPosed 模式'),
                  subtitle: const Text('支持隐藏 Mock 标记并向目标 App 注入模拟步频与朝向'),
                ),
              ),
              Card(
                inert: true,
                padding: const EdgeInsets.fromLTRB(14, 10, 14, 12),
                child: Wrap(
                  spacing: 10,
                  runSpacing: 8,
                  children: [
                    FilledButton.icon(
                      onPressed: widget.onRefreshRoot,
                      icon: GlyphIcon(
                        StrideGlyphs.refresh,
                        size: 16,
                        color: cs.onPrimary,
                      ),
                      label: const Text('检测 Root'),
                    ),
                    OutlinedButton.icon(
                      onPressed: () => StrideBridge.openDeveloperOptions(),
                      icon: GlyphIcon(
                        StrideGlyphs.externalLink,
                        size: 16,
                        color: cs.primary,
                      ),
                      label: const Text('开发者选项'),
                    ),
                  ],
                ),
              ),
            ],
          ),

          // Root Module Downloader Section
          generateSection(
            title: 'ROOT 步频环境模块下载（Zygisk Next / LSPosed）',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    DecoratedBox(
                      decoration: ShapeDecoration(
                        color: SurfaceLevel.inset.colorOf(cs),
                        shape: AppShape.sm,
                      ),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 12,
                          vertical: 9,
                        ),
                        child: Row(
                          children: [
                            GlyphIcon(
                              StrideGlyphs.shield,
                              size: 17,
                              color: cs.primary,
                            ),
                            const SizedBox(width: 8),
                            Expanded(
                              child: Text(
                                _envSummary.androidRelease.isNotEmpty
                                    ? '当前系统：Android ${_envSummary.androidRelease} (API ${_envSummary.sdkInt}) · ${_envSummary.abi} · ${_envSummary.rootManagerName}'
                                    : '正在识别设备系统版本、架构与 Root 管理器...',
                                style: AppTextStyle.caption1
                                    .of(context, emphasized: true),
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      '模拟步频依赖 LSPosed 注入传感器事件。下方会自动按当前 Android 版本与架构匹配最新的 Zygisk Next 与 LSPosed 刷入包，下载至 Download/Stride/ 后在管理器内刷入重启即可。',
                      style: AppTextStyle.caption1
                          .of(context)
                          .copyWith(color: cs.onSurfaceVariant, height: 1.45),
                    ),
                    if (_moduleError != null) ...[
                      const SizedBox(height: 10),
                      DecoratedBox(
                        decoration: ShapeDecoration(
                          color: cs.errorContainer.withValues(alpha: 0.65),
                          shape: AppShape.sm,
                        ),
                        child: Padding(
                          padding: const EdgeInsets.all(10),
                          child: Text(
                            _moduleError!,
                            style: AppTextStyle.caption1
                                .of(context)
                                .copyWith(color: cs.onErrorContainer),
                          ),
                        ),
                      ),
                    ],
                    ValueListenableBuilder<ModuleDownloadProgress>(
                      valueListenable: widget.moduleProgress,
                      builder: (_, prog, __) {
                        if (!prog.isDownloading) return const SizedBox.shrink();
                        return Padding(
                          padding: const EdgeInsets.only(top: 10),
                          child: PressRegion(
                            onTap: _showModuleDownloadProgressDialog,
                            child: DecoratedBox(
                              decoration: ShapeDecoration(
                                color:
                                    cs.primaryContainer.withValues(alpha: 0.65),
                                shape: AppShape.sm,
                              ),
                              child: Padding(
                                padding: const EdgeInsets.all(12),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      '正在下载 ${prog.title} (${prog.percent}%) · 点击查看',
                                      style: AppTextStyle.caption1
                                          .of(context, emphasized: true)
                                          .copyWith(
                                            color: cs.onPrimaryContainer,
                                          ),
                                    ),
                                    const SizedBox(height: 8),
                                    LinearProgressIndicator(
                                      minHeight: 6,
                                      value: prog.percent > 0
                                          ? prog.percent / 100.0
                                          : null,
                                    ),
                                  ],
                                ),
                              ),
                            ),
                          ),
                        );
                      },
                    ),
                    if (_rootModules.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      ..._rootModules.map((mod) {
                        final savedPath = _downloadedModulePaths[mod.id];
                        final sizeMb = mod.sizeBytes > 0
                            ? '${(mod.sizeBytes / 1024 / 1024).toStringAsFixed(1)} MB'
                            : '';
                        return Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: DecoratedBox(
                            decoration: ShapeDecoration(
                              color: SurfaceLevel.block.colorOf(cs),
                              shape: AppShape.md,
                            ),
                            child: Padding(
                              padding: const EdgeInsets.all(12),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    children: [
                                      Expanded(
                                        child: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            Row(
                                              children: [
                                                Text(
                                                  mod.title,
                                                  style: AppTextStyle
                                                      .subheadline
                                                      .of(
                                                        context,
                                                        emphasized: true,
                                                      ),
                                                ),
                                                const SizedBox(width: 6),
                                                PrismBadge(
                                                  text: mod.tagName,
                                                  color: cs.primary,
                                                ),
                                                if (sizeMb.isNotEmpty) ...[
                                                  const SizedBox(width: 6),
                                                  Text(
                                                    sizeMb,
                                                    style: AppTextStyle.caption2
                                                        .of(context)
                                                        .copyWith(
                                                          color: cs
                                                              .onSurfaceVariant,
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
                                              style: AppTextStyle.caption2
                                                  .of(context)
                                                  .copyWith(
                                                    color: cs.onSurfaceVariant,
                                                  ),
                                            ),
                                          ],
                                        ),
                                      ),
                                      const SizedBox(width: 8),
                                      FilledButton.icon(
                                        onPressed: () =>
                                            _downloadRootModule(mod),
                                        style: ButtonStyle.from(
                                          padding: const EdgeInsets.symmetric(
                                            horizontal: 12,
                                            vertical: 6,
                                          ),
                                        ),
                                        icon: GlyphIcon(
                                          savedPath != null
                                              ? Glyphs.check
                                              : StrideGlyphs.download,
                                          size: 15,
                                          color: cs.onPrimary,
                                        ),
                                        label: Text(
                                          savedPath != null ? '已下载' : '下载',
                                        ),
                                      ),
                                    ],
                                  ),
                                  const SizedBox(height: 6),
                                  Text(
                                    savedPath != null
                                        ? '已保存至：$savedPath'
                                        : mod.matchReason,
                                    style: AppTextStyle.caption2
                                        .of(context)
                                        .copyWith(
                                          color: savedPath != null
                                              ? cs.success
                                              : cs.primary,
                                        ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        );
                      }),
                    ],
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 10,
                      runSpacing: 8,
                      children: [
                        FilledButton.icon(
                          onPressed: _loadingModules
                              ? null
                              : _fetchMatchedRootModules,
                          icon: _loadingModules
                              ? const ActivityIndicator(size: 15)
                              : GlyphIcon(
                                  StrideGlyphs.download,
                                  size: 16,
                                  color: cs.onPrimary,
                                ),
                          label: Text(
                            _loadingModules
                                ? '正在获取系统匹配版本...'
                                : (_rootModules.isEmpty
                                    ? '获取匹配模块版本'
                                    : '重新检查最新版本'),
                          ),
                        ),
                        if (_envSummary.hasRootManager)
                          OutlinedButton.icon(
                            onPressed: () => StrideBridge.openRootManager(),
                            icon: GlyphIcon(
                              StrideGlyphs.externalLink,
                              size: 16,
                              color: cs.primary,
                            ),
                            label: Text('打开 ${_envSummary.rootManagerName}'),
                          ),
                      ],
                    ),
                  ],
                ),
              ),
            ],
          ),

          // About & Dual-Mirror Updater Section
          generateSection(
            title: '关于项目与双源在线更新',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: Row(
                  children: [
                    DecoratedBox(
                      decoration: ShapeDecoration(
                        color: cs.primary,
                        shape: AppShape.md,
                      ),
                      child: SizedBox.square(
                        dimension: 46,
                        child: Center(
                          child: GlyphIcon(
                            StrideGlyphs.compass,
                            size: 25,
                            fill: 1,
                            color: cs.onPrimary,
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Text(
                                'Stride',
                                style: AppTextStyle.headline.of(context),
                              ),
                              const SizedBox(width: 8),
                              PrismBadge(
                                text: 'v$_versionName',
                                color: cs.primary,
                              ),
                              const SizedBox(width: 5),
                              PrismBadge(
                                text: _deviceAbi,
                                color: cs.secondary,
                              ),
                            ],
                          ),
                          const SizedBox(height: 3),
                          Text(
                            '开源模拟位置、路线仿真与步频模拟 · Prism UI 分支',
                            style: AppTextStyle.caption1
                                .of(context)
                                .copyWith(color: cs.onSurfaceVariant),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              Card(
                onPressed: () => StrideBridge.openUrl(_githubRepoUrl),
                child: ListRow(
                  leading: DecoratedBox(
                    decoration: const ShapeDecoration(
                      color: Color(0xFF24292F),
                      shape: AppShape.sm,
                    ),
                    child: const SizedBox.square(
                      dimension: 34,
                      child: Center(
                        child: Text(
                          'GH',
                          style: TextStyle(
                            color: Color(0xFFFFFFFF),
                            fontSize: 12,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                      ),
                    ),
                  ),
                  title: const Text('GitHub 开源主仓库'),
                  subtitle: Text(
                    _githubRepoUrl.replaceFirst('https://', ''),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  trailing: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      IconButton(
                        tooltip: '复制链接',
                        onPressed: () async {
                          await Clipboard.setData(
                            ClipboardData(text: _githubRepoUrl),
                          );
                          if (!context.mounted) return;
                          showStrideBanner(
                            context,
                            '已复制 GitHub 仓库地址',
                            level: BannerLevel.success,
                          );
                        },
                        icon: GlyphIcon(
                          Glyphs.copy,
                          size: 17,
                          color: cs.onSurfaceVariant,
                        ),
                      ),
                      GlyphIcon(
                        StrideGlyphs.externalLink,
                        size: 16,
                        color: cs.onSurfaceVariant,
                      ),
                    ],
                  ),
                ),
              ),
              Card(
                onPressed: () => StrideBridge.openUrl(_gitlabRepoUrl),
                child: ListRow(
                  leading: DecoratedBox(
                    decoration: const ShapeDecoration(
                      color: Color(0xFFFC6D26),
                      shape: AppShape.sm,
                    ),
                    child: const SizedBox.square(
                      dimension: 34,
                      child: Center(
                        child: Text(
                          'GL',
                          style: TextStyle(
                            color: Color(0xFFFFFFFF),
                            fontSize: 12,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                      ),
                    ),
                  ),
                  title: const Text('GitLab 镜像仓库（国内优选）'),
                  subtitle: Text(
                    _gitlabRepoUrl.replaceFirst('https://', ''),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  trailing: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      IconButton(
                        tooltip: '复制链接',
                        onPressed: () async {
                          await Clipboard.setData(
                            ClipboardData(text: _gitlabRepoUrl),
                          );
                          if (!context.mounted) return;
                          showStrideBanner(
                            context,
                            '已复制 GitLab 镜像地址',
                            level: BannerLevel.success,
                          );
                        },
                        icon: GlyphIcon(
                          Glyphs.copy,
                          size: 17,
                          color: cs.onSurfaceVariant,
                        ),
                      ),
                      GlyphIcon(
                        StrideGlyphs.externalLink,
                        size: 16,
                        color: cs.onSurfaceVariant,
                      ),
                    ],
                  ),
                ),
              ),
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: ValueListenableBuilder<UpdateProgress>(
                  valueListenable: widget.updateProgress,
                  builder: (_, prog, __) {
                    if (!prog.isDownloading) {
                      return SizedBox(
                        width: double.infinity,
                        child: FilledButton.icon(
                          onPressed: _checkingUpdate ? null : _checkUpdate,
                          icon: _checkingUpdate
                              ? const ActivityIndicator(size: 15)
                              : GlyphIcon(
                                  StrideGlyphs.download,
                                  size: 17,
                                  color: cs.onPrimary,
                                ),
                          label: Text(
                            _checkingUpdate
                                ? '正在测速检测 GitHub / GitLab...'
                                : '检查更新（自动选择最快源）',
                          ),
                        ),
                      );
                    }
                    return PressRegion(
                      onTap: _showDownloadProgressDialog,
                      child: DecoratedBox(
                        decoration: ShapeDecoration(
                          color: cs.primaryContainer.withValues(alpha: 0.6),
                          shape: AppShape.sm,
                        ),
                        child: Padding(
                          padding: const EdgeInsets.all(12),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                '正在后台下载 (${prog.source} 源) ${prog.percent}% · 点击查看',
                                style: AppTextStyle.caption1
                                    .of(context, emphasized: true)
                                    .copyWith(color: cs.onPrimaryContainer),
                              ),
                              const SizedBox(height: 8),
                              LinearProgressIndicator(
                                minHeight: 6,
                                value: prog.percent > 0
                                    ? prog.percent / 100.0
                                    : null,
                              ),
                            ],
                          ),
                        ),
                      ),
                    );
                  },
                ),
              ),
            ],
          ),

          // Advanced GPS & Cadence Section
          generateSection(
            title: '高级 GPS 与步频设置',
            items: [
              Card(
                inert: true,
                child: ListRow(
                  leading: GlyphIcon(StrideGlyphs.run, color: cs.primary),
                  title: const Text('步频随模拟速度自动联动'),
                  subtitle: const Text('速度变快时步频同步升高，更贴近真实跑姿'),
                  trailing: Switch(
                    value: widget.config.linkCadenceToSpeed,
                    onChanged: (v) => widget.onConfigChanged(
                      widget.config.copyWith(linkCadenceToSpeed: v),
                    ),
                  ),
                ),
              ),
              Card(
                inert: true,
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 10),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text('位置刷新间隔', style: context.listTitleStyle),
                        Text(
                          '${widget.config.updateIntervalMs} ms',
                          style: context.listValueStyle,
                        ),
                      ],
                    ),
                    Slider(
                      min: 200,
                      max: 2000,
                      divisions: 18,
                      value: widget.config.updateIntervalMs
                          .toDouble()
                          .clamp(200, 2000),
                      onChanged: (v) => widget.onConfigChanged(
                        widget.config.copyWith(updateIntervalMs: v.round()),
                      ),
                    ),
                  ],
                ),
              ),
              Card(
                inert: true,
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 10),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text('模拟海拔高度', style: context.listTitleStyle),
                        Text(
                          '${widget.config.altitudeMeters.round()} m',
                          style: context.listValueStyle,
                        ),
                      ],
                    ),
                    Slider(
                      min: 0,
                      max: 2000,
                      divisions: 40,
                      value: widget.config.altitudeMeters.clamp(0, 2000),
                      onChanged: (v) => widget.onConfigChanged(
                        widget.config.copyWith(altitudeMeters: v),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),

          // Logs & Diagnostics Section
          generateSection(
            title: '运行日志与排查导出',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        FilledButton.icon(
                          onPressed: () async {
                            final ok = await StrideBridge.exportLogs();
                            if (!context.mounted) return;
                            showStrideBanner(
                              context,
                              ok ? '日志已导出保存' : '已取消导出',
                              level: ok ? BannerLevel.success : BannerLevel.info,
                            );
                          },
                          icon: GlyphIcon(
                            StrideGlyphs.download,
                            size: 16,
                            color: cs.onPrimary,
                          ),
                          label: const Text('导出日志'),
                        ),
                        OutlinedButton.icon(
                          onPressed: () async {
                            await _loadLogs();
                            if (_logPreview.isNotEmpty) {
                              await Clipboard.setData(
                                ClipboardData(text: _logPreview),
                              );
                              if (!context.mounted) return;
                              showStrideBanner(
                                context,
                                '已复制最近日志到剪贴板',
                                level: BannerLevel.success,
                              );
                            }
                          },
                          icon: GlyphIcon(
                            Glyphs.copy,
                            size: 15,
                            color: cs.primary,
                          ),
                          label: const Text('复制'),
                        ),
                        OutlinedButton.icon(
                          onPressed: _loadLogs,
                          icon: GlyphIcon(
                            StrideGlyphs.refresh,
                            size: 15,
                            color: cs.primary,
                          ),
                          label: const Text('刷新'),
                        ),
                        TextButton.icon(
                          onPressed: () async {
                            await StrideBridge.clearLogs();
                            await _loadLogs();
                          },
                          style: ButtonStyle.from(
                            foregroundColor: cs.destructive,
                          ),
                          icon: GlyphIcon(
                            StrideGlyphs.trash,
                            size: 15,
                            color: cs.destructive,
                          ),
                          label: const Text('清空'),
                        ),
                      ],
                    ),
                    const SizedBox(height: 12),
                    DecoratedBox(
                      decoration: ShapeDecoration(
                        color: SurfaceLevel.inset.colorOf(cs),
                        shape: AppShape.sm,
                      ),
                      child: SizedBox(
                        height: 170,
                        width: double.infinity,
                        child: Padding(
                          padding: const EdgeInsets.all(10),
                          child: _loadingLogs
                              ? const Center(child: ActivityIndicator(size: 20))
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
                      ),
                    ),
                  ],
                ),
              ),
            ],
            last: true,
          ),
        ],
      ),
    );
  }
}

class _StatusTile extends StatelessWidget {
  final Glyph glyph;
  final String label;
  final String value;
  final bool highlight;

  const _StatusTile({
    required this.glyph,
    required this.label,
    required this.value,
    required this.highlight,
  });

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    return Card(
      inert: true,
      fill: highlight ? cs.primaryContainer.withValues(alpha: 0.72) : null,
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          GlyphIcon(
            glyph,
            size: 20,
            fill: highlight ? 1 : 0,
            color: highlight ? cs.primary : cs.onSurfaceVariant,
          ),
          const SizedBox(height: 8),
          Text(
            label,
            style: AppTextStyle.caption2
                .of(context)
                .copyWith(color: cs.onSurfaceVariant),
          ),
          const SizedBox(height: 2),
          Text(
            value,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: AppTextStyle.subheadline
                .of(context, emphasized: true)
                .copyWith(
                  color: highlight ? cs.onPrimaryContainer : cs.onSurface,
                ),
          ),
        ],
      ),
    );
  }
}
