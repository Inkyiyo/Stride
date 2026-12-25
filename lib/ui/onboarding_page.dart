import 'package:flutter/material.dart';
import '../services/stride_bridge.dart';

class OnboardingPage extends StatefulWidget {
  final VoidCallback onFinished;

  const OnboardingPage({super.key, required this.onFinished});

  @override
  State<OnboardingPage> createState() => _OnboardingPageState();
}

class _OnboardingPageState extends State<OnboardingPage> with WidgetsBindingObserver {
  bool _locationGranted = false;
  bool _notificationGranted = false;
  bool _batteryWhitelisted = false;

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
    final cs = Theme.of(context).colorScheme;
    final permsReady = _locationGranted && _notificationGranted;

    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 24, 20, 20),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Container(
                    width: 48,
                    height: 48,
                    decoration: BoxDecoration(
                      color: cs.primaryContainer,
                      borderRadius: BorderRadius.circular(16),
                    ),
                    child: Icon(Icons.explore_rounded, color: cs.primary, size: 28),
                  ),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '欢迎使用 Stride',
                          style: Theme.of(context)
                              .textTheme
                              .headlineSmall
                              ?.copyWith(fontWeight: FontWeight.w800),
                        ),
                        Text(
                          '只需简单几步授权，即可开始稳定模拟位置与路线',
                          style: TextStyle(fontSize: 13, color: cs.onSurfaceVariant),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 24),
              Expanded(
                child: ListView(
                  children: [
                    _GuideStepCard(
                      step: '1',
                      icon: Icons.location_on_rounded,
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
                    const SizedBox(height: 12),
                    _GuideStepCard(
                      step: '2',
                      icon: Icons.bolt_rounded,
                      title: '后台保活权限（强烈推荐两项同开）',
                      description: '① 忽略电池优化（防止系统休眠）；\n② 应用详情 → 耗电管理 → 开启「允许完全后台行为」（防止 ColorOS/一加/小米等系统切后台冻结定位）。',
                      completed: _batteryWhitelisted,
                      completedText: '白名单已开启',
                      actionLabel: _batteryWhitelisted ? '白名单已开' : '忽略电池优化',
                      onAction: () async {
                        await StrideBridge.requestIgnoreBatteryOptimizations();
                        await Future.delayed(const Duration(milliseconds: 600));
                        await _refreshStatus();
                      },
                      secondaryActionLabel: '允许完全后台行为',
                      secondaryIcon: Icons.settings_applications_rounded,
                      onSecondaryAction: () => StrideBridge.openAppDetails(),
                    ),
                    const SizedBox(height: 12),
                    _GuideStepCard(
                      step: '3',
                      icon: Icons.developer_mode_rounded,
                      title: '设置模拟位置应用（NOROOT 必需）',
                      description: '在系统「开发者选项 → 选择模拟位置信息应用」中选中 Stride；如使用 ROOT / LSPosed 模式可在进入后于设置页切换。',
                      completed: false,
                      completedText: '',
                      actionLabel: '打开开发者选项',
                      onAction: () => StrideBridge.openDeveloperOptions(),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 12),
              SizedBox(
                width: double.infinity,
                height: 52,
                child: FilledButton.icon(
                  onPressed: () async {
                    await StrideBridge.setOnboardingDone(true);
                    widget.onFinished();
                  },
                  icon: const Icon(Icons.arrow_forward_rounded),
                  label: const Text(
                    '进入 Stride',
                    style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _GuideStepCard extends StatelessWidget {
  final String step;
  final IconData icon;
  final String title;
  final String description;
  final bool completed;
  final String completedText;
  final String actionLabel;
  final VoidCallback onAction;
  final String? secondaryActionLabel;
  final IconData? secondaryIcon;
  final VoidCallback? onSecondaryAction;

  const _GuideStepCard({
    required this.step,
    required this.icon,
    required this.title,
    required this.description,
    required this.completed,
    required this.completedText,
    required this.actionLabel,
    required this.onAction,
    this.secondaryActionLabel,
    this.secondaryIcon,
    this.onSecondaryAction,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: completed
            ? cs.primaryContainer.withValues(alpha: 0.4)
            : cs.surfaceContainerLow,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(
          color: completed
              ? cs.primary.withValues(alpha: 0.5)
              : cs.outlineVariant.withValues(alpha: 0.5),
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              CircleAvatar(
                radius: 16,
                backgroundColor: completed ? Colors.green : cs.primary,
                child: completed
                    ? const Icon(Icons.check_rounded, size: 18, color: Colors.white)
                    : Text(
                        step,
                        style: TextStyle(
                          color: cs.onPrimary,
                          fontWeight: FontWeight.bold,
                          fontSize: 13,
                        ),
                      ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  title,
                  style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14.5),
                ),
              ),
              if (completed && completedText.isNotEmpty)
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                  decoration: BoxDecoration(
                    color: Colors.green.withValues(alpha: 0.16),
                    borderRadius: BorderRadius.circular(8),
                  ),
                  child: Text(
                    completedText,
                    style: const TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: Colors.green,
                    ),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            description,
            style: TextStyle(fontSize: 12.5, color: cs.onSurfaceVariant, height: 1.5),
          ),
          const SizedBox(height: 10),
          Align(
            alignment: Alignment.centerRight,
            child: Wrap(
              spacing: 8,
              runSpacing: 6,
              alignment: WrapAlignment.end,
              children: [
                if (secondaryActionLabel != null && onSecondaryAction != null)
                  OutlinedButton.icon(
                    onPressed: onSecondaryAction,
                    icon: Icon(secondaryIcon ?? Icons.settings_rounded, size: 16),
                    label: Text(secondaryActionLabel!, style: const TextStyle(fontSize: 12.5)),
                  ),
                FilledButton.tonalIcon(
                  onPressed: onAction,
                  icon: Icon(icon, size: 16),
                  label: Text(actionLabel, style: const TextStyle(fontSize: 12.5)),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
