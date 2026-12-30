import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';
import '../services/stride_bridge.dart';
import 'glass_widgets.dart';
import 'stride_glyphs.dart';

class OnboardingPage extends StatefulWidget {
  final VoidCallback onFinished;

  const OnboardingPage({super.key, required this.onFinished});

  @override
  State<OnboardingPage> createState() => _OnboardingPageState();
}

class _OnboardingPageState extends State<OnboardingPage>
    with WidgetsBindingObserver {
  bool _locationGranted = false;
  bool _notificationGranted = false;
  bool _batteryWhitelisted = false;

  static final _noLoading = ValueNotifier<bool>(false);
  static final _noChange = Listenable.merge(const []);

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshStatus();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshStatus();
    }
  }

  Future<void> _refreshStatus() async {
    final status = await StrideBridge.getPermissionsStatus();
    if (!mounted) return;
    setState(() {
      _locationGranted = status['locationGranted'] ?? false;
      _notificationGranted = status['notificationGranted'] ?? false;
      _batteryWhitelisted = status['batteryWhitelisted'] ?? false;
    });
  }

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final permsReady = _locationGranted && _notificationGranted;

    return PrismScaffold(
      bar: ScaffoldBar(
        isCompact: false,
        listenable: _noChange,
        loading: _noLoading,
        builder: (ctx) => const AppBar(
          title: Text('欢迎使用 Stride'),
        ),
      ),
      body: SectionsView(
        bottom: 92,
        children: [
          Card(
            inert: true,
            padding: const EdgeInsets.all(16),
            child: Row(
              children: [
                DecoratedBox(
                  decoration: ShapeDecoration(
                    color: cs.primaryContainer,
                    shape: AppShape.md,
                  ),
                  child: SizedBox.square(
                    dimension: 48,
                    child: Center(
                      child: GlyphIcon(
                        StrideGlyphs.compass,
                        size: 26,
                        fill: 1,
                        color: cs.primary,
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '初始化定位与保活权限',
                        style: AppTextStyle.headline.of(context),
                      ),
                      const SizedBox(height: 3),
                      Text(
                        '只需简单几步授权，即可稳定模拟位置、路线与步频',
                        style: AppTextStyle.footnote
                            .of(context)
                            .copyWith(color: cs.onSurfaceVariant),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
          generateSection(
            title: '权限引导步骤',
            items: [
              _GuideStepRow(
                step: '1',
                glyph: Glyphs.pin,
                title: '位置与前台通知权限（必需）',
                description: '用于获取当前真实位置初始化地图，并在后台模拟时展示前台定位状态通知。',
                completed: permsReady,
                completedText: '已授权',
                actionLabel: permsReady ? '已就绪' : '立即授权',
                onAction: () async {
                  await StrideBridge.requestPermissions();
                  await Future.delayed(const Duration(milliseconds: 600));
                  await _refreshStatus();
                },
              ),
              _GuideStepRow(
                step: '2',
                glyph: StrideGlyphs.bolt,
                title: '后台保活权限（强烈推荐两项同开）',
                description:
                    '① 忽略电池优化（防止系统休眠）；\n② 应用详情 → 耗电管理 → 开启「允许完全后台行为」（防止切后台冻结定位）。',
                completed: _batteryWhitelisted,
                completedText: '白名单已开启',
                actionLabel: _batteryWhitelisted ? '白名单已开' : '忽略电池优化',
                onAction: () async {
                  await StrideBridge.requestIgnoreBatteryOptimizations();
                  await Future.delayed(const Duration(milliseconds: 600));
                  await _refreshStatus();
                },
                secondaryActionLabel: '允许完全后台行为',
                onSecondaryAction: () => StrideBridge.openAppDetails(),
              ),
              _GuideStepRow(
                step: '3',
                glyph: StrideGlyphs.settings,
                title: '设置模拟位置应用（NOROOT 必需）',
                description:
                    '在系统「开发者选项 → 选择模拟位置信息应用」中选中 Stride；如使用 ROOT / LSPosed 模式可在进入后于设置页切换。',
                completed: false,
                completedText: '',
                actionLabel: '打开开发者选项',
                onAction: () => StrideBridge.openDeveloperOptions(),
              ),
            ],
            last: true,
          ),
        ],
      ),
      foot: Padding(
        padding: EdgeInsets.fromLTRB(
          16,
          8,
          16,
          MediaQuery.paddingOf(context).bottom + 14,
        ),
        child: SizedBox(
          width: double.infinity,
          height: 50,
          child: FilledButton(
            onPressed: () async {
              await StrideBridge.setOnboardingDone(true);
              widget.onFinished();
            },
            child: const Text('进入 Stride'),
          ),
        ),
      ),
      footInset: 76,
    );
  }
}

class _GuideStepRow extends StatelessWidget {
  final String step;
  final Glyph glyph;
  final String title;
  final String description;
  final bool completed;
  final String completedText;
  final String actionLabel;
  final VoidCallback onAction;
  final String? secondaryActionLabel;
  final VoidCallback? onSecondaryAction;

  const _GuideStepRow({
    required this.step,
    required this.glyph,
    required this.title,
    required this.description,
    required this.completed,
    required this.completedText,
    required this.actionLabel,
    required this.onAction,
    this.secondaryActionLabel,
    this.onSecondaryAction,
  });

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    return Card(
      inert: true,
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              completed
                  ? SelectionBadge(size: 28, glyph: Glyphs.check)
                  : DecoratedBox(
                      decoration: ShapeDecoration(
                        color: cs.primary,
                        shape: AppShape.circle,
                      ),
                      child: SizedBox.square(
                        dimension: 28,
                        child: Center(
                          child: Text(
                            step,
                            style: AppTextStyle.caption1
                                .of(context, emphasized: true)
                                .copyWith(color: cs.onPrimary),
                          ),
                        ),
                      ),
                    ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  title,
                  style: AppTextStyle.subheadline.of(context, emphasized: true),
                ),
              ),
              if (completed && completedText.isNotEmpty)
                PrismBadge(
                  text: completedText,
                  color: cs.success,
                ),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            description,
            style: AppTextStyle.footnote
                .of(context)
                .copyWith(color: cs.onSurfaceVariant, height: 1.5),
          ),
          const SizedBox(height: 12),
          Align(
            alignment: Alignment.centerRight,
            child: Wrap(
              spacing: 8,
              runSpacing: 8,
              alignment: WrapAlignment.end,
              children: [
                if (secondaryActionLabel != null && onSecondaryAction != null)
                  OutlinedButton(
                    onPressed: onSecondaryAction,
                    child: Text(secondaryActionLabel!),
                  ),
                FilledButton.icon(
                  onPressed: onAction,
                  icon: GlyphIcon(glyph, size: 16, color: cs.onPrimary),
                  label: Text(actionLabel),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
